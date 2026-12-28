package com.amtel.autorecharge.data.repository

import androidx.room.withTransaction
import com.amtel.autorecharge.data.local.AppDatabase
import com.amtel.autorecharge.data.local.entity.CustomerSyncOutboxEntity
import com.amtel.autorecharge.data.local.entity.DebtEventEntity
import com.amtel.autorecharge.domain.repository.DebtApplicationResult
import com.amtel.autorecharge.domain.repository.DebtRepository
import kotlinx.coroutines.flow.Flow
import org.json.JSONObject
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.max
import kotlin.math.min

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
        val before = customer.debtAmount.coerceAtLeast(0.0)
        if (before <= 0.0) {
            return@withTransaction DebtApplicationResult(
                appliedAmount = 0.0,
                balanceBefore = 0.0,
                balanceAfter = 0.0,
                cleared = true,
                excessAmount = amount
            )
        }
        val applied = min(before, amount.coerceAtLeast(0.0))
        val after = max(0.0, before - applied)
        val excess = max(0.0, amount - applied)
        val type = when {
            excess > 0.0001 -> "OVERPAYMENT_TO_REVIEW"
            after <= 0.0001 -> "DEBT_CLEARED"
            else -> "PAYMENT_APPLIED"
        }
        val now = System.currentTimeMillis()
        debtDao.insert(
            DebtEventEntity(
                customerId = customerId,
                timestamp = now,
                amount = applied,
                balanceBefore = before,
                balanceAfter = after,
                type = type,
                note = note,
                transactionId = transactionId
            )
        )
        updateCustomerDebt(customer, after, now)
        DebtApplicationResult(
            appliedAmount = applied,
            balanceBefore = before,
            balanceAfter = after,
            cleared = after <= 0.0001,
            excessAmount = excess
        )
    }

    override suspend fun setDebt(customerId: Long, newDebtAmount: Double, note: String?) {
        database.withTransaction {
            val customer = customerDao.getByIdIncludingDeleted(customerId) ?: return@withTransaction
            val before = customer.debtAmount.coerceAtLeast(0.0)
            val after = newDebtAmount.coerceAtLeast(0.0)
            if (before == after && note.isNullOrBlank()) return@withTransaction
            val now = System.currentTimeMillis()
            debtDao.insert(
                DebtEventEntity(
                    customerId = customerId,
                    timestamp = now,
                    amount = kotlin.math.abs(after - before),
                    balanceBefore = before,
                    balanceAfter = after,
                    type = "MANUAL_SET",
                    note = note
                )
            )
            updateCustomerDebt(customer, after, now)
        }
    }

    override suspend fun reverseEvent(eventId: Long): Boolean = database.withTransaction {
        val event = debtDao.getById(eventId) ?: return@withTransaction false
        if (event.type == "REVERSAL") return@withTransaction false
        val customer = customerDao.getByIdIncludingDeleted(event.customerId) ?: return@withTransaction false
        val now = System.currentTimeMillis()
        val before = customer.debtAmount.coerceAtLeast(0.0)
        // Restore to the balance before the original event.
        val after = event.balanceBefore.coerceAtLeast(0.0)
        debtDao.insert(
            DebtEventEntity(
                customerId = event.customerId,
                timestamp = now,
                amount = event.amount,
                balanceBefore = before,
                balanceAfter = after,
                type = "REVERSAL",
                note = "Reversal of debt event #${event.id}",
                transactionId = event.transactionId
            )
        )
        updateCustomerDebt(customer, after, now)
        true
    }

    private suspend fun updateCustomerDebt(
        customer: com.amtel.autorecharge.data.local.entity.CustomerEntity,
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
}
