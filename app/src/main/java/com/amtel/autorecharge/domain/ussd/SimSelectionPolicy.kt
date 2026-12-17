package com.amtel.autorecharge.domain.ussd

/**
 * Sentinel values for the payment-SMS source setting.
 *
 * A specific SIM uses its real Android subscription ID. These negative values are not SIM
 * slots and must never be resolved through [android.telephony.SubscriptionManager].
 */
object PaymentSmsSource {
    const val NOT_ON_DEVICE = -1
    const val BOTH_SIMS = -2

    fun isSpecificSim(value: Int): Boolean = value >= 0
}

/**
 * A SIM currently reported by Android. [subscriptionId] is the stable value persisted in
 * settings; [slotIndex] is only used to build the human-readable "SIM 1"/"SIM 2" label.
 */
data class DetectedSim(
    val subscriptionId: Int,
    val slotIndex: Int,
    val displayName: String = "",
    val carrierName: String = ""
) {
    val simNumber: Int? get() = if (slotIndex >= 0) slotIndex + 1 else null

    val label: String
        get() {
            val name = displayName.trim().ifBlank { carrierName.trim() }
            return when {
                name.isBlank() && simNumber != null -> "SIM ${simNumber}"
                name.isBlank() -> "SIM"
                simNumber != null -> "$name — SIM $simNumber"
                else -> name
            }
        }
}

/**
 * Pure rules shared by the SMS receiver, Settings UI, and tests.
 *
 * Amtel sending is tied to a detected subscription ID. Payment-SMS monitoring is separate and
 * is never disabled by a source selection: "not on this phone" still lets the receiver process
 * any trusted payment SMS that actually arrives.
 */
object SimSelectionPolicy {

    fun isAmtelSendReady(
        selectedSubscriptionId: Int,
        notOnThisDevice: Boolean,
        detectedSims: List<DetectedSim>
    ): Boolean = selectedSubscriptionId >= 0 &&
        !notOnThisDevice &&
        detectedSims.any { it.subscriptionId == selectedSubscriptionId }

    fun amtelDetected(
        selectedAmtelSubscriptionId: Int,
        notOnThisDevice: Boolean,
        detectedSims: List<DetectedSim>
    ): Boolean = !notOnThisDevice &&
        detectedSims.any { it.subscriptionId == selectedAmtelSubscriptionId }

    /** "Both SIMs" is offered only when there is no usable Amtel SIM. */
    fun showBothSimsOption(amtelDetected: Boolean): Boolean = !amtelDetected

    /** Prefer the Amtel SIM for payment SMS when it is present; otherwise monitor both. */
    fun defaultPaymentSource(
        selectedAmtelSubscriptionId: Int,
        amtelDetected: Boolean
    ): Int = if (amtelDetected && selectedAmtelSubscriptionId >= 0) {
        selectedAmtelSubscriptionId
    } else {
        PaymentSmsSource.BOTH_SIMS
    }

    /**
     * Decides whether the receiver should process a trusted payment SMS received on
     * [receivedOnSubscriptionId]. A value below zero means the platform did not report the
     * receiving subscription; an explicit SIM selection then keeps the previous conservative
     * behavior and does not accept the message.
     */
    fun acceptsPaymentSms(paymentSourceId: Int, receivedOnSubscriptionId: Int): Boolean =
        when (paymentSourceId) {
            PaymentSmsSource.BOTH_SIMS, PaymentSmsSource.NOT_ON_DEVICE -> true
            else -> receivedOnSubscriptionId == paymentSourceId
        }
}
