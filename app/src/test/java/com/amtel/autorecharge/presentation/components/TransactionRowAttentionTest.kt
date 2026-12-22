package com.amtel.autorecharge.presentation.components

import com.amtel.autorecharge.data.local.model.TransactionListItem
import com.amtel.autorecharge.domain.model.PlanType
import com.amtel.autorecharge.domain.model.TransactionStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TransactionRowAttentionTest {

    private fun item(
        status: TransactionStatus,
        errorMessage: String? = null
    ) = TransactionListItem(
        id = 1L,
        customerId = 2L,
        customerName = "Test Customer",
        payingNumber = "0711111111",
        rechargeNumber = "717277574",
        amount = 2.5,
        plan = PlanType.BULAAL,
        status = status,
        timestamp = 1L,
        errorMessage = errorMessage
    )

    @Test
    fun `failed row shows stored reason and allows retry`() {
        val attention = item(TransactionStatus.FAILED, "USSD failed with code 1").attention()

        assertEquals("USSD failed with code 1", attention.reason)
        assertTrue(attention.canRetry)
    }

    @Test
    fun `failed row with blank reason uses a safe fallback`() {
        val attention = item(TransactionStatus.FAILED, "   ").attention()

        assertTrue(attention.reason!!.isNotBlank())
        assertTrue(attention.canRetry)
    }

    @Test
    fun `uncertain row warns to check the balance and has no one-tap retry`() {
        val attention = item(TransactionStatus.UNCERTAIN).attention()

        assertTrue(attention.reason!!.contains("balance"))
        assertFalse(attention.canRetry)
    }

    @Test
    fun `manual review row shows reason without a one-tap retry`() {
        val attention = item(TransactionStatus.MANUAL_REVIEW, "Possible duplicate recharge").attention()

        assertEquals("Possible duplicate recharge", attention.reason)
        assertFalse(attention.canRetry)
    }

    @Test
    fun `invalid amount row shows a bundle hint without retry`() {
        val attention = item(TransactionStatus.INVALID_AMOUNT).attention()

        assertTrue(attention.reason!!.contains("bundle"))
        assertFalse(attention.canRetry)
    }

    @Test
    fun `confirmed row has no attention reason`() {
        val attention = item(TransactionStatus.CONFIRMED).attention()

        assertNull(attention.reason)
        assertFalse(attention.canRetry)
    }

    @Test
    fun `queued row has no attention reason`() {
        val attention = item(TransactionStatus.QUEUED).attention()

        assertNull(attention.reason)
        assertFalse(attention.canRetry)
    }
}
