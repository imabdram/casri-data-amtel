package com.amtel.autorecharge.domain.parser

import java.math.BigDecimal

object SmsFingerprint {
    fun build(
        provider: String,
        payingNumber: String,
        amount: Double,
        balance: Double?,
        eventTimestamp: Long?,
        uniqueKey: String
    ): String {
        val timeIdentity = eventTimestamp?.div(60_000L)?.toString() ?: "no-time:$uniqueKey"
        val reference = uniqueKey.takeIf { it.contains("_TIX_") } ?: ""
        // Two payments in the same minute can share number, amount and time; the stated
        // balance tells them apart while a true duplicate repeats it.
        val balanceIdentity = balance?.let { BigDecimal.valueOf(it).stripTrailingZeros().toString() } ?: "no-balance"
        return listOf(provider.uppercase(), payingNumber, BigDecimal.valueOf(amount).stripTrailingZeros(), balanceIdentity, timeIdentity, reference)
            .joinToString("|")
    }
}
