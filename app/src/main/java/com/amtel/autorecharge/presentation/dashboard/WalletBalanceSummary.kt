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
 * Builds one row per supported wallet. Missing wallets stay null so the UI can show
 * "Unavailable" instead of guessing zero. If the same wallet is present more than once,
 * the newest update wins.
 */
object WalletBalanceSummary {
    fun rows(balances: List<WalletBalance>, now: Long): List<WalletBalanceRow> {
        val latest = balances
            .groupBy { it.wallet }
            .mapValues { (_, entries) -> entries.maxByOrNull { it.updatedAt } }
        return WalletType.entries.map { wallet ->
            val entry = latest[wallet]
            WalletBalanceRow(
                wallet = wallet,
                balance = entry,
                stale = entry != null && WalletBalancePolicy.isStale(entry.updatedAt, now)
            )
        }
    }
}
