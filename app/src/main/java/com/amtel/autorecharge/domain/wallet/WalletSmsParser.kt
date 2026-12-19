package com.amtel.autorecharge.domain.wallet

/**
 * Provider-neutral SMS parser for wallet statement messages.
 *
 * Adding a provider means writing one implementation and registering it:
 * ```
 * val registry = WalletParserRegistry(
 *     listOf(MycashWalletSmsParser(), HormuudWalletSmsParser())
 * )
 * ```
 * The balance engine, CSV importer and storage code never change.
 */
interface WalletSmsParser {
    val provider: String

    /** Cheap check before the parser does any real work. */
    fun canParse(body: String): Boolean

    fun parse(body: String): WalletSmsParseResult
}

sealed interface WalletSmsParseResult {
    /** A financial event, with a reported balance when the provider included one. */
    data class Transaction(val transaction: WalletTransaction) : WalletSmsParseResult

    /** A provider message that must not affect the balance (OTP, verification, links). */
    data object Noise : WalletSmsParseResult

    /** Not a message for this provider. */
    data object NotMine : WalletSmsParseResult
}

class WalletParserRegistry(
    private val parsers: List<WalletSmsParser>
) {
    fun parse(body: String): WalletSmsParseResult {
        val parser = parsers.firstOrNull { it.canParse(body) } ?: return WalletSmsParseResult.NotMine
        return parser.parse(body)
    }
}
