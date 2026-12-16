package com.amtel.autorecharge.presentation.onboarding

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OnboardingStatusTest {

    private val satisfied = OnboardingStatus(
        smsGranted = true,
        phoneGranted = true,
        notificationsRequired = true,
        notificationsGranted = true,
        batteryOptimizationIgnored = true
    )

    @Test
    fun `all items satisfied is all set`() {
        assertTrue(satisfied.allSatisfied)
    }

    @Test
    fun `missing sms is not all set`() {
        assertFalse(satisfied.copy(smsGranted = false).allSatisfied)
    }

    @Test
    fun `missing phone is not all set`() {
        assertFalse(satisfied.copy(phoneGranted = false).allSatisfied)
    }

    @Test
    fun `missing notifications blocks only when required`() {
        assertFalse(
            satisfied.copy(notificationsRequired = true, notificationsGranted = false).allSatisfied
        )
        assertTrue(
            satisfied.copy(notificationsRequired = false, notificationsGranted = false).allSatisfied
        )
    }

    @Test
    fun `battery optimization not ignored is not all set`() {
        assertFalse(satisfied.copy(batteryOptimizationIgnored = false).allSatisfied)
    }

    @Test
    fun `defaults are not all set`() {
        assertFalse(OnboardingStatus().allSatisfied)
    }
}
