package com.amtel.autorecharge.presentation.onboarding

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AccountPromptEligibilityTest {

    @Test
    fun `offers prompt when configured signed out and unseen`() {
        assertTrue(
            AccountPromptEligibility.shouldOffer(
                apiConfigured = true,
                signedIn = false,
                passwordChangeRequired = false,
                promptSeen = false
            )
        )
    }

    @Test
    fun `does not offer when api is not configured`() {
        assertFalse(
            AccountPromptEligibility.shouldOffer(
                apiConfigured = false,
                signedIn = false,
                passwordChangeRequired = false,
                promptSeen = false
            )
        )
    }

    @Test
    fun `does not offer when already signed in`() {
        assertFalse(
            AccountPromptEligibility.shouldOffer(
                apiConfigured = true,
                signedIn = true,
                passwordChangeRequired = false,
                promptSeen = false
            )
        )
    }

    @Test
    fun `does not offer while password change is required`() {
        assertFalse(
            AccountPromptEligibility.shouldOffer(
                apiConfigured = true,
                signedIn = false,
                passwordChangeRequired = true,
                promptSeen = false
            )
        )
    }

    @Test
    fun `does not offer again after it was seen`() {
        assertFalse(
            AccountPromptEligibility.shouldOffer(
                apiConfigured = true,
                signedIn = false,
                passwordChangeRequired = false,
                promptSeen = true
            )
        )
    }
}
