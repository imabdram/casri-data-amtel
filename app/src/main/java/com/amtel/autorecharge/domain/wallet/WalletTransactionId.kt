package com.amtel.autorecharge.domain.wallet

import java.security.MessageDigest

/**
 * Deterministic transaction identifiers.
 *
 * The same SMS (or the same CSV row) always produces the same id, so re-importing an export or
 * receiving a duplicate broadcast can never insert the transaction twice.
 */
object WalletTransactionId {

    fun forSms(provider: String, rawSms: String, timestamp: Long?): String =
        sha256("$provider|${timestamp ?: ""}|${rawSms.trim()}")

    fun forFields(
        provider: String,
        type: String,
        amount: Double,
        timestamp: Long?,
        balance: Double?
    ): String = sha256("$provider|$type|$amount|${timestamp ?: ""}|${balance ?: ""}")

    private fun sha256(value: String): String {
        val bytes = MessageDigest.getInstance("SHA-256")
            .digest(value.toByteArray(Charsets.UTF_8))
        return buildString(bytes.size * 2) {
            for (byte in bytes) {
                append((byte.toInt() and 0xff).toString(16).padStart(2, '0'))
            }
        }
    }
}
