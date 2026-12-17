package com.amtel.autorecharge.data.local

object AmtelSimReadiness {

    /**
     * [detectedSubscriptionIds] is optional so pure callers that have not queried Android
     * telephony keep the previous behavior. When supplied, a stored ID that is no longer
     * present is not ready, even though it is still non-negative.
     */
    fun isReady(
        subscriptionId: Int,
        notOnThisDevice: Boolean,
        detectedSubscriptionIds: Set<Int>? = null
    ): Boolean = subscriptionId >= 0 &&
        !notOnThisDevice &&
        (detectedSubscriptionIds == null || subscriptionId in detectedSubscriptionIds)

    fun status(
        subscriptionId: Int,
        notOnThisDevice: Boolean,
        detectedSubscriptionIds: Set<Int>? = null
    ): String = when {
        notOnThisDevice -> "Amtel SIM is not on this device"
        subscriptionId < 0 -> "No Amtel SIM selected"
        detectedSubscriptionIds != null && subscriptionId !in detectedSubscriptionIds ->
            "Selected Amtel SIM is no longer detected"
        else -> "Ready"
    }
}
