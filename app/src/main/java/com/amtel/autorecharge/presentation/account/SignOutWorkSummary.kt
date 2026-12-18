package com.amtel.autorecharge.presentation.account

/** Recharge work that exists when the operator asks to sign out. */
data class SignOutWorkSummary(
    val queued: Int = 0,
    val sending: Int = 0,
    val awaitingConfirmation: Int = 0
) {
    val total: Int get() = queued + sending + awaitingConfirmation
    val hasWork: Boolean get() = total > 0

    /** Work already on its way that sign-out must not pretend to cancel. */
    val hasUnstoppableWork: Boolean get() = sending > 0 || awaitingConfirmation > 0
}

object SignOutPromptPolicy {
    /**
     * A confirmation is required whenever sign-out would change something the
     * operator should know about: automatic recharge being on, recharge work in
     * flight, or customer changes still waiting to upload.
     */
    fun shouldConfirm(
        masterSwitchOn: Boolean,
        work: SignOutWorkSummary,
        pendingUploads: Int
    ): Boolean = masterSwitchOn || work.hasWork || pendingUploads > 0
}
