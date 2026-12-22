package com.amtel.autorecharge.domain.ussd

import org.junit.Assert.assertEquals
import org.junit.Test

class UssdResponseClassifierTest {

    @Test
    fun `a plain confirmation is completed`() {
        assertEquals(
            UssdResponseKind.COMPLETED,
            UssdResponseClassifier.classify("You have successfully recharged 717277574 with \$2.50")
        )
    }

    @Test
    fun `a menu is an interactive prompt`() {
        assertEquals(
            UssdResponseKind.INTERACTIVE_PROMPT,
            UssdResponseClassifier.classify("Amtel\n1. Buy bundle\n2. Check balance")
        )
    }

    @Test
    fun `a request for input is an interactive prompt`() {
        assertEquals(
            UssdResponseKind.INTERACTIVE_PROMPT,
            UssdResponseClassifier.classify("Please enter the amount")
        )
    }

    @Test
    fun `rejection text is an error`() {
        assertEquals(
            UssdResponseKind.ERROR,
            UssdResponseClassifier.classify("Request failed: insufficient balance")
        )
        assertEquals(
            UssdResponseKind.ERROR,
            UssdResponseClassifier.classify("Invalid PIN. Try again.")
        )
    }

    @Test
    fun `a decimal amount is not mistaken for a menu item`() {
        assertEquals(
            UssdResponseKind.COMPLETED,
            UssdResponseClassifier.classify("1.50 USD was recharged")
        )
    }

    @Test
    fun `an empty response is completed`() {
        assertEquals(UssdResponseKind.COMPLETED, UssdResponseClassifier.classify("   "))
    }
}
