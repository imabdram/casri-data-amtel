package com.amtel.autorecharge.presentation.onboarding

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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

/**
 * Compose UI tests for first-run onboarding. All actions are captured by the test; no real
 * permission request, settings screen, or recharge is performed.
 */
@RunWith(AndroidJUnit4::class)
class PermissionOnboardingScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    private class Counters {
        var sms = 0
        var phone = 0
        var notifications = 0
        var battery = 0
        var continued = 0
        var finished = 0
    }

    private fun show(
        status: OnboardingStatus = OnboardingStatus(),
        batterySettingsOpen: Boolean = true
    ): Counters {
        val counters = Counters()
        composeRule.setContent {
            CasriDataAmtelTheme {
                PermissionOnboardingScreen(
                    status = status,
                    onRequestSms = { counters.sms++ },
                    onRequestPhone = { counters.phone++ },
                    onRequestNotifications = { counters.notifications++ },
                    onOpenBatterySettings = {
                        counters.battery++
                        batterySettingsOpen
                    },
                    onContinueLater = { counters.continued++ },
                    onFinish = { counters.finished++ }
                )
            }
        }
        return counters
    }

    @Test
    fun noActionLaunchesAutomatically() {
        val counters = show()

        composeRule.waitForIdle()

        assertEquals(0, counters.sms)
        assertEquals(0, counters.phone)
        assertEquals(0, counters.notifications)
        assertEquals(0, counters.battery)
    }

    @Test
    fun tappingSmsLaunchesOnlySmsAndDoesNotAdvance() {
        val counters = Counters()
        composeRule.setContent {
            var status by remember { mutableStateOf(OnboardingStatus()) }
            CasriDataAmtelTheme {
                PermissionOnboardingScreen(
                    status = status,
                    onRequestSms = {
                        counters.sms++
                        status = status.copy(smsGranted = true)
                    },
                    onRequestPhone = { counters.phone++ },
                    onRequestNotifications = { counters.notifications++ },
                    onOpenBatterySettings = {
                        counters.battery++
                        true
                    },
                    onContinueLater = { counters.continued++ },
                    onFinish = { counters.finished++ }
                )
            }
        }

        composeRule.onNodeWithText("Allow SMS access").performClick()
        composeRule.waitForIdle()

        assertEquals(1, counters.sms)
        assertEquals(0, counters.phone)
        assertEquals(0, counters.notifications)
        assertEquals(0, counters.battery)
    }

    @Test
    fun notificationActionOnlyRunsWhenTapped() {
        val counters = show(
            OnboardingStatus(notificationsRequired = true, notificationsGranted = false)
        )

        composeRule.onNodeWithText("Allow notifications").performClick()

        assertEquals(1, counters.notifications)
        assertEquals(0, counters.sms)
        assertEquals(0, counters.phone)
        assertEquals(0, counters.battery)
    }

    @Test
    fun batteryActionOnlyRunsWhenTapped() {
        val counters = show()

        composeRule.onNodeWithText("Open battery settings").performClick()

        assertEquals(1, counters.battery)
        assertEquals(0, counters.sms)
        assertEquals(0, counters.phone)
    }

    @Test
    fun lockedScreenLimitsAreExplained() {
        show()

        composeRule.onNodeWithText(
            "Silent USSD may work while the phone is locked. Interactive USSD prompts can require unlocking and user input."
        ).assertIsDisplayed()
        composeRule.onNodeWithText(
            "A recharge is not successful until the app receives the expected confirmation SMS."
        ).assertIsDisplayed()
    }

    @Test
    fun batterySettingsFallbackIsShownWhenNoSettingsActivityOpens() {
        show(batterySettingsOpen = false)

        composeRule.onNodeWithText("Open battery settings").performClick()

        composeRule.onNodeWithText(
            "Could not open battery settings. Open Android Settings → Apps → casri data amtel → Battery and choose Unrestricted."
        ).assertIsDisplayed()
    }

    @Test
    fun continueLaterDismissesWithoutRequestingAnything() {
        val counters = show()

        composeRule.onNodeWithText("Continue later").performClick()

        assertEquals(1, counters.continued)
        assertEquals(0, counters.sms)
        assertEquals(0, counters.phone)
        assertEquals(0, counters.notifications)
        assertEquals(0, counters.battery)
    }

    @Test
    fun allSatisfiedShowsAllSetAndFinishes() {
        val counters = show(
            OnboardingStatus(
                smsGranted = true,
                phoneGranted = true,
                notificationsRequired = false,
                batteryOptimizationIgnored = true
            )
        )

        composeRule.onNodeWithText("All set").assertIsDisplayed()
        composeRule.onNodeWithText("Continue to app").performClick()

        assertEquals(1, counters.finished)
        assertEquals(0, counters.continued)
    }
}
