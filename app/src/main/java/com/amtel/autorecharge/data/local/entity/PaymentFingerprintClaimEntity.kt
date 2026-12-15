package com.amtel.autorecharge.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "payment_fingerprint_claims")
data class PaymentFingerprintClaimEntity(
    @PrimaryKey val fingerprint: String,
    val createdAt: Long
)
