package com.amtel.autorecharge.service

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.telecom.TelecomManager
import android.telephony.TelephonyManager
import androidx.core.content.ContextCompat
import com.amtel.autorecharge.domain.usecase.CallStateMonitor
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.delay
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Reports whether a phone call is active so the recharge queue never sends USSD into an
 * ongoing call, where the session would be interrupted.
 */
@Singleton
class AndroidCallStateMonitor @Inject constructor(
    @ApplicationContext private val context: Context
) : CallStateMonitor {

    override fun isCallActive(): Boolean {
        val telephony = context.getSystemService(TelephonyManager::class.java)
        val canReadState = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_PHONE_STATE
        ) == PackageManager.PERMISSION_GRANTED
        if (canReadState && telephony != null) {
            val callState = runCatching { telephony.callState }.getOrNull()
            if (callState != null) return callState != TelephonyManager.CALL_STATE_IDLE
        }
        // Without phone-state access, Telecom still knows about an ongoing call on newer APIs.
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            runCatching {
                context.getSystemService(TelecomManager::class.java)?.isInCall == true
            }.getOrDefault(false)
        } else {
            false
        }
    }

    override suspend fun awaitIdle(timeoutMs: Long): Boolean {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (isCallActive()) {
            if (System.currentTimeMillis() >= deadline) return false
            delay(POLL_INTERVAL_MS)
        }
        return true
    }

    private companion object {
        const val POLL_INTERVAL_MS = 500L
    }
}
