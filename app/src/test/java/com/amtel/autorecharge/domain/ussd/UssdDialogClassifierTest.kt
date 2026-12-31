package com.amtel.autorecharge.domain.ussd

import org.junit.Assert.assertEquals
import org.junit.Test

class UssdDialogClassifierTest {

    @Test
    fun `a successful recharge dialog is a success`() {
        assertEquals(
            UssdDialogOutcome.SUCCESS,
            UssdDialogClassifier.classify("You have successfully recharged 717277574 with \$2.50")
        )
    }

    @Test
    fun `a menu dialog is a prompt`() {
        assertEquals(
            UssdDialogOutcome.PROMPT,
            UssdDialogClassifier.classify("Amtel\n1. Buy bundle\n2. Check balance")
        )
    }

    @Test
    fun `a failed dialog is a failure`() {
        assertEquals(
            UssdDialogOutcome.FAILURE,
            UssdDialogClassifier.classify("Request failed: insufficient balance")
        )
    }

    @Test
    fun `unclear dialog text is unknown and cannot confirm`() {
        assertEquals(UssdDialogOutcome.UNKNOWN, UssdDialogClassifier.classify(""))
        assertEquals(UssdDialogOutcome.UNKNOWN, UssdDialogClassifier.classify("Thank you"))
    }
}
