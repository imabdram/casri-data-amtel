package com.amtel.autorecharge.presentation.dashboard

import com.amtel.autorecharge.domain.model.WalletBalance
import com.amtel.autorecharge.domain.model.WalletBalancePolicy
import com.amtel.autorecharge.domain.model.WalletType

data class WalletBalanceRow(
    val wallet: WalletType,
    val balance: WalletBalance?,
    val stale: Boolean
)

/**
 * Builds rows only for wallets that have been observed, while always keeping MyCash visible
 * because it is the wallet used for Amtel card top-ups. Missing optional wallets are omitted
 * instead of filling the Dashboard with unavailable rows.
 */
object WalletBalanceSummary {
    fun rows(balances: List<WalletBalance>, now: Long): List<WalletBalanceRow> {
        // Zaad is not an observable wallet: no sender maps to it. Old builds wrote phantom
        // ZAAD rows from any Sahal message that mentioned "Telesom ZAAD"; hide those.
        val latest = balances
            .filter { it.wallet != WalletType.ZAAD }
            .groupBy { it.wallet }
            .mapValues { (_, entries) -> entries.maxByOrNull { it.updatedAt } }
        val visibleWallets = latest.keys + WalletType.MYCASH
        return WalletType.entries.filter { it in visibleWallets }.map { wallet ->
            val entry = latest[wallet]
            WalletBalanceRow(
                wallet = wallet,
                balance = entry,
                stale = entry != null && WalletBalancePolicy.isStale(entry.updatedAt, now)
            )
        }
    }
}
