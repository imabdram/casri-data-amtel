package com.amtel.autorecharge.data.local

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.telephony.SubscriptionManager
import androidx.core.content.ContextCompat
import com.amtel.autorecharge.domain.ussd.DetectedSim

/** Reads the active SIM subscriptions in one place for onboarding and Settings. */
object SimSubscriptionReader {
    fun read(context: Context): List<DetectedSim> {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_PHONE_STATE) !=
            PackageManager.PERMISSION_GRANTED
        ) return emptyList()

        return runCatching {
            context.getSystemService(SubscriptionManager::class.java)
                ?.activeSubscriptionInfoList
                .orEmpty()
                .map {
                    DetectedSim(
                        subscriptionId = it.subscriptionId,
                        slotIndex = it.simSlotIndex,
                        displayName = it.displayName?.toString().orEmpty(),
                        carrierName = it.carrierName?.toString().orEmpty()
                    )
                }
                .distinctBy { it.subscriptionId }
                .sortedWith(compareBy<DetectedSim> { it.slotIndex < 0 }.thenBy { it.slotIndex })
        }.getOrDefault(emptyList())
    }
}
