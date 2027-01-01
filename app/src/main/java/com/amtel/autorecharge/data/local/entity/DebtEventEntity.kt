package com.amtel.autorecharge.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Audit trail for customer debt changes. The authoritative balance is [CustomerEntity.debtAmount],
 * which syncs with the customer; these events also sync as the `debt_event` entity type so other
 * devices see the same history.
 */
@Entity(
    tableName = "debt_events",
    indices = [Index(value = ["customerId", "timestamp"])]
)
data class DebtEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val customerId: Long,
    val timestamp: Long = System.currentTimeMillis(),
    /** Positive amount applied/added in USD. */
    val amount: Double,
    val balanceBefore: Double,
    val balanceAfter: Double,
    /** PAYMENT_APPLIED, DEBT_CLEARED, OVERPAYMENT_TO_REVIEW, DEBT_ADDED, MANUAL_SET, REVERSAL */
    val type: String,
    val note: String? = null,
    /** Transaction that caused this event, when applicable. */
    val transactionId: Long? = null,
    /** Set on a REVERSAL event to the event it undoes, so one event cannot be reversed twice. */
    val reversedEventId: Long? = null,
    /** Stable UUID shared across devices for this debt event. */
    val syncId: String = "",
    /** Per-event synchronization version. */
    val syncVersion: Int = 1,
    /** Last local or remote edit time, epoch millis. */
    val updatedAt: Long = 0,
    /** Tombstone time for soft deletes. */
    val deletedAt: Long? = null
)
