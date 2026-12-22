package com.amtel.autorecharge.presentation.dashboard

import com.amtel.autorecharge.domain.model.WalletBalance
import com.amtel.autorecharge.domain.model.WalletBalancePolicy
import com.amtel.autorecharge.domain.model.WalletType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WalletBalanceSummaryTest {

    private val now = 1_700_000_000_000L

    private fun balance(wallet: WalletType, amount: Double, updatedAt: Long) =
        WalletBalance(wallet, amount, "USD", updatedAt)

    @Test
    fun `missing optional wallets are hidden and MyCash remains visible`() {
        val rows = WalletBalanceSummary.rows(emptyList(), now)

        assertEquals(listOf(WalletType.MYCASH), rows.map { it.wallet })
        assertTrue(rows.all { it.balance == null })
        assertTrue(rows.none { it.balance?.balance == 0.0 })
    }

    @Test
    fun `latest balance replaces an older balance for the same wallet`() {
        val rows = WalletBalanceSummary.rows(
            listOf(
                balance(WalletType.SAHAL, 5.0, now - 10_000),
                balance(WalletType.SAHAL, 8.5, now - 1_000)
            ),
            now
        )

        assertEquals(8.5, rows.first { it.wallet == WalletType.SAHAL }.balance?.balance)
    }

    @Test
    fun `fresh balance is shown`() {
        val row = WalletBalanceSummary.rows(
            listOf(balance(WalletType.MYCASH, 3.0, now - 60_000)),
            now
        ).first { it.wallet == WalletType.MYCASH }

        assertEquals(3.0, row.balance?.balance)
    }

    @Test
    fun `balance older than a day is hidden`() {
        val old = now - WalletBalancePolicy.STALE_AFTER_MS - 1
        val rows = WalletBalanceSummary.rows(
            listOf(balance(WalletType.EVCPLUS, 12.0, old)),
            now
        )

        assertEquals(listOf(WalletType.MYCASH), rows.map { it.wallet })
        assertEquals(null, rows.single().balance)
    }

    @Test
    fun `phantom Zaad rows are hidden`() {
        val rows = WalletBalanceSummary.rows(
            listOf(balance(WalletType.ZAAD, 4.0, now)),
            now
        )

        assertEquals(listOf(WalletType.MYCASH), rows.map { it.wallet })
    }

    @Test
    fun `wallets are returned in the required display order`() {
        val rows = WalletBalanceSummary.rows(
            listOf(balance(WalletType.EVCPLUS, 4.0, now)),
            now
        )
        assertEquals(
            listOf(WalletType.EVCPLUS, WalletType.MYCASH),
            rows.map { it.wallet }
        )
        assertEquals(4.0, rows.first().balance?.balance)
    }
}
