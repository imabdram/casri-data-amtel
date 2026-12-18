package com.amtel.autorecharge.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.amtel.autorecharge.domain.model.PlanType
import com.amtel.autorecharge.domain.model.TransactionStatus

@Entity(
    tableName = "transactions",
    indices = [
        Index(value = ["uniqueKey"], unique = true),
        Index(value = ["customerId"]),
        Index(value = ["status"]),
        Index(value = ["timestamp"]),
        Index(value = ["fingerprint"]),
        Index(value = ["status", "timestamp"]),
        Index(value = ["rechargeNumber", "amount", "status", "timestamp"]),
        Index(value = ["syncId"], unique = true)
    ]
)
data class TransactionEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val uniqueKey: String,
    val provider: String,
    val customerId: Long? = null,
    val customerName: String,
    val payingNumber: String,
    val rechargeNumber: String,
    val amount: Double,
    val plan: PlanType,
    val ussdCode: String,
    val status: TransactionStatus,
    val amtelConfirmationRef: String? = null,
    val errorMessage: String? = null,
    val rawSms: String,
    val timestamp: Long = System.currentTimeMillis(),
    val providerEventTimestamp: Long? = null,
    val receivedAt: Long = System.currentTimeMillis(),
    val fingerprint: String = "",
    val sentAt: Long? = null,
    @androidx.room.ColumnInfo(defaultValue = "''")
    val syncId: String = java.util.UUID.randomUUID().toString(),
    @androidx.room.ColumnInfo(defaultValue = "1")
    val syncVersion: Int = 1,
    @androidx.room.ColumnInfo(defaultValue = "0")
    val updatedAt: Long = System.currentTimeMillis(),
    val deletedAt: Long? = null,
    /** True when this row was written by another device's sync event, not local work. */
    @androidx.room.ColumnInfo(defaultValue = "0")
    val remoteApplied: Boolean = false
)
