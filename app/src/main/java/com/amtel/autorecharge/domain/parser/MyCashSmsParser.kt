package com.amtel.autorecharge.domain.parser

import com.amtel.autorecharge.domain.model.ParsedSms
import com.amtel.autorecharge.domain.ussd.PhoneNormalizer

class MyCashSmsParser : SmsParser {

    override val provider: String = "MYCASH"
    override val senderIds: List<String> = listOf("MYCASH")

    override fun canParse(sender: String): Boolean {
        return senderIds.any { it.equals(sender, ignoreCase = true) }
    }

    override fun parse(sender: String, body: String): ParsedSms? {
        if (body.contains("You received Airtime from", ignoreCase = true)) return null

        val amount = extractAmount(body) ?: return null
        val payingNumber = extractPayingNumber(body) ?: return null
        val normalizedNumber = PhoneNormalizer.normalize(payingNumber)
        val name = extractName(body) ?: normalizedNumber
        val balance = extractBalance(body)
        val dateTime = extractDateTime(body)
        val uniqueKey = "MYCASH_${normalizedNumber}_${amount}_${dateTime}_${balance}"
        val eventTimestamp = SmsEventTimeParser.parse(body)

        return ParsedSms.Payment(
            provider = "MYCASH",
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
        val regex = Regex("""USD\s*([0-9]+(?:\.[0-9]+)?)""")
        return regex.find(body)?.groupValues?.get(1)?.toDoubleOrNull()
    }

    private fun extractPayingNumber(body: String): String? {
        val regex = Regex("""([+]?[0-9]{9,15})""")
        return regex.find(body)?.groupValues?.get(1)?.trim()
    }

    private fun extractName(body: String): String? {
        val regex = Regex(
            """ka\s*heshay\s+(?:ganacsade\s+)?([A-Za-z\s]+?)(?:\s+[+]?[0-9]|\s+Tariikhda)""",
            RegexOption.IGNORE_CASE
        )
        return regex.find(body)?.groupValues?.get(1)?.trim()
    }

    private fun extractBalance(body: String): Double? {
        val regex = Regex("""Haraagaagu\s*:?\s*waa\s+USD\s*([0-9]+(?:\.[0-9]+)?)""", RegexOption.IGNORE_CASE)
        return regex.find(body)?.groupValues?.get(1)?.toDoubleOrNull()
    }

    private fun extractDateTime(body: String): String {
        val regex = Regex("""Tariikhda:\s*On\s+(.+?)\s+Haraagaagu""")
        return regex.find(body)?.groupValues?.get(1) ?: ""
    }
}
