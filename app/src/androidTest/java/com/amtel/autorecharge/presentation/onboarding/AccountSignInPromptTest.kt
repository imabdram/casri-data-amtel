package com.amtel.autorecharge.presentation.onboarding

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.amtel.autorecharge.presentation.theme.CasriDataAmtelTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Compose UI tests for the optional first-run sign-in prompt. No real sign-in is performed. */
@RunWith(AndroidJUnit4::class)
class AccountSignInPromptTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun promptShowsContentAndDoesNotSignInAutomatically() {
        var signIn = 0
        var later = 0
        composeRule.setContent {
            CasriDataAmtelTheme {
                AccountSignInPromptDialog(onSignIn = { signIn++ }, onLater = { later++ })
            }
        }

        composeRule.onNodeWithText("Sign in to sync customers").assertIsDisplayed()
        composeRule.onNodeWithText(
            "Sync customer records across your authorized phones. " +
                "You can keep using local recharge offline."
        ).assertIsDisplayed()
        composeRule.waitForIdle()

        assertEquals(0, signIn)
        assertEquals(0, later)
    }

    @Test
    fun signInButtonInvokesOnlySignIn() {
        var signIn = 0
        var later = 0
        composeRule.setContent {
            CasriDataAmtelTheme {
                AccountSignInPromptDialog(onSignIn = { signIn++ }, onLater = { later++ })
            }
        }

        composeRule.onNodeWithText("Sign in").performClick()

        assertEquals(1, signIn)
        assertEquals(0, later)
    }

    @Test
    fun laterButtonInvokesOnlyLater() {
        var signIn = 0
        var later = 0
        composeRule.setContent {
            CasriDataAmtelTheme {
                AccountSignInPromptDialog(onSignIn = { signIn++ }, onLater = { later++ })
            }
        }

        composeRule.onNodeWithText("Later").performClick()

        assertEquals(1, later)
        assertEquals(0, signIn)
    }
}
