package com.amtel.autorecharge.presentation.unknown

import org.junit.Assert.assertEquals
import org.junit.Test

class UnknownPaymentsHeaderTest {

    @Test
    fun `no payments says nothing needs attention`() {
        assertEquals(
            "Nothing needs attention",
            unknownPaymentsSubtitle(allCount = 0, todayCount = 0, filter = UnknownPaymentFilter.TODAY)
        )
    }

    @Test
    fun `today subtitle uses today count with singular wording`() {
        assertEquals(
            "1 payment needs review today",
            unknownPaymentsSubtitle(allCount = 5, todayCount = 1, filter = UnknownPaymentFilter.TODAY)
        )
    }

    @Test
    fun `today subtitle uses today count with plural wording`() {
        assertEquals(
            "3 payments need review today",
            unknownPaymentsSubtitle(allCount = 9, todayCount = 3, filter = UnknownPaymentFilter.TODAY)
        )
    }

    @Test
    fun `empty today with older payments says none today`() {
        assertEquals(
            "No payments need review today",
            unknownPaymentsSubtitle(allCount = 4, todayCount = 0, filter = UnknownPaymentFilter.TODAY)
        )
    }

    @Test
    fun `all subtitle uses all count without today suffix`() {
        assertEquals(
            "4 payments need review",
            unknownPaymentsSubtitle(allCount = 4, todayCount = 1, filter = UnknownPaymentFilter.ALL)
        )
    }

    @Test
    fun `all subtitle singular`() {
        assertEquals(
            "1 payment needs review",
            unknownPaymentsSubtitle(allCount = 1, todayCount = 1, filter = UnknownPaymentFilter.ALL)
        )
    }
}
