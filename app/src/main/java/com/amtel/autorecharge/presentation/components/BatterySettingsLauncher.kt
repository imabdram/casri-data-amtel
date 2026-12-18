package com.amtel.autorecharge.presentation.components

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import com.amtel.autorecharge.domain.automation.BackgroundOperationPolicy
import com.amtel.autorecharge.domain.automation.BatterySettingsAction

/**
 * Opens this app's battery settings with a safe, user-visible fallback.
 *
 * It never changes the battery-optimization setting itself: the user decides in Android's
 * own screen. Returns false when no settings activity could be opened, so the caller can
 * show manual instructions instead of failing silently.
 */
object BatterySettingsLauncher {

    fun open(context: Context, apiLevel: Int = Build.VERSION.SDK_INT): Boolean {
        val packageUri = Uri.parse("package:${context.packageName}")
        val intents = BackgroundOperationPolicy.settingsActions(apiLevel).map { action ->
            when (action) {
                BatterySettingsAction.REQUEST_EXEMPTION ->
                    Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, packageUri)
                BatterySettingsAction.BATTERY_OPTIMIZATION_LIST ->
                    Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
                BatterySettingsAction.APP_DETAILS ->
                    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, packageUri)
            }.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        for (intent in intents) {
            val resolvable = runCatching {
                intent.resolveActivity(context.packageManager) != null
            }.getOrDefault(false)
            if (!resolvable) continue
            try {
                context.startActivity(intent)
                return true
            } catch (_: ActivityNotFoundException) {
                // Try the next, broader settings screen.
            } catch (_: SecurityException) {
                // Some manufacturers block specific settings intents; fall through.
            }
        }
        return false
    }
}
