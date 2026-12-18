package com.amtel.autorecharge.presentation.onboarding

/**
 * Ordered recharge-setup steps shown after the permission explanation.
 *
 * The order is intentional and shared by the UI, tests, and readiness copy:
 * overlay -> Amtel PIN -> Amtel SIM.
 */
enum class OnboardingSetupStep(val position: Int, val title: String) {
    OVERLAY(1, "Overlay permission"),
    AMTEL_PIN(2, "Amtel PIN"),
    AMTEL_SIM(3, "Amtel SIM")
}

/**
 * Pure snapshot of the recharge setup used to decide step status and completion.
 *
 * Conservative defaults: an unchecked snapshot is never complete. The PIN step is only
 * satisfied after the user saves a valid PIN or explicitly chooses interactive USSD
 * (no PIN), because the current product supports recharging without a PIN.
 */
data class OnboardingSetupState(
    val overlayEnabled: Boolean = true,
    val overlayGranted: Boolean = false,
    val amtelSubscriptionId: Int = -1,
    val amtelSimNotOnDevice: Boolean = false,
    val pinConfigured: Boolean = false,
    val pinSkipped: Boolean = false
) {
    fun isSatisfied(step: OnboardingSetupStep): Boolean = when (step) {
        OnboardingSetupStep.OVERLAY -> !overlayEnabled || overlayGranted
        OnboardingSetupStep.AMTEL_SIM -> amtelSimNotOnDevice || amtelSubscriptionId >= 0
        OnboardingSetupStep.AMTEL_PIN -> pinConfigured || pinSkipped
    }

    /** First step the user still needs to decide, or null when the checklist is complete. */
    val firstIncompleteStep: OnboardingSetupStep?
        get() = OnboardingSetupStep.entries.firstOrNull { !isSatisfied(it) }

    val allStepsSatisfied: Boolean get() = firstIncompleteStep == null
}
