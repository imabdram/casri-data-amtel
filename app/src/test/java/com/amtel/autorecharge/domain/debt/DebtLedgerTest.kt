package com.amtel.autorecharge.domain.debt

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DebtLedgerTest {

    @Test
    fun `applyPayment reduces debt when payment is smaller`() {
        val result = DebtLedger.applyPayment(currentDebt = 10.0, amount = 4.0)
        assertEquals(4.0, result.appliedAmount, 0.0001)
        assertEquals(6.0, result.balanceAfter, 0.0001)
        assertFalse(result.cleared)
        assertEquals(0.0, result.excessAmount, 0.0001)
    }

    @Test
    fun `applyPayment clears debt and reports overpayment excess`() {
        val result = DebtLedger.applyPayment(currentDebt = 5.0, amount = 8.0)
        assertEquals(5.0, result.appliedAmount, 0.0001)
        assertEquals(0.0, result.balanceAfter, 0.0001)
        assertTrue(result.cleared)
        assertEquals(3.0, result.excessAmount, 0.0001)
    }

    @Test
    fun `addDebt increments the existing balance`() {
        val result = DebtLedger.addDebt(currentDebt = 4.5, amount = 2.25)
        assertNotNull(result)
        assertEquals(6.75, result!!.balanceAfter, 0.0001)
        assertEquals(4.5, result.balanceBefore, 0.0001)
        assertEquals(2.25, result.appliedAmount, 0.0001)
    }

    @Test
    fun `addDebt rejects zero and non-finite amounts`() {
        assertNull(DebtLedger.addDebt(currentDebt = 4.5, amount = 0.0))
        assertNull(DebtLedger.addDebt(currentDebt = 4.5, amount = Double.NaN))
        assertNull(DebtLedger.addDebt(currentDebt = 4.5, amount = Double.POSITIVE_INFINITY))
    }

    @Test
    fun `recordPayment reduces debt and refuses when there is no debt`() {
        val result = DebtLedger.recordPayment(currentDebt = 7.0, amount = 3.0)
        assertNotNull(result)
        assertEquals(4.0, result!!.balanceAfter, 0.0001)
        assertNull(DebtLedger.recordPayment(currentDebt = 0.0, amount = 3.0))
    }

    @Test
    fun `reverseBalance keeps newer events by undoing only the old event change`() {
        // Payment changed 10 -> 5, then a later manual add changed 5 -> 8.
        // Reversing the payment must add its $5 back, giving 13, not restore the stale 10.
        assertEquals(13.0, DebtLedger.reverseBalance(8.0, balanceBefore = 10.0, balanceAfter = 5.0), 0.0001)
    }

    @Test
    fun `reverseBalance never goes below zero`() {
        assertEquals(0.0, DebtLedger.reverseBalance(1.0, balanceBefore = 2.0, balanceAfter = 5.0), 0.0001)
    }
}
