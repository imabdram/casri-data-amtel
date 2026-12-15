package com.amtel.autorecharge.data.local

object AmtelSimReadiness {
    fun isReady(subscriptionId: Int, notOnThisDevice: Boolean): Boolean =
        subscriptionId >= 0 && !notOnThisDevice

    fun status(subscriptionId: Int, notOnThisDevice: Boolean): String = when {
        notOnThisDevice -> "Amtel SIM is not on this device"
        subscriptionId < 0 -> "No Amtel SIM selected"
        else -> "Ready"
    }
}
