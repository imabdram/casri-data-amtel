package com.amtel.autorecharge.domain.parser

import java.math.BigDecimal
import java.util.UUID

object SmsFingerprint {
    fun build(
        provider: String,
        payingNumber: String,
        amount: Double,
        eventTimestamp: Long?,
        uniqueKey: String
    ): String {
        val timeIdentity = eventTimestamp?.div(60_000L)?.toString() ?: "no-time:$uniqueKey"
        val reference = uniqueKey.takeIf { it.contains("_TIX_") } ?: ""
        return listOf(provider.uppercase(), payingNumber, BigDecimal.valueOf(amount).stripTrailingZeros(), timeIdentity, reference)
            .joinToString("|")
    }

    fun uniqueKeyForPayment(baseKey: String, eventTimestamp: Long?, hasStableReference: Boolean = false): String =
        if (eventTimestamp == null && !hasStableReference) "$baseKey-${UUID.randomUUID()}" else baseKey
}
