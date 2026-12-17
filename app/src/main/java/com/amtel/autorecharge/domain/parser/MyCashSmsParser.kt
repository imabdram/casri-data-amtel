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
        val topUpAmounts = extractTopUpAmounts(body)
        if (!INCOMING_PATTERN.containsMatchIn(body)) {
            if (topUpAmounts.isEmpty()) return null
            return ParsedSms.MyCashTopUp(
                amounts = topUpAmounts,
                rawSms = body,
                providerEventTimestamp = extractTopUpTimestamp(body) ?: SmsEventTimeParser.parse(body)
            )
        }
        // Only incoming transfers are payments. Outgoing transfers use "uwareejisay"
        // and must never create a customer payment or recharge.
        if (OUTGOING_PATTERN.containsMatchIn(body)) return null

        val amount = extractAmount(body) ?: return null
        val payingNumber = extractPayingNumber(body) ?: return null
        val normalizedNumber = PhoneNormalizer.normalize(payingNumber)
        val name = extractName(body) ?: normalizedNumber
        val balance = extractBalance(body)
        val dateTime = extractDateTime(body)
        val baseUniqueKey = "MYCASH_${normalizedNumber}_${amount}_${dateTime}_${balance}"
        val eventTimestamp = SmsEventTimeParser.parse(body)
        val uniqueKey = SmsFingerprint.uniqueKeyForPayment(baseUniqueKey, eventTimestamp)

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
            fingerprint = SmsFingerprint.build(provider, normalizedNumber, amount, eventTimestamp, uniqueKey),
            myCashTopUpAmounts = topUpAmounts,
            myCashTopUpTimestamp = extractTopUpTimestamp(body)
        )
    }

    private fun extractAmount(body: String): Double? {
        val regex = Regex("""USD\s*([0-9]+(?:\.[0-9]+)?)\s+(?:ayaad\s+)?ka\s*heshay""", RegexOption.IGNORE_CASE)
        return regex.find(body)?.groupValues?.get(1)?.toDoubleOrNull()
    }

    private fun extractTopUpAmounts(body: String): List<Double> = TOP_UP_AMOUNT_PATTERN
        .findAll(body)
        .mapNotNull { it.groupValues[1].toDoubleOrNull() }
        .toList()

    private fun extractTopUpTimestamp(body: String): Long? = TOP_UP_TIMESTAMP_PATTERN
        .findAll(body)
        .mapNotNull { match -> SmsEventTimeParser.parse("On ${match.groupValues[1]}") }
        .lastOrNull()

    private fun extractPayingNumber(body: String): String? {
        val regex = Regex("""([+]?[0-9]{9,15})""")
        return regex.find(body)?.groupValues?.get(1)?.trim()
    }

    private fun extractName(body: String): String? {
        val regex = Regex(
            """ka\s*heshay\s+(?:ganacsade\s+)?([A-Za-z][A-Za-z\s'\-]*?)(?:\s+[+]?[0-9]|\s+Tariikhda)""",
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

    private companion object {
        val INCOMING_PATTERN = Regex("""\bka\s*heshay\b""", RegexOption.IGNORE_CASE)
        val OUTGOING_PATTERN = Regex("""\bu\s*wareejisay\b""", RegexOption.IGNORE_CASE)
        val TOP_UP_AMOUNT_PATTERN = Regex(
            """B1RTOP[0-9A-Za-z.]+\s+Confirmed\s+On\s+.+?\.You\s+top-uped\s+USD\s*([0-9]+(?:\.[0-9]+)?)""",
            RegexOption.IGNORE_CASE
        )
        val TOP_UP_TIMESTAMP_PATTERN = Regex(
            """B1RTOP[0-9A-Za-z.]+\s+Confirmed\s+On\s+(\d{1,2}\s+[A-Za-z]{3}\s+\d{4}\s+at\s+\d{1,2}:\d{2}(?:AM|PM))""",
            RegexOption.IGNORE_CASE
        )
    }
}
