package com.amtel.autorecharge.domain.usecase

import com.amtel.autorecharge.data.local.entity.TransactionEntity

/**
 * Best-effort handoff of a recharge to another phone of the same account.
 *
 * Implementations must return false quickly when the phone is offline, signed out, or no
 * other Amtel-ready device exists, so the local recharge path keeps working offline.
 */
interface RemoteRechargeForwarder {
    suspend fun forward(transaction: TransactionEntity): Boolean
}
