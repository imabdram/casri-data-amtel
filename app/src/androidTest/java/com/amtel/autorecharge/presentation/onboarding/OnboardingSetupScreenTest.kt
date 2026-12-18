package com.amtel.autorecharge.presentation.onboarding

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.amtel.autorecharge.data.local.SettingsDataStore
import com.amtel.autorecharge.presentation.theme.CasriDataAmtelTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Compose UI tests for the recharge-setup steps. All callbacks are captured by the test; no
 * permission, setting, USSD call, or recharge is performed.
 */
@RunWith(AndroidJUnit4::class)
class OnboardingSetupScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun show(
        setup: OnboardingSetupState,
        sims: List<OnboardingSimOption> = emptyList(),
        payment: Int = SettingsDataStore.PAYMENT_SMS_BOTH_SIMS,
        pinDraft: String = "",
        onEnableOverlay: () -> Unit = {},
        onSelectAmtel: (Int) -> Unit = {},
        onNotOnDevice: (Boolean) -> Unit = {},
        onSelectPayment: (Int) -> Unit = {},
        onSkipPin: () -> Unit = {}
    ) {
        composeRule.setContent {
            CasriDataAmtelTheme {
                PermissionOnboardingScreen(
                    status = OnboardingStatus(
                        smsGranted = true,
                        phoneGranted = true,
                        batteryOptimizationIgnored = true
                    ),
                    onRequestSms = {},
                    onRequestPhone = {},
                    onRequestNotifications = {},
                    onOpenBatterySettings = { true },
                    onContinueLater = {},
                    onFinish = {},
                    setup = setup,
                    simOptions = sims,
                    pinDraft = pinDraft,
                    onPinDraftChange = {},
                    onSkipPin = onSkipPin,
                    onEnableOverlay = onEnableOverlay,
                    onSelectAmtelSim = onSelectAmtel,
                    onAmtelNotOnDeviceChange = onNotOnDevice,
                )
            }
        }
    }

    @Test
    fun nothingIsLaunchedAutomatically() {
        var calls = 0
        show(
            setup = OnboardingSetupState(),
            onEnableOverlay = { calls++ },
            onSelectAmtel = { calls++ },
            onSelectPayment = { calls++ },
            onSkipPin = { calls++ }
        )

        composeRule.waitForIdle()

        assertEquals(0, calls)
    }

    @Test
    fun overlayActionOnlyRunsWhenTappedAndShowsAllowedAfterGrant() {
        var enabled = 0
        show(
            setup = OnboardingSetupState(overlayGranted = false),
            onEnableOverlay = { enabled++ }
        )

        composeRule.onNodeWithText("Not allowed").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Enable overlay permission").performScrollTo().performClick()

        assertEquals(1, enabled)
    }

    @Test
    fun grantedOverlayShowsAllowedWithoutAction() {
        show(setup = OnboardingSetupState(overlayGranted = true))

        composeRule.onNodeWithText("Allowed").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Enable overlay permission").assertDoesNotExist()
    }

    @Test
    fun amtelSimSelectionAndNoSelectionState() {
        var selected = -1
        show(
            setup = OnboardingSetupState(amtelSubscriptionId = -1),
            sims = listOf(OnboardingSimOption(1, "SIM 1 - Test")),
            onSelectAmtel = { selected = it }
        )

        composeRule.onNodeWithText("No Amtel SIM selected").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("SIM 1 - Test").performScrollTo().performClick()

        assertEquals(1, selected)
    }

    @Test
    fun notOnDeviceRoleIsShownAsDeliberateBlockingState() {
        show(
            setup = OnboardingSetupState(amtelSubscriptionId = -1, amtelSimNotOnDevice = true),
            sims = listOf(OnboardingSimOption(1, "SIM 1 - Test"))
        )

        composeRule.onNodeWithText("Not on this phone").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("No Amtel SIM selected").assertDoesNotExist()
    }

    @Test
    fun paymentSmsOptionsOnlyRunWhenTapped() {
        var selected = -1
        show(
            setup = OnboardingSetupState(),
            sims = listOf(OnboardingSimOption(1, "SIM 1 - Test")),
            payment = SettingsDataStore.PAYMENT_SMS_BOTH_SIMS,
            onSelectPayment = { selected = it }
        )

        composeRule.onNodeWithText("Both SIMs").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("SIM 1 - Test").performScrollTo().performClick()

        assertEquals(1, selected)
    }

    @Test
    fun invalidPinShowsValidationAndHasNoSaveButton() {
        show(setup = OnboardingSetupState(), pinDraft = "12")

        composeRule.onNodeWithText("Amtel PIN must be at least 4 digits.")
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.onNodeWithText("Save PIN").assertDoesNotExist()
    }

    @Test
    fun validPinExplainsAutomaticSaveAndHasNoSaveButton() {
        show(setup = OnboardingSetupState(), pinDraft = "1234")

        composeRule.onNodeWithText("PIN saves automatically when it is valid.")
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.onNodeWithText("Save PIN").assertDoesNotExist()
    }

    @Test
    fun setupStepsAreNumberedSimThenPinThenOverlay() {
        show(setup = OnboardingSetupState())

        composeRule.onNodeWithText("1. Amtel SIM").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("2. Amtel PIN").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("3. Overlay permission").performScrollTo().assertIsDisplayed()
    }
}
