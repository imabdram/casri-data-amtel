package com.amtel.autorecharge.domain.parser

import java.math.BigDecimal

object SmsFingerprint {
    fun build(
        provider: String,
        payingNumber: String,
        amount: Double,
        eventTimestamp: Long?,
        uniqueKey: String
    ): String {
        val minute = (eventTimestamp ?: 0L) / 60_000L
        val reference = uniqueKey.takeIf { it.contains("_TIX_") } ?: ""
        return listOf(provider.uppercase(), payingNumber, BigDecimal.valueOf(amount).stripTrailingZeros(), minute, reference)
            .joinToString("|")
    }
}
