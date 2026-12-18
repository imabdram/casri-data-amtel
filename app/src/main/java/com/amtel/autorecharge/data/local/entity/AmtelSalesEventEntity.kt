package com.amtel.autorecharge.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "amtel_sales_events",
    indices = [
        Index(value = ["eventRef"], unique = true),
        Index(value = ["timestamp"]),
        Index(value = ["syncId"], unique = true)
    ]
)
data class AmtelSalesEventEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val eventRef: String,
    val reversedRef: String? = null,
    val rechargeNumber: String? = null,
    val amount: Double,
    val isReversal: Boolean = false,
    val timestamp: Long,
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
