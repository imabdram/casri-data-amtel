package com.amtel.autorecharge.presentation.dashboard

import com.amtel.autorecharge.domain.model.WalletBalance
import com.amtel.autorecharge.domain.model.WalletBalancePolicy
import com.amtel.autorecharge.domain.model.WalletType

data class WalletBalanceRow(
    val wallet: WalletType,
    val balance: WalletBalance?
)

/**
 * Builds rows only for wallets that have been observed, while always keeping MyCash visible
 * because it is the wallet used for Amtel card top-ups. Missing optional wallets are omitted
 * instead of filling the Dashboard with unavailable rows, and a balance that has not been
 * refreshed for a day is hidden rather than shown as an old number.
 */
object WalletBalanceSummary {
    fun rows(balances: List<WalletBalance>, now: Long): List<WalletBalanceRow> {
        // Zaad is not an observable wallet: no sender maps to it. Old builds wrote phantom
        // ZAAD rows from any Sahal message that mentioned "Telesom ZAAD"; hide those.
        val latest = balances
            .filter { it.wallet != WalletType.ZAAD }
            .groupBy { it.wallet }
            .mapValues { (_, entries) -> entries.maxByOrNull { it.updatedAt } }
        val fresh = latest.filterValues { entry ->
            entry != null && !WalletBalancePolicy.isStale(entry.updatedAt, now)
        }
        val visibleWallets = fresh.keys + WalletType.MYCASH
        return WalletType.entries.filter { it in visibleWallets }.map { wallet ->
            WalletBalanceRow(wallet = wallet, balance = fresh[wallet])
        }
    }
}
