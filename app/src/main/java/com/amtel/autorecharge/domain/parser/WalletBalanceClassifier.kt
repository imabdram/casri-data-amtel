package com.amtel.autorecharge.domain.parser

import com.amtel.autorecharge.domain.model.ParsedSms
import com.amtel.autorecharge.domain.model.WalletType
import kotlin.math.abs

data class WalletBalanceUpdate(
    val wallet: WalletType,
    val balance: Double,
    val currency: String
)

/**
 * Maps a successfully parsed payment SMS to a wallet balance.
 *
 * Only values produced by a trusted parser are considered. The classifier additionally
 * rejects messages whose balance is missing, negative, non-finite, stated more than once with
 * different values, or whose currency is not unambiguous. It never stores the SMS body.
 */
object WalletBalanceClassifier {

    private val usdPattern = Regex("""\bUSD\b""", RegexOption.IGNORE_CASE)
    private val slshPattern = Regex("""\bSLSH\b|\bSomaliland\s+Shilling\b""", RegexOption.IGNORE_CASE)
    private val balanceMarkerPattern = Regex(
        """Haraaga\w*\s*:?\s*waa\s*:?\s*(?:USD\s*)?\$?\s*([0-9]+(?:\.[0-9]+)?)""",
        RegexOption.IGNORE_CASE
    )

    fun classify(payment: ParsedSms.Payment): WalletBalanceUpdate? {
        val balance = payment.balance ?: return null
        if (!balance.isFinite() || balance < 0.0) return null

        val statedBalances = balanceMarkerPattern.findAll(payment.rawSms)
            .mapNotNull { it.groupValues[1].toDoubleOrNull() }
            .distinct()
            .toList()
        if (statedBalances.size != 1) return null
        if (abs(statedBalances.single() - balance) > AMOUNT_EPSILON) return null

        val wallet = walletFor(payment.provider, payment.rawSms) ?: return null
        val currency = currencyFor(payment.rawSms) ?: return null
        return WalletBalanceUpdate(wallet, balance, currency)
    }

    fun walletFor(provider: String, rawSms: String): WalletType? = when (provider.uppercase()) {
        // The sender identifies the wallet. A Sahal message can mention "Telesom ZAAD"
        // (the payer's network) while the balance it reports is the Sahal wallet.
        "SAHAL" -> WalletType.SAHAL
        "EVC" -> WalletType.EVCPLUS
        "MYCASH" -> WalletType.MYCASH
        else -> null
    }

    fun currencyFor(rawSms: String): String? {
        val hasUsd = usdPattern.containsMatchIn(rawSms) || rawSms.contains('$')
        val hasSlsh = slshPattern.containsMatchIn(rawSms)
        return when {
            hasUsd && hasSlsh -> null
            hasUsd -> "USD"
            hasSlsh -> "SLSH"
            else -> null
        }
    }

    private const val AMOUNT_EPSILON = 0.0001
}
