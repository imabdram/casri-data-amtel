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
    val entityType: String = ENTITY_CUSTOMER,
    val operation: String,
    val entityVersion: Int,
    val payload: String?,
    val status: String = PENDING,
    val attempts: Int = 0,
    val nextAttemptAt: Long = 0,
    val createdAt: Long
) {
    companion object {
        const val ENTITY_CUSTOMER = "customer"
        const val ENTITY_TRANSACTION = "transaction"
        const val ENTITY_UNKNOWN_PAYMENT = "unknown_payment"
        const val ENTITY_EXTERNAL_RECHARGE = "external_recharge"
        const val ENTITY_IGNORED_NUMBER = "ignored_number"
        const val ENTITY_DEBT_EVENT = "debt_event"
        const val PENDING = "PENDING"
        const val RETRY = "RETRY"
        const val BLOCKED = "BLOCKED"
    }
}
