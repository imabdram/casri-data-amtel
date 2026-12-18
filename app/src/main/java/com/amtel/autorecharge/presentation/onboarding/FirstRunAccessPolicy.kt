package com.amtel.autorecharge.presentation.onboarding

/**
 * Decides whether first-run setup must be gated behind account sign-in.
 *
 * Only a fresh install (onboarding not completed) is gated. Once onboarding is done the app keeps
 * working offline, and an existing install that was onboarded before this rule is not retroactively
 * forced to sign in. A signed-in session that still requires a password change stays gated until the
 * initial password is replaced.
 */
object FirstRunAccessPolicy {
    fun requiresSignIn(
        onboardingCompleted: Boolean,
        signedIn: Boolean,
        passwordChangeRequired: Boolean
    ): Boolean = !onboardingCompleted && (!signedIn || passwordChangeRequired)
}
