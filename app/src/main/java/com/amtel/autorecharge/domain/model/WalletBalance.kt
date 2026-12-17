package com.amtel.autorecharge.domain.model

/** Wallet identities shown by the Dashboard balance summary. */
enum class WalletType(val displayName: String) {
    SAHAL("Sahal"),
    EVCPLUS("EVCPLUS"),
    ZAAD("Zaad"),
    MYCASH("MyCash")
}

/**
 * Latest balance for one wallet. [updatedAt] is the provider event time when the SMS contains
 * one, otherwise the phone receive time. [source] is a safe label such as "SMS"; it never
 * contains the sender, phone number, or message body.
 */
data class WalletBalance(
    val wallet: WalletType,
    val balance: Double,
    val currency: String,
    val updatedAt: Long,
    val source: String = SOURCE_SMS
) {
    companion object {
        const val SOURCE_SMS = "SMS"
    }
}

object WalletBalancePolicy {
    /** A balance older than one day is still shown, but marked stale. */
    const val STALE_AFTER_MS = 24 * 60 * 60 * 1000L

    fun isStale(updatedAt: Long, now: Long): Boolean =
        now - updatedAt >= STALE_AFTER_MS
}
