package com.amtel.autorecharge.domain.automation

/** Small seams so the account-transition rules can be tested on the JVM. */
interface AutomaticRechargeSwitch {
    suspend fun setMasterSwitch(enabled: Boolean)
}

interface RechargeServiceControl {
    fun stop()
}

interface OnlineSessionClearer {
    fun clear()
}

/**
 * Automatic-recharge rules for account transitions.
 *
 * Signing out persists the master switch OFF first, then stops the automation
 * service, and only then clears the online session. If the process dies halfway,
 * the worst case is a stopped service with the switch already off; automation can
 * never keep running for a signed-out account.
 *
 * Signing in deliberately does nothing: the switch stays OFF until the operator
 * turns automatic recharge on again.
 */
class AccountAutomationCoordinator(
    private val masterSwitch: AutomaticRechargeSwitch,
    private val service: RechargeServiceControl,
    private val session: OnlineSessionClearer
) {

    suspend fun signOut(): Result<Unit> = runCatching {
        masterSwitch.setMasterSwitch(false)
        service.stop()
        session.clear()
    }

    /** No-op by design; keeps the "never re-enable on sign-in" rule explicit. */
    fun signIn() = Unit
}
