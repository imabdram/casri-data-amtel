package com.amtel.autorecharge.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.provider.Settings
import androidx.core.content.ContextCompat
import com.amtel.autorecharge.domain.model.RechargeRequest
import com.amtel.autorecharge.domain.usecase.RechargeOverlayController
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
@OptIn(ExperimentalCoroutinesApi::class)
class AndroidRechargeOverlayController @Inject constructor(
    @ApplicationContext private val context: Context
) : RechargeOverlayController {

    override suspend fun awaitCancel(
        request: RechargeRequest,
        displayUssdCode: String,
        durationMs: Long
    ): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !Settings.canDrawOverlays(context)) {
            throw IllegalStateException(
                "Overlay permission is required. Enable Display over other apps in Settings."
            )
        }

        var receiver: BroadcastReceiver? = null
        var receiverRegistered = false
        try {
            return withTimeoutOrNull(durationMs) {
                suspendCancellableCoroutine<Boolean> { continuation ->
                    val cancelReceiver = object : BroadcastReceiver() {
                        override fun onReceive(c: Context, i: Intent) {
                            if (continuation.isActive) continuation.resume(true, onCancellation = null)
                        }
                    }
                    receiver = cancelReceiver
                    ContextCompat.registerReceiver(
                        context,
                        cancelReceiver,
                        IntentFilter(RechargeOverlayService.ACTION_CANCEL_RECHARGE),
                        ContextCompat.RECEIVER_NOT_EXPORTED
                    )
                    receiverRegistered = true
                    RechargeOverlayService.start(
                        context = context,
                        customerName = request.customerName,
                        rechargeNumber = request.rechargeNumber,
                        amount = request.amount,
                        ussdCode = displayUssdCode,
                        durationMs = durationMs.toInt()
                    )
                }
            } ?: false
        } finally {
            try {
                if (receiverRegistered) {
                    try {
                        context.unregisterReceiver(checkNotNull(receiver))
                    } catch (_: IllegalArgumentException) {
                        // Receiver may already have been removed by the system.
                    }
                }
            } finally {
                RechargeOverlayService.stop(context)
            }
        }
    }
}
