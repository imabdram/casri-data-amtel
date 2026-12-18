package com.amtel.autorecharge.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "external_recharges",
    indices = [
        Index(value = ["confirmationRef"], unique = true),
        Index(value = ["rechargeNumber", "amount", "timestamp"]),
        Index(value = ["rechargeNumber", "timestamp"]),
        Index(value = ["syncId"], unique = true)
    ]
)
data class ExternalRechargeEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val confirmationRef: String,
    val rechargeNumber: String,
    val amount: Double,
    val newEvcBalance: Double,
    val timestamp: Long = System.currentTimeMillis(),
    val providerEventTimestamp: Long? = null,
    val receivedAt: Long = System.currentTimeMillis(),
    @androidx.room.ColumnInfo(defaultValue = "''")
    val syncId: String = java.util.UUID.randomUUID().toString(),
    @androidx.room.ColumnInfo(defaultValue = "1")
    val syncVersion: Int = 1,
    @androidx.room.ColumnInfo(defaultValue = "0")
    val updatedAt: Long = System.currentTimeMillis(),
    val deletedAt: Long? = null
)
