package com.amtel.autorecharge.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "amtel_sales_events",
    indices = [
        Index(value = ["eventRef"], unique = true),
        Index(value = ["timestamp"])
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
    val receivedAt: Long = System.currentTimeMillis()
)
