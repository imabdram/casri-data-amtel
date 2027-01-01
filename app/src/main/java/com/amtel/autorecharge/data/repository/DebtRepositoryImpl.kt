package com.amtel.autorecharge.data.repository

import androidx.room.withTransaction
import com.amtel.autorecharge.data.local.AppDatabase
import com.amtel.autorecharge.data.local.entity.CustomerEntity
import com.amtel.autorecharge.data.local.entity.CustomerSyncOutboxEntity
import com.amtel.autorecharge.data.local.entity.DebtEventEntity
import com.amtel.autorecharge.data.sync.SyncPayloadSanitizer
import com.amtel.autorecharge.domain.debt.DebtLedger
import com.amtel.autorecharge.domain.repository.DebtApplicationResult
import com.amtel.autorecharge.domain.repository.DebtRepository
import kotlinx.coroutines.flow.Flow
import org.json.JSONObject
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.abs

@Singleton
class DebtRepositoryImpl @Inject constructor(
    private val database: AppDatabase
) : DebtRepository {
    private val debtDao = database.debtEventDao()
    private val customerDao = database.customerDao()
    private val outboxDao = database.customerSyncOutboxDao()

    override fun observeEvents(customerId: Long): Flow<List<DebtEventEntity>> =
        debtDao.observeByCustomer(customerId)

    override suspend fun getEvents(customerId: Long): List<DebtEventEntity> =
        debtDao.getByCustomer(customerId)

    override suspend fun applyPayment(
        customerId: Long,
        amount: Double,
        transactionId: Long,
        note: String?
    ): DebtApplicationResult? = database.withTransaction {
        val existing = debtDao.findByTransactionId(transactionId)
        if (existing != null) return@withTransaction null
        val customer = customerDao.getByIdIncludingDeleted(customerId) ?: return@withTransaction null
        val result = DebtLedger.applyPayment(customer.debtAmount, amount)
        if (result.balanceBefore <= EPSILON) return@withTransaction result
        if (result.appliedAmount <= EPSILON) return@withTransaction result
        val type = when {
            result.excessAmount > EPSILON -> "OVERPAYMENT_TO_REVIEW"
            result.cleared -> "DEBT_CLEARED"
            else -> "PAYMENT_APPLIED"
        }
        val now = System.currentTimeMillis()
        val event = DebtEventEntity(
            customerId = customerId,
            timestamp = now,
            amount = result.appliedAmount,
            balanceBefore = result.balanceBefore,
            balanceAfter = result.balanceAfter,
            type = type,
            note = note,
            transactionId = transactionId,
            syncId = UUID.randomUUID().toString(),
            syncVersion = 1,
            updatedAt = now
        )
        debtDao.insert(event)
        outboxDao.coalesceAndInsert(
            CustomerSyncOutboxEntity(
                eventId = UUID.randomUUID().toString(),
                entityId = event.syncId,
                entityType = CustomerSyncOutboxEntity.ENTITY_DEBT_EVENT,
                operation = "upsert",
                entityVersion = 1,
                payload = org.json.JSONObject(SyncPayloadSanitizer.debtEvent(event, customer.syncId)).toString(),
                createdAt = now
            )
        )
        updateCustomerDebt(customer, result.balanceAfter, now)
        result
    }

    override suspend fun setDebt(customerId: Long, newDebtAmount: Double, note: String?) {
        if (!newDebtAmount.isFinite() || newDebtAmount < 0.0) return
        database.withTransaction {
            val customer = customerDao.getByIdIncludingDeleted(customerId) ?: return@withTransaction
            val before = DebtLedger.normalizeBalance(customer.debtAmount)
            val after = DebtLedger.normalizeBalance(newDebtAmount)
            if (before == after && note.isNullOrBlank()) return@withTransaction
            val now = System.currentTimeMillis()
            val eventSyncId = UUID.randomUUID().toString()
            debtDao.insert(
                DebtEventEntity(
                    customerId = customerId,
                    timestamp = now,
                    amount = abs(after - before),
                    balanceBefore = before,
                    balanceAfter = after,
                    type = "MANUAL_SET",
                    note = note,
                    syncId = eventSyncId,
                    syncVersion = 1,
                    updatedAt = now
                )
            )
            outboxDao.coalesceAndInsert(
                CustomerSyncOutboxEntity(
                    eventId = UUID.randomUUID().toString(),
                    entityId = eventSyncId,
                    entityType = CustomerSyncOutboxEntity.ENTITY_DEBT_EVENT,
                    operation = "upsert",
                    entityVersion = 1,
                    payload = org.json.JSONObject(
                        SyncPayloadSanitizer.debtEvent(
                            DebtEventEntity(
                                customerId = customerId,
                                timestamp = now,
                                amount = abs(after - before),
                                balanceBefore = before,
                                balanceAfter = after,
                                type = "MANUAL_SET",
                                note = note,
                                syncId = eventSyncId,
                                syncVersion = 1,
                                updatedAt = now
                            ),
                            customer.syncId
                        )
                    ).toString(),
                    createdAt = now
                )
            )
            updateCustomerDebt(customer, after, now)
        }
    }

    override suspend fun addDebt(
        customerId: Long,
        amount: Double,
        note: String?
    ): DebtApplicationResult? = database.withTransaction {
        val customer = customerDao.getByIdIncludingDeleted(customerId) ?: return@withTransaction null
        val result = DebtLedger.addDebt(customer.debtAmount, amount)
            ?: return@withTransaction null
        val now = System.currentTimeMillis()
        val eventSyncId = UUID.randomUUID().toString()
        debtDao.insert(
            DebtEventEntity(
                customerId = customerId,
                timestamp = now,
                amount = result.appliedAmount,
                balanceBefore = result.balanceBefore,
                balanceAfter = result.balanceAfter,
                type = "DEBT_ADDED",
                note = note,
                syncId = eventSyncId,
                syncVersion = 1,
                updatedAt = now
            )
        )
        outboxDao.coalesceAndInsert(
            CustomerSyncOutboxEntity(
                eventId = UUID.randomUUID().toString(),
                entityId = eventSyncId,
                entityType = CustomerSyncOutboxEntity.ENTITY_DEBT_EVENT,
                operation = "upsert",
                entityVersion = 1,
                payload = org.json.JSONObject(
                    SyncPayloadSanitizer.debtEvent(
                        DebtEventEntity(
                            customerId = customerId,
                            timestamp = now,
                            amount = result.appliedAmount,
                            balanceBefore = result.balanceBefore,
                            balanceAfter = result.balanceAfter,
                            type = "DEBT_ADDED",
                            note = note,
                            syncId = eventSyncId,
                            syncVersion = 1,
                            updatedAt = now
                        ),
                        customer.syncId
                    )
                ).toString(),
                createdAt = now
            )
        )
        updateCustomerDebt(customer, result.balanceAfter, now)
        result
    }

    override suspend fun recordPayment(
        customerId: Long,
        amount: Double,
        note: String?
    ): DebtApplicationResult? = database.withTransaction {
        val customer = customerDao.getByIdIncludingDeleted(customerId) ?: return@withTransaction null
        val result = DebtLedger.recordPayment(customer.debtAmount, amount)
            ?: return@withTransaction null
        val type = when {
            result.excessAmount > EPSILON -> "OVERPAYMENT_TO_REVIEW"
            result.cleared -> "DEBT_CLEARED"
            else -> "PAYMENT_APPLIED"
        }
        val now = System.currentTimeMillis()
        val eventSyncId = UUID.randomUUID().toString()
        debtDao.insert(
            DebtEventEntity(
                customerId = customerId,
                timestamp = now,
                amount = result.appliedAmount,
                balanceBefore = result.balanceBefore,
                balanceAfter = result.balanceAfter,
                type = type,
                note = note,
                syncId = eventSyncId,
                syncVersion = 1,
                updatedAt = now
            )
        )
        outboxDao.coalesceAndInsert(
            CustomerSyncOutboxEntity(
                eventId = UUID.randomUUID().toString(),
                entityId = eventSyncId,
                entityType = CustomerSyncOutboxEntity.ENTITY_DEBT_EVENT,
                operation = "upsert",
                entityVersion = 1,
                payload = org.json.JSONObject(
                    SyncPayloadSanitizer.debtEvent(
                        DebtEventEntity(
                            customerId = customerId,
                            timestamp = now,
                            amount = result.appliedAmount,
                            balanceBefore = result.balanceBefore,
                            balanceAfter = result.balanceAfter,
                            type = type,
                            note = note,
                            syncId = eventSyncId,
                            syncVersion = 1,
                            updatedAt = now
                        ),
                        customer.syncId
                    )
                ).toString(),
                createdAt = now
            )
        )
        updateCustomerDebt(customer, result.balanceAfter, now)
        result
    }

    override suspend fun reverseEvent(eventId: Long): Boolean = database.withTransaction {
        val event = debtDao.getById(eventId) ?: return@withTransaction false
        if (event.type == "REVERSAL") return@withTransaction false
        if (debtDao.findReversalOf(eventId) != null) return@withTransaction false
        val customer = customerDao.getByIdIncludingDeleted(event.customerId) ?: return@withTransaction false
        val now = System.currentTimeMillis()
        val before = DebtLedger.normalizeBalance(customer.debtAmount)
        // Apply the inverse of this event's own change so newer events stay intact.
        val after = DebtLedger.reverseBalance(before, event.balanceBefore, event.balanceAfter)
        if (abs(after - before) <= EPSILON) return@withTransaction false
        val eventSyncId = UUID.randomUUID().toString()
        debtDao.insert(
            DebtEventEntity(
                customerId = event.customerId,
                timestamp = now,
                amount = abs(after - before),
                balanceBefore = before,
                balanceAfter = after,
                type = "REVERSAL",
                note = "Reversal of debt event #${event.id}",
                transactionId = event.transactionId,
                reversedEventId = event.id,
                syncId = eventSyncId,
                syncVersion = 1,
                updatedAt = now
            )
        )
        outboxDao.coalesceAndInsert(
            CustomerSyncOutboxEntity(
                eventId = UUID.randomUUID().toString(),
                entityId = eventSyncId,
                entityType = CustomerSyncOutboxEntity.ENTITY_DEBT_EVENT,
                operation = "upsert",
                entityVersion = 1,
                payload = org.json.JSONObject(
                    SyncPayloadSanitizer.debtEvent(
                        DebtEventEntity(
                            customerId = event.customerId,
                            timestamp = now,
                            amount = abs(after - before),
                            balanceBefore = before,
                            balanceAfter = after,
                            type = "REVERSAL",
                            note = "Reversal of debt event #${event.id}",
                            transactionId = event.transactionId,
                            reversedEventId = event.id,
                            syncId = eventSyncId,
                            syncVersion = 1,
                            updatedAt = now
                        ),
                        customer.syncId
                    )
                ).toString(),
                createdAt = now
            )
        )
        updateCustomerDebt(customer, after, now)
        true
    }

    private suspend fun updateCustomerDebt(
        customer: CustomerEntity,
        newDebt: Double,
        now: Long
    ) {
        val saved = customer.copy(
            debtAmount = newDebt,
            entityVersion = customer.entityVersion + 1,
            updatedAt = now,
            deletedAt = customer.deletedAt
        )
        customerDao.update(saved)
        val payload = if (saved.deletedAt != null) null else JSONObject()
            .put("name", saved.name)
            .put("payingNumber", saved.payingNumber)
            .put("payingNumber2", saved.payingNumber2 ?: JSONObject.NULL)
            .put("rechargeNumber", saved.rechargeNumber)
            .put("plan", saved.plan.name)
            .put("isEnabled", saved.isEnabled)
            .put("createdAt", saved.createdAt)
            .put("updatedAt", saved.updatedAt)
            .put("debtAmount", saved.debtAmount)
        outboxDao.coalesceAndInsert(
            CustomerSyncOutboxEntity(
                eventId = UUID.randomUUID().toString(),
                entityId = saved.syncId,
                entityType = CustomerSyncOutboxEntity.ENTITY_CUSTOMER,
                operation = if (saved.deletedAt == null) "upsert" else "delete",
                entityVersion = saved.entityVersion,
                payload = payload?.toString(),
                createdAt = now
            )
        )
    }

    private companion object {
        const val EPSILON = 0.0001
    }
}
