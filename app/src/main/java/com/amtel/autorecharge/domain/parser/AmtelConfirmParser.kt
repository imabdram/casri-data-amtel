package com.amtel.autorecharge.domain.parser

import com.amtel.autorecharge.domain.model.ParsedSms
import com.amtel.autorecharge.domain.ussd.PhoneNormalizer

class AmtelConfirmParser : SmsParser {

    override val provider: String = "AMTEL_CONFIRM"
    override val senderIds: List<String> = listOf("913")

    override fun canParse(sender: String): Boolean {
        return senderIds.any { it.equals(sender, ignoreCase = true) }
    }

    override fun parse(sender: String, body: String): ParsedSms? {
        val ref = extractRef(body) ?: return null
        val amount = extractAmount(body) ?: return null
        val rechargeNumber = extractRechargeNumber(body) ?: return null
        val newEvcBalance = extractNewBalance(body) ?: return null
        val eventTimestamp = SmsEventTimeParser.parse(body)

        return ParsedSms.AmtelConfirmation(
            ref = ref,
            amount = amount,
            rechargeNumber = PhoneNormalizer.normalize(rechargeNumber),
            newEvcBalance = newEvcBalance,
            rawSms = body,
            timestamp = System.currentTimeMillis(),
            providerEventTimestamp = eventTimestamp
        )
    }

    private fun extractRef(body: String): String? {
        val regex = Regex("""^\s*([0-9]+)\s+confirmed""")
        return regex.find(body)?.groupValues?.get(1)
    }

    private fun extractAmount(body: String): Double? {
        val regex = Regex("""sell\s+\$\+?([0-9]+(?:\.[0-9]+)?)""")
        return regex.find(body)?.groupValues?.get(1)?.toDoubleOrNull()
    }

    private fun extractRechargeNumber(body: String): String? {
        val regex = Regex("""airtime\s+to\s+([0-9]+)""")
        return regex.find(body)?.groupValues?.get(1)
    }

    private fun extractNewBalance(body: String): Double? {
        val regex = Regex("""New\s+EVC\s+balance\s+is\s+\$\+?([0-9]+(?:\.[0-9]+)?)""")
        return regex.find(body)?.groupValues?.get(1)?.toDoubleOrNull()
    }
}
