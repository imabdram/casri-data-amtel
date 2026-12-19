package com.amtel.autorecharge.domain.wallet

import com.amtel.autorecharge.domain.ussd.PhoneNormalizer

/**
 * Full MYCASH statement parser.
 *
 * Unlike the payment parser used for customer matching, this parser understands every financial
 * message MYCASH sends: incoming and outgoing transfers, deposits, withdrawals, salary and
 * airtime top-up confirmations. OTPs, verification codes and subscriber links are classified as
 * [WalletSmsParseResult.Noise] so they can never move the balance.
 *
 * The balance engine consumes the result; this class does not decide whether a message is a
 * customer payment or should trigger a recharge.
 */
class MycashWalletSmsParser : WalletSmsParser {

    override val provider: String = PROVIDER

    override fun canParse(body: String): Boolean {
        val text = body.trim()
        return text.startsWith(HEADER, ignoreCase = true) ||
            text.startsWith(HEADER_WITHOUT_DASH, ignoreCase = true) ||
            TOP_UP_AMOUNT.containsMatchIn(text) ||
            text.contains(PROVIDER, ignoreCase = true)
    }

    override fun parse(body: String): WalletSmsParseResult {
        val text = body.trim()
        if (text.isEmpty() || isNoise(text)) return WalletSmsParseResult.Noise

        TOP_UP_AMOUNT.find(text)?.groupValues?.get(1)?.toDoubleOrNull()?.let { amount ->
            return walletTransaction(text, WalletTransactionType.TOPUP, amount, phone = extractPhone(text))
        }
        DEPOSIT_AMOUNT.find(text)?.groupValues?.get(1)?.toDoubleOrNull()?.let { amount ->
            return walletTransaction(text, WalletTransactionType.DEPOSIT, amount)
        }
        WITHDRAWAL_AMOUNT.find(text)?.groupValues?.get(1)?.toDoubleOrNull()?.let { amount ->
            return walletTransaction(text, WalletTransactionType.WITHDRAWAL, amount)
        }
        SALARY_AMOUNT.find(text)?.groupValues?.get(1)?.toDoubleOrNull()?.let { amount ->
            return walletTransaction(
                text,
                WalletTransactionType.SALARY,
                amount,
                counterparty = extractCounterparty(text, SALARY_NAME_START)
            )
        }
        INCOMING_AMOUNT.find(text)?.groupValues?.get(1)?.toDoubleOrNull()?.let { amount ->
            return walletTransaction(
                text,
                WalletTransactionType.IN,
                amount,
                counterparty = extractCounterparty(text, INCOMING_NAME_START),
                phone = extractPhone(text)
            )
        }
        RECEIVED_FROM_AMOUNT.find(text)?.groupValues?.get(1)?.toDoubleOrNull()?.let { amount ->
            return walletTransaction(
                text,
                WalletTransactionType.IN,
                amount,
                counterparty = extractCounterparty(text, RECEIVED_NAME_START),
                phone = extractPhone(text)
            )
        }
        OUTGOING_AMOUNT.find(text)?.groupValues?.get(1)?.toDoubleOrNull()?.let { amount ->
            return walletTransaction(
                text,
                WalletTransactionType.OUT,
                amount,
                counterparty = extractCounterparty(text, OUTGOING_NAME_START),
                phone = extractPhone(text),
                merchantCode = MERCHANT_CODE.find(text)?.groupValues?.get(1)
            )
        }
        // A MYCASH message we do not recognize must not be guessed into the balance.
        return WalletSmsParseResult.Noise
    }

    private fun walletTransaction(
        body: String,
        type: WalletTransactionType,
        amount: Double,
        counterparty: String? = null,
        phone: String? = null,
        merchantCode: String? = null
    ): WalletSmsParseResult.Transaction {
        val timestamp = WalletSmsTime.parseSomaliDateTime(body)
        return WalletSmsParseResult.Transaction(
            WalletTransaction(
                id = WalletTransactionId.forSms(PROVIDER, body, timestamp),
                provider = PROVIDER,
                type = type,
                amount = amount,
                counterparty = counterparty,
                phone = phone,
                merchantCode = merchantCode,
                smsTimestamp = timestamp,
                reportedBalance = extractBalance(body),
                rawSms = body
            )
        )
    }

    private fun isNoise(body: String): Boolean =
        OTP.containsMatchIn(body) ||
            CODE_IS.containsMatchIn(body) ||
            VERIFICATION.containsMatchIn(body) ||
            body.contains(SUBSCRIBER_LINK, ignoreCase = true) ||
            body.contains(AIRTIME_RECEIVED, ignoreCase = true)

    private fun extractBalance(body: String): Double? =
        BALANCE.find(body)?.groupValues?.get(1)?.toDoubleOrNull()

    private fun extractPhone(body: String): String? =
        PHONE.find(body)?.value
            ?.let { PhoneNormalizer.normalize(it) }
            ?.takeIf { it.isNotEmpty() }

    private fun extractCounterparty(body: String, start: Regex): String? {
        val match = start.find(body) ?: return null
        val rest = body.substring(match.range.last + 1)
        val stop = NAME_STOP.find(rest)?.range?.first ?: rest.length
        return rest.substring(0, stop)
            .trim()
            .trimEnd(',', '.', ':', '-')
            .takeIf { it.isNotEmpty() }
    }

    private companion object {
        const val PROVIDER = "MYCASH"
        const val HEADER = "-MYCASH-"
        const val HEADER_WITHOUT_DASH = "MYCASH-"
        const val SUBSCRIBER_LINK = "subscriber/sms//"
        const val AIRTIME_RECEIVED = "You received Airtime from"

        val TOP_UP_AMOUNT = Regex(
            """You\s+top-?up(?:p)?ed\s+(?:USD|\$)\s*([0-9]+(?:\.[0-9]+)?)""",
            RegexOption.IGNORE_CASE
        )
        val DEPOSIT_AMOUNT = Regex(
            """(?:USD|\$)\s*([0-9]+(?:\.[0-9]+)?)\s+ayaa\s+dhigatay""",
            RegexOption.IGNORE_CASE
        )
        val WITHDRAWAL_AMOUNT = Regex(
            """(?:USD|\$)\s*([0-9]+(?:\.[0-9]+)?)\s+ayaa\s+kala\s+baxday""",
            RegexOption.IGNORE_CASE
        )
        val SALARY_AMOUNT = Regex(
            """Waxaad\s+(?:USD|\$)\s*([0-9]+(?:\.[0-9]+)?)\s+Mushaar\s+ka\s+heshay""",
            RegexOption.IGNORE_CASE
        )
        val INCOMING_AMOUNT = Regex(
            """(?:USD|\$)\s*([0-9]+(?:\.[0-9]+)?)\s+(?:ayaad\s+)?ka\s*heshay""",
            RegexOption.IGNORE_CASE
        )
        val RECEIVED_FROM_AMOUNT = Regex(
            """(?:USD|\$)\s*([0-9]+(?:\.[0-9]+)?)\s+Received\s+from""",
            RegexOption.IGNORE_CASE
        )
        val OUTGOING_AMOUNT = Regex(
            """(?:USD|\$)\s*([0-9]+(?:\.[0-9]+)?)\s+ayaad\s+u\s*wareejisay""",
            RegexOption.IGNORE_CASE
        )

        val BALANCE = Regex(
            """Haraaga\w*\s*:?\s*waa\s*:?\s*(?:USD|\$)\s*([0-9]+(?:\.[0-9]+)?)""",
            RegexOption.IGNORE_CASE
        )
        val PHONE = Regex("""\+?(?:252)?0?[79][0-9]{8}\b""")
        val MERCHANT_CODE = Regex("""\(([0-9]{3,8})\)\s*,\s*Tell\s*No""", RegexOption.IGNORE_CASE)

        val INCOMING_NAME_START = Regex("""ka\s*heshay\s+(?:ganacsade\s+)?""", RegexOption.IGNORE_CASE)
        val OUTGOING_NAME_START = Regex("""u\s*wareejisay\s+""", RegexOption.IGNORE_CASE)
        val SALARY_NAME_START = Regex("""Mushaar\s+ka\s+heshay\s+""", RegexOption.IGNORE_CASE)
        val RECEIVED_NAME_START = Regex("""Received\s+from\s+""", RegexOption.IGNORE_CASE)

        val NAME_STOP = Regex(
            """\s+\+?(?:252)?[0-9]{7,15}\b|\s+\(|\s+Tariikhda\b|\s+Haraaga\w*\b|\s+Tell\s+No\b|\s+Service\s+charge\b""",
            RegexOption.IGNORE_CASE
        )

        val OTP = Regex(
            """\b\d{4,8}\s+is\s+your\s+(?:OTP|verification|login)\b""",
            RegexOption.IGNORE_CASE
        )
        val CODE_IS = Regex("""\bCode\s+is\s+\d{4,8}\b""", RegexOption.IGNORE_CASE)
        val VERIFICATION = Regex(
            """\b(?:verification|login)\s+code\b|\bdo\s+not\s+share\b""",
            RegexOption.IGNORE_CASE
        )
    }
}
