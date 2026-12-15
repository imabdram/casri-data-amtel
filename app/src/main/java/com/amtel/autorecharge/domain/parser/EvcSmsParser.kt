package com.amtel.autorecharge.domain.parser

import com.amtel.autorecharge.domain.model.ParsedSms
import com.amtel.autorecharge.domain.ussd.PhoneNormalizer

class EvcSmsParser : SmsParser {

    override val provider: String = "EVC"
    override val senderIds: List<String> = listOf("192", "EVCPlus", "EVC PLUS")

    override fun canParse(sender: String): Boolean {
        return senderIds.any { it.equals(sender, ignoreCase = true) }
    }

    override fun parse(sender: String, body: String): ParsedSms? {
        val amount = extractAmount(body) ?: return null
        val payingNumber = extractPayingNumber(body) ?: return null
        val normalizedNumber = PhoneNormalizer.normalize(payingNumber)
        val name = extractName(body) ?: normalizedNumber
        val balance = extractBalance(body)
        val dateTime = extractDateTime(body)
        val baseUniqueKey = "EVC_${normalizedNumber}_${amount}_${dateTime}_${balance}"
        val eventTimestamp = SmsEventTimeParser.parse(body)
        val uniqueKey = SmsFingerprint.uniqueKeyForPayment(baseUniqueKey, eventTimestamp)

        return ParsedSms.Payment(
            provider = "EVC",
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
        val regex = Regex("""\$([0-9]+(?:\.[0-9]+)?)\s*ayaad\s*ka""")
        return regex.find(body)?.groupValues?.get(1)?.toDoubleOrNull()
    }

    private fun extractPayingNumber(body: String): String? {
        val regex = Regex("""\(([+]?[0-9]{9,15})\)""")
        return regex.find(body)?.groupValues?.get(1)?.trim()
    }

    private fun extractName(body: String): String? {
        val regex = Regex("""ka\s+Heshay\s+([A-Za-z\s]+?)(?:\s*\(|\s*,|\s+via)""")
        return regex.find(body)?.groupValues?.get(1)?.trim()
    }

    private fun extractBalance(body: String): Double? {
        val regex = Regex("""Haraagaagu\s+waa\s+\$?([0-9]+(?:\.[0-9]+)?)""")
        return regex.find(body)?.groupValues?.get(1)?.toDoubleOrNull()
    }

    private fun extractDateTime(body: String): String {
        val regex = Regex("""([0-9]{2}/[0-9]{2}/[0-9]{2}\s+[0-9]{2}:[0-9]{2}:[0-9]{2})""")
        return regex.find(body)?.groupValues?.get(1) ?: ""
    }
}
