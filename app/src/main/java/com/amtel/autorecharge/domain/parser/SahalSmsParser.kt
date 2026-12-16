package com.amtel.autorecharge.domain.parser

import com.amtel.autorecharge.domain.model.ParsedSms
import com.amtel.autorecharge.domain.ussd.PhoneNormalizer

class SahalSmsParser : SmsParser {

    override val provider: String = "SAHAL"
    override val senderIds: List<String> = listOf("898")

    override fun canParse(sender: String): Boolean {
        return senderIds.any { it.equals(sender, ignoreCase = true) }
    }

    override fun parse(sender: String, body: String): ParsedSms? {
        // Outgoing transfers must never create a customer payment or recharge.
        if (OUTGOING_PATTERN.containsMatchIn(body)) return null
        val amount = extractAmount(body) ?: return null
        val payingNumber = extractPayingNumber(body) ?: return null
        val normalizedNumber = PhoneNormalizer.normalize(payingNumber)
        val name = extractName(body) ?: normalizedNumber
        val balance = extractBalance(body)
        val tix = extractTix(body)
        val smsTimestamp = extractTimestamp(body)
        val baseUniqueKey = if (tix != null) {
            "SAHAL_TIX_$tix"
        } else {
            "SAHAL_${normalizedNumber}_${amount}_${balance}_${smsTimestamp}"
        }
        val eventTimestamp = SmsEventTimeParser.parse(body)
        val uniqueKey = SmsFingerprint.uniqueKeyForPayment(
            baseUniqueKey,
            eventTimestamp,
            hasStableReference = tix != null
        )

        return ParsedSms.Payment(
            provider = "SAHAL",
            senderName = name,
            payingNumber = normalizedNumber,
            amount = amount,
            balance = balance,
            rawSms = body,
            uniqueKey = uniqueKey,
            timestamp = System.currentTimeMillis(),
            providerEventTimestamp = eventTimestamp,
            fingerprint = SmsFingerprint.build(provider, normalizedNumber, amount, eventTimestamp, uniqueKey)
        )
    }

    private fun extractAmount(body: String): Double? {
        val regex = Regex("""\$\s*([0-9]+(?:\.[0-9]+)?)""")
        val matches = regex.findAll(body).map { it.groupValues[1].toDoubleOrNull() }.filterNotNull().toList()
        return matches.firstOrNull()
    }

    private fun extractPayingNumber(body: String): String? {
        val regex = Regex("""\(([+]?[0-9\s\-()]+)\)""")
        return regex.find(body)?.groupValues?.get(1)?.trim()
    }

    private fun extractName(body: String): String? {
        val regex = Regex(
            """ka\s*heshay\s+([A-Za-z\s]+?)(?:\s*\(|\s+via|\s*,)""",
            RegexOption.IGNORE_CASE
        )
        return regex.find(body)?.groupValues?.get(1)?.trim()
    }

    private fun extractBalance(body: String): Double? {
        val regex = Regex(
            """Haraaga(?:agu|adu)\s+waa\s+\$?([0-9]+(?:\.[0-9]+)?)""",
            RegexOption.IGNORE_CASE
        )
        return regex.find(body)?.groupValues?.get(1)?.toDoubleOrNull()
    }

    private fun extractTix(body: String): String? {
        val regex = Regex("""Tix:\s*([0-9]+)""")
        return regex.find(body)?.groupValues?.get(1)
    }

    private fun extractTimestamp(body: String): String {
        val regex = Regex("""Tar:\s*([0-9]{2}/[0-9]{2}/[0-9]{2}\s+[0-9]{2}:[0-9]{2})""")
        return regex.find(body)?.groupValues?.get(1) ?: ""
    }

    private companion object {
        val OUTGOING_PATTERN = Regex("""\bu\s+dirtay\b""", RegexOption.IGNORE_CASE)
    }
}
