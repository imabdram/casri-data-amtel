package com.amtel.autorecharge.domain.wallet

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BalanceEngineTest {

    private val engine = BalanceEngine()

    private fun tx(
        id: String,
        type: WalletTransactionType,
        amount: Double,
        balance: Double? = null,
        at: Long = 1_000L
    ) = WalletTransaction(
        id = id,
        provider = "MYCASH",
        type = type,
        amount = amount,
        reportedBalance = balance,
        smsTimestamp = at
    )

    @Test
    fun `first report anchors the calculated balance`() {
        val state = engine.apply(
            tx("1", WalletTransactionType.IN, 10.0, balance = 110.0),
            BalanceState()
        ).state

        assertEquals(110.0, state.current ?: 0.0, 0.001)
        assertEquals(110.0, state.calculatedBalance, 0.001)
        assertEquals(0.0, state.discrepancy, 0.001)
        assertFalse(state.needsReview)
    }

    @Test
    fun `each report updates current and keeps the audit total aligned`() {
        var state = engine.apply(
            tx("1", WalletTransactionType.IN, 10.0, balance = 110.0, at = 1_000),
            BalanceState()
        ).state
        state = engine.apply(
            tx("2", WalletTransactionType.OUT, 10.0, balance = 100.0, at = 2_000),
            state
        ).state

        assertEquals(100.0, state.current ?: 0.0, 0.001)
        assertEquals(100.0, state.calculatedBalance, 0.001)
        assertEquals(0.0, state.discrepancy, 0.001)
    }

    @Test
    fun `top-up without a balance moves only the audit total`() {
        var state = engine.apply(
            tx("1", WalletTransactionType.IN, 0.0, balance = 100.0, at = 1_000),
            BalanceState()
        ).state
        val applied = engine.apply(
            tx("2", WalletTransactionType.TOPUP, 5.0, at = 2_000),
            state
        )
        state = applied.state

        assertEquals(100.0, state.current ?: 0.0, 0.001)
        assertEquals(95.0, state.calculatedBalance, 0.001)
        assertEquals(-5.0, state.discrepancy, 0.001)
        assertTrue(applied.flaggedForReview)
        assertTrue(state.needsReview)
    }

    @Test
    fun `a later report clears a discrepancy`() {
        var state = engine.apply(
            tx("1", WalletTransactionType.IN, 0.0, balance = 100.0, at = 1_000),
            BalanceState()
        ).state
        state = engine.apply(
            tx("2", WalletTransactionType.TOPUP, 5.0, at = 2_000),
            state
        ).state
        state = engine.apply(
            tx("3", WalletTransactionType.IN, 5.0, balance = 100.0, at = 3_000),
            state
        ).state

        assertEquals(100.0, state.current ?: 0.0, 0.001)
        assertEquals(100.0, state.calculatedBalance, 0.001)
        assertEquals(0.0, state.discrepancy, 0.001)
        assertFalse(state.needsReview)
    }

    @Test
    fun `an older report never overwrites the newest current balance`() {
        var state = engine.apply(
            tx("1", WalletTransactionType.IN, 0.0, balance = 100.0, at = 2_000),
            BalanceState()
        ).state
        state = engine.apply(
            tx("2", WalletTransactionType.IN, 10.0, balance = 50.0, at = 1_000),
            state
        ).state

        assertEquals(100.0, state.current ?: 0.0, 0.001)
        assertEquals(100.0, state.lastReportedBalance ?: 0.0, 0.001)
        assertEquals(2_000L, state.lastReportedAt)
        assertEquals(10.0, state.discrepancy, 0.001)
        assertTrue(state.needsReview)
    }

    @Test
    fun `replaying the same transaction is ignored`() {
        val first = engine.apply(
            tx("1", WalletTransactionType.IN, 10.0, balance = 110.0),
            BalanceState()
        )
        val replay = engine.apply(
            tx("1", WalletTransactionType.IN, 10.0, balance = 110.0),
            first.state
        )

        assertTrue(replay.ignoredAsDuplicate)
        assertEquals(first.state, replay.state)
    }

    @Test
    fun `events before the first report do not create a false discrepancy`() {
        var state = engine.apply(
            tx("1", WalletTransactionType.TOPUP, 5.0, at = 1_000),
            BalanceState()
        ).state
        assertNull(state.current)
        assertEquals(0.0, state.discrepancy, 0.001)

        state = engine.apply(
            tx("2", WalletTransactionType.IN, 3.0, balance = 100.0, at = 2_000),
            state
        ).state

        assertEquals(100.0, state.current ?: 0.0, 0.001)
        assertEquals(100.0, state.calculatedBalance, 0.001)
        assertEquals(0.0, state.discrepancy, 0.001)
    }
}
