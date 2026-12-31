package com.amtel.autorecharge.service

import android.content.ComponentName
import android.content.Context
import android.provider.Settings
import android.view.accessibility.AccessibilityManager

/** Reads whether the app's USSD dialog accessibility service is enabled in Android settings. */
object UssdDialogAccessibility {

    fun isEnabled(context: Context): Boolean {
        val manager = context.getSystemService(AccessibilityManager::class.java) ?: return false
        if (!manager.isEnabled) return false
        val enabled = Settings.Secure.getString(
            context.contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ) ?: return false
        val component = ComponentName(context, UssdDialogAccessibilityService::class.java)
        val candidates = setOf(
            component.flattenToString(),
            component.flattenToShortString()
        )
        return enabled.split(':', ';', ',')
            .map { it.trim() }
            .any { it in candidates }
    }
}
