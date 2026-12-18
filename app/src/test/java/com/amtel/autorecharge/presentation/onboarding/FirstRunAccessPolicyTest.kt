package com.amtel.autorecharge.presentation.onboarding

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FirstRunAccessPolicyTest {

    @Test
    fun `fresh install must sign in before onboarding`() {
        assertTrue(
            FirstRunAccessPolicy.requiresSignIn(
                onboardingCompleted = false,
                signedIn = false,
                passwordChangeRequired = false
            )
        )
    }

    @Test
    fun `initial password change keeps the first-run gate closed`() {
        assertTrue(
            FirstRunAccessPolicy.requiresSignIn(
                onboardingCompleted = false,
                signedIn = true,
                passwordChangeRequired = true
            )
        )
    }

    @Test
    fun `signed-in first run continues to onboarding`() {
        assertFalse(
            FirstRunAccessPolicy.requiresSignIn(
                onboardingCompleted = false,
                signedIn = true,
                passwordChangeRequired = false
            )
        )
    }

    @Test
    fun `completed onboarding is not retroactively gated and stays usable offline`() {
        assertFalse(
            FirstRunAccessPolicy.requiresSignIn(
                onboardingCompleted = true,
                signedIn = false,
                passwordChangeRequired = false
            )
        )
    }
}
