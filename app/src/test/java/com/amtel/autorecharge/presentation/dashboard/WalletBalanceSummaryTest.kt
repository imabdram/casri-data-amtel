package com.amtel.autorecharge.presentation.dashboard

import com.amtel.autorecharge.domain.model.WalletBalance
import com.amtel.autorecharge.domain.model.WalletBalancePolicy
import com.amtel.autorecharge.domain.model.WalletType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WalletBalanceSummaryTest {

    private val now = 1_700_000_000_000L

    private fun balance(wallet: WalletType, amount: Double, updatedAt: Long) =
        WalletBalance(wallet, amount, "USD", updatedAt)

    @Test
    fun `missing balances are unavailable and never zero`() {
        val rows = WalletBalanceSummary.rows(emptyList(), now)

        assertEquals(WalletType.entries, rows.map { it.wallet })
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
    fun `fresh balance is not stale`() {
        val row = WalletBalanceSummary.rows(
            listOf(balance(WalletType.MYCASH, 3.0, now - 60_000)),
            now
        ).first { it.wallet == WalletType.MYCASH }

        assertFalse(row.stale)
    }

    @Test
    fun `old balance is flagged stale but still shown`() {
        val old = now - WalletBalancePolicy.STALE_AFTER_MS - 1
        val row = WalletBalanceSummary.rows(
            listOf(balance(WalletType.EVCPLUS, 12.0, old)),
            now
        ).first { it.wallet == WalletType.EVCPLUS }

        assertTrue(row.stale)
        assertEquals(12.0, row.balance?.balance)
    }

    @Test
    fun `wallets are returned in the required display order`() {
        val rows = WalletBalanceSummary.rows(emptyList(), now)
        assertEquals(
            listOf(WalletType.SAHAL, WalletType.EVCPLUS, WalletType.ZAAD, WalletType.MYCASH),
            rows.map { it.wallet }
        )
        assertNull(rows.first().balance)
    }
}
