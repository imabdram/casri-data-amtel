package com.amtel.autorecharge.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Latest known balance per wallet. The SMS body, sender, and phone number are never stored
 * here; only the wallet identity, amount, currency, update time, and a safe source label.
 */
@Entity(tableName = "wallet_balances")
data class WalletBalanceEntity(
    @PrimaryKey val wallet: String,
    val balance: Double,
    val currency: String,
    val updatedAt: Long,
    val source: String
)
