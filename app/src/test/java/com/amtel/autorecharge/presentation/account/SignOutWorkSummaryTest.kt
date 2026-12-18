package com.amtel.autorecharge.presentation.account

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SignOutWorkSummaryTest {

    @Test
    fun noConfirmationWhenNothingWouldChange() {
        assertFalse(
            SignOutPromptPolicy.shouldConfirm(
                masterSwitchOn = false,
                work = SignOutWorkSummary(),
                pendingUploads = 0
            )
        )
    }

    @Test
    fun confirmationWhenAutomaticRechargeIsOn() {
        assertTrue(
            SignOutPromptPolicy.shouldConfirm(
                masterSwitchOn = true,
                work = SignOutWorkSummary(),
                pendingUploads = 0
            )
        )
    }

    @Test
    fun confirmationWhenQueuedRechargeExistsEvenIfAutomationIsOff() {
        assertTrue(
            SignOutPromptPolicy.shouldConfirm(
                masterSwitchOn = false,
                work = SignOutWorkSummary(queued = 2),
                pendingUploads = 0
            )
        )
    }

    @Test
    fun confirmationWhenCustomerUploadsArePending() {
        assertTrue(
            SignOutPromptPolicy.shouldConfirm(
                masterSwitchOn = false,
                work = SignOutWorkSummary(),
                pendingUploads = 3
            )
        )
    }

    @Test
    fun unstoppableWorkCoversSendingAndAwaitingConfirmationOnly() {
        assertFalse(SignOutWorkSummary(queued = 4).hasUnstoppableWork)
        assertTrue(SignOutWorkSummary(sending = 1).hasUnstoppableWork)
        assertTrue(SignOutWorkSummary(awaitingConfirmation = 1).hasUnstoppableWork)
    }
}
