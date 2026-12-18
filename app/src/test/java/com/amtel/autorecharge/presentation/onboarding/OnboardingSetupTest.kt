package com.amtel.autorecharge.presentation.onboarding

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OnboardingSetupTest {

    private val complete = OnboardingSetupState(
        overlayEnabled = true,
        overlayGranted = true,
        amtelSubscriptionId = 1,
        amtelSimNotOnDevice = false,
        pinConfigured = true
    )

    @Test
    fun `steps are in the required order`() {
        assertEquals(
            listOf("AMTEL_SIM", "AMTEL_PIN", "OVERLAY"),
            OnboardingSetupStep.entries.map { it.name }
        )
        assertEquals(listOf(1, 2, 3), OnboardingSetupStep.entries.map { it.position })
    }

    @Test
    fun `complete setup has no incomplete step`() {
        assertTrue(complete.allStepsSatisfied)
        assertNull(complete.firstIncompleteStep)
    }

    @Test
    fun `overlay is required only when the overlay setting is enabled`() {
        val enabledMissing = complete.copy(overlayGranted = false)
        assertFalse(enabledMissing.isSatisfied(OnboardingSetupStep.OVERLAY))

        val disabledMissing = complete.copy(overlayGranted = false, overlayEnabled = false)
        assertTrue(disabledMissing.isSatisfied(OnboardingSetupStep.OVERLAY))
    }

    @Test
    fun `no amtel sim selected is incomplete`() {
        val state = complete.copy(amtelSubscriptionId = -1)
        assertFalse(state.isSatisfied(OnboardingSetupStep.AMTEL_SIM))
        assertEquals(OnboardingSetupStep.AMTEL_SIM, state.firstIncompleteStep)
    }

    @Test
    fun `not-on-device role is a deliberate but blocking amtel sim state`() {
        val state = complete.copy(amtelSubscriptionId = -1, amtelSimNotOnDevice = true)
        assertTrue(state.isSatisfied(OnboardingSetupStep.AMTEL_SIM))
    }

    @Test
    fun `pin step needs a saved pin or an explicit no-pin choice`() {
        val undecided = complete.copy(pinConfigured = false, pinSkipped = false)
        assertFalse(undecided.isSatisfied(OnboardingSetupStep.AMTEL_PIN))

        assertTrue(undecided.copy(pinConfigured = true).isSatisfied(OnboardingSetupStep.AMTEL_PIN))
        assertTrue(undecided.copy(pinSkipped = true).isSatisfied(OnboardingSetupStep.AMTEL_PIN))
    }

    @Test
    fun `first incomplete step follows the required order`() {
        val state = OnboardingSetupState(
            overlayGranted = false,
            amtelSubscriptionId = -1,
            pinConfigured = false
        )
        assertEquals(OnboardingSetupStep.AMTEL_SIM, state.firstIncompleteStep)

        val pinNext = state.copy(amtelSubscriptionId = 1)
        assertEquals(OnboardingSetupStep.AMTEL_PIN, pinNext.firstIncompleteStep)

        val overlayNext = pinNext.copy(pinConfigured = true)
        assertEquals(OnboardingSetupStep.OVERLAY, overlayNext.firstIncompleteStep)

        assertNull(overlayNext.copy(overlayGranted = true).firstIncompleteStep)
    }

    @Test
    fun `unchecked defaults are never complete`() {
        assertFalse(OnboardingSetupState().allStepsSatisfied)
    }
}
