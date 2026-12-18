package com.amtel.autorecharge.data.local

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.telephony.SubscriptionInfo
import android.telephony.SubscriptionManager
import androidx.core.content.ContextCompat
import com.amtel.autorecharge.domain.ussd.DetectedSim

/**
 * Reads the active SIM subscriptions in one place for onboarding and Settings.
 *
 * A missing permission or a platform failure returns an empty list; callers show the
 * permission state so an empty list is never mistaken for a silent error.
 */
object SimSubscriptionReader {

    fun hasReadPhoneState(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_PHONE_STATE) ==
            PackageManager.PERMISSION_GRANTED

    fun read(context: Context): List<DetectedSim> {
        if (!hasReadPhoneState(context)) return emptyList()

        return runCatching {
            context.getSystemService(SubscriptionManager::class.java)
                ?.activeSubscriptionInfoList
                .orEmpty()
                .map { it.toDetectedSim() }
                .distinctBy { it.subscriptionId }
                .sortedWith(compareBy<DetectedSim> { it.slotIndex < 0 }.thenBy { it.slotIndex })
        }.getOrDefault(emptyList())
    }

    private fun SubscriptionInfo.toDetectedSim(): DetectedSim = DetectedSim(
        subscriptionId = subscriptionId,
        slotIndex = simSlotIndex,
        displayName = displayName?.toString().orEmpty(),
        carrierName = carrierName?.toString().orEmpty()
    )
}
