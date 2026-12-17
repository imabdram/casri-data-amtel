package com.amtel.autorecharge.service

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import android.telephony.SubscriptionManager
import androidx.core.content.ContextCompat
import com.amtel.autorecharge.data.local.AmtelSimReadiness
import com.amtel.autorecharge.domain.automation.AutomationReadiness
import com.amtel.autorecharge.domain.automation.AutomationReadinessEvaluator
import com.amtel.autorecharge.domain.automation.AutomationReadinessInputs
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Single Android-facing source of automation readiness. Reads the real runtime permission,
 * overlay, battery-optimization, and SIM state and feeds it into the shared pure evaluator so
 * Dashboard, Settings, and Automation cannot disagree.
 */
@Singleton
class AndroidAutomationReadiness @Inject constructor(
    @ApplicationContext private val context: Context
) {

    fun evaluate(
        masterSwitchOn: Boolean,
        subscriptionId: Int,
        amtelSimNotOnDevice: Boolean,
        overlayEnabled: Boolean
    ): AutomationReadiness {
        val powerManager = context.getSystemService(PowerManager::class.java)
        return AutomationReadinessEvaluator.evaluate(
            AutomationReadinessInputs(
                masterSwitchOn = masterSwitchOn,
                smsAccessGranted = isGranted(Manifest.permission.RECEIVE_SMS),
                amtelSimReady = AmtelSimReadiness.isReady(
                    subscriptionId,
                    amtelSimNotOnDevice,
                    detectedSubscriptionIds()
                ),
                callPhoneGranted = isGranted(Manifest.permission.CALL_PHONE),
                overlayEnabled = overlayEnabled,
                overlayGranted = Build.VERSION.SDK_INT < Build.VERSION_CODES.M ||
                    Settings.canDrawOverlays(context),
                notificationsRequired = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU,
                notificationsGranted = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                    isGranted(Manifest.permission.POST_NOTIFICATIONS),
                batteryOptimizationIgnored =
                    powerManager.isIgnoringBatteryOptimizations(context.packageName)
            )
        )
    }

    private fun isGranted(permission: String): Boolean =
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

    /** Null when phone-state access is unavailable; readiness then keeps the stored-ID rule. */
    private fun detectedSubscriptionIds(): Set<Int>? {
        if (!isGranted(Manifest.permission.READ_PHONE_STATE)) return null
        return runCatching {
            context.getSystemService(SubscriptionManager::class.java)
                ?.activeSubscriptionInfoList
                ?.map { it.subscriptionId }
                ?.toSet()
        }.getOrNull()
    }
}
