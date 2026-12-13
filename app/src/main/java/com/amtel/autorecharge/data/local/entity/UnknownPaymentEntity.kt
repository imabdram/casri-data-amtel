package com.amtel.autorecharge.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "unknown_payments",
    indices = [
        Index(value = ["uniqueKey"], unique = true),
        Index(value = ["isDismissed"])
    ]
)
data class UnknownPaymentEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val uniqueKey: String,
    val provider: String,
    val senderName: String,
    val payingNumber: String,
    val amount: Double,
    val rawSms: String,
    val isDismissed: Boolean = false,
    val timestamp: Long = System.currentTimeMillis()
)
