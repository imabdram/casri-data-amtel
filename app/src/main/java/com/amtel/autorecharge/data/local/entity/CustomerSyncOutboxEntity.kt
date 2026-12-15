package com.amtel.autorecharge.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "customer_sync_outbox",
    indices = [
        Index(value = ["entityId", "createdAt"]),
        Index(value = ["status", "nextAttemptAt"])
    ]
)
data class CustomerSyncOutboxEntity(
    @PrimaryKey val eventId: String,
    val entityId: String,
    val operation: String,
    val entityVersion: Int,
    val payload: String?,
    val status: String = PENDING,
    val attempts: Int = 0,
    val nextAttemptAt: Long = 0,
    val createdAt: Long
) {
    companion object {
        const val PENDING = "PENDING"
        const val RETRY = "RETRY"
    }
}
