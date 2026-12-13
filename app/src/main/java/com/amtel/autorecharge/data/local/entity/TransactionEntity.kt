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
        Index(value = ["timestamp"])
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
    val timestamp: Long = System.currentTimeMillis()
)
