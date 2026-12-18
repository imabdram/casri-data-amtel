package com.amtel.autorecharge.data.sync

import com.amtel.autorecharge.data.local.dao.CustomerSyncOutboxDao
import com.amtel.autorecharge.data.local.entity.CustomerSyncOutboxEntity
import org.json.JSONObject
import java.util.UUID

/** Builds and enqueues sanitized, account-scoped sync events for the shared outbox. */
internal object SyncEventOutbox {
    fun newEvent(
        entityType: String,
        entityId: String,
        operation: String,
        entityVersion: Int,
        payload: String?,
        createdAt: Long = System.currentTimeMillis()
    ) = CustomerSyncOutboxEntity(
        eventId = UUID.randomUUID().toString(),
        entityId = entityId,
        entityType = entityType,
        operation = operation,
        entityVersion = entityVersion,
        payload = payload,
        createdAt = createdAt
    )

    suspend fun enqueue(
        outboxDao: CustomerSyncOutboxDao,
        entityType: String,
        entityId: String,
        operation: String,
        entityVersion: Int,
        payload: JSONObject?
    ) {
        outboxDao.coalesceAndInsert(
            newEvent(entityType, entityId, operation, entityVersion, payload?.toString())
        )
    }
}
