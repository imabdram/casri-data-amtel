package com.amtel.autorecharge.domain.parser

/**
 * Reads the provider named at the start of an SMS body, e.g. `[SAHAL] ...` or `[-EVCPLUS-] ...`.
 *
 * Used only to update wallet balances when the sender is not a configured trusted ID. Payments
 * and recharges still require a trusted sender.
 */
object SmsProviderHeader {

    fun providerOf(body: String): String? {
        val text = body.trimStart()
        return when {
            text.startsWith("[SAHAL]", ignoreCase = true) -> "SAHAL"
            text.startsWith("[EVCPLUS]", ignoreCase = true) ||
                text.startsWith("[-EVCPLUS-]", ignoreCase = true) -> "EVC"
            text.startsWith("-MYCASH-", ignoreCase = true) ||
                text.startsWith("MYCASH-", ignoreCase = true) -> "MYCASH"
            else -> null
        }
    }
}
