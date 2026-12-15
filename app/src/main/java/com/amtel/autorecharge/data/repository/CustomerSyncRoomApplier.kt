package com.amtel.autorecharge.data.repository

import androidx.room.withTransaction
import com.amtel.autorecharge.data.local.AppDatabase
import com.amtel.autorecharge.data.local.entity.CustomerEntity
import com.amtel.autorecharge.data.local.entity.CustomerSyncOutboxEntity
import com.amtel.autorecharge.data.online.PulledCustomerEvent
import com.amtel.autorecharge.domain.model.PlanType
import org.json.JSONObject
import java.util.UUID

internal class CustomerSyncRoomApplier(
    private val database: AppDatabase
) {
    private val customerDao = database.customerDao()
    private val outboxDao = database.customerSyncOutboxDao()
    private val stateDao = database.customerSyncStateDao()

    suspend fun applyResponse(
        acknowledgedEventIds: List<String>,
        events: List<PulledCustomerEvent>,
        cursor: Long,
        syncedAt: Long = System.currentTimeMillis()
    ) {
        database.withTransaction {
            if (acknowledgedEventIds.isNotEmpty()) outboxDao.deleteAcknowledged(acknowledgedEventIds)
            for (event in events) applyRemoteEvent(event)
            stateDao.updateCursor(cursor, syncedAt)
        }
    }

    private suspend fun applyRemoteEvent(event: PulledCustomerEvent) {
        val current = customerDao.getBySyncId(event.entityId)
        val hasPendingLocalChanges = outboxDao.countForEntity(event.entityId) > 0
        if (current != null && hasPendingLocalChanges) {
            if (event.entityVersion > current.entityVersion) {
                val rebased = current.copy(
                    entityVersion = maxOf(event.entityVersion, current.entityVersion) + 1,
                    updatedAt = System.currentTimeMillis()
                )
                customerDao.update(rebased)
                enqueueLocal(rebased, if (rebased.deletedAt == null) "upsert" else "delete")
            }
            return
        }
        if (current != null && event.entityVersion < current.entityVersion) return
        when (event.operation) {
            "upsert" -> {
                val payload = checkNotNull(event.payload) { "Customer upsert payload is missing." }
                val customer = CustomerEntity(
                    id = current?.id ?: 0,
                    name = payload.getString("name"),
                    payingNumber = payload.getString("payingNumber"),
                    payingNumber2 = if (payload.isNull("payingNumber2")) null else payload.getString("payingNumber2"),
                    rechargeNumber = payload.getString("rechargeNumber"),
                    plan = PlanType.valueOf(payload.getString("plan")),
                    isEnabled = payload.getBoolean("isEnabled"),
                    createdAt = payload.getLong("createdAt"),
                    syncId = event.entityId,
                    entityVersion = event.entityVersion,
                    updatedAt = System.currentTimeMillis(),
                    deletedAt = null
                )
                if (current == null) customerDao.insert(customer) else customerDao.update(customer)
            }
            "delete" -> {
                val existing = current ?: return
                val deletedAt = System.currentTimeMillis()
                customerDao.update(
                    existing.copy(
                        entityVersion = event.entityVersion,
                        updatedAt = deletedAt,
                        deletedAt = deletedAt
                    )
                )
            }
            else -> error("Unsupported customer sync operation.")
        }
    }

    private suspend fun enqueueLocal(customer: CustomerEntity, operation: String) {
        val payload = if (operation == "delete") null else JSONObject()
            .put("name", customer.name)
            .put("payingNumber", customer.payingNumber)
            .put("payingNumber2", customer.payingNumber2 ?: JSONObject.NULL)
            .put("rechargeNumber", customer.rechargeNumber)
            .put("plan", customer.plan.name)
            .put("isEnabled", customer.isEnabled)
            .put("createdAt", customer.createdAt)
            .toString()
        outboxDao.insertIfAbsent(
            CustomerSyncOutboxEntity(
                eventId = UUID.randomUUID().toString(),
                entityId = customer.syncId,
                operation = operation,
                entityVersion = customer.entityVersion,
                payload = payload,
                createdAt = System.currentTimeMillis()
            )
        )
    }
}
