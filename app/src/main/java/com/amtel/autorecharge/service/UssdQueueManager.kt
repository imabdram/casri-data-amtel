package com.amtel.autorecharge.service

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.telephony.TelephonyManager
import androidx.core.content.ContextCompat
import com.amtel.autorecharge.data.local.SettingsDataStore
import com.amtel.autorecharge.domain.model.RechargeRequest
import com.amtel.autorecharge.domain.model.PlanType
import com.amtel.autorecharge.domain.model.TransactionStatus
import com.amtel.autorecharge.domain.repository.TransactionRepository
import com.amtel.autorecharge.notification.NotificationHelper
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume

@Singleton
class UssdQueueManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val transactionRepository: TransactionRepository,
    private val settings: SettingsDataStore,
    private val notificationHelper: NotificationHelper
) {

    private val queue = Channel<RechargeRequest>(Channel.UNLIMITED)
    private val scope = CoroutineScope(Dispatchers.IO)

    init {
        scope.launch {
            recoverQueue()
            for (request in queue) {
                try {
                    process(request)
                } catch (error: CancellationException) {
                    throw error
                } catch (error: Throwable) {
                    // A failed overlay or telephony call must not kill the FIFO consumer.
                    markFailed(request, error.message ?: "Recharge processing failed")
                }
            }
        }
    }

    /** Re-enqueue transactions left QUEUED by a previous process death. */
    private suspend fun recoverQueue() {
        val queued = transactionRepository.getQueued()
        queued.forEach { tx ->
            queue.send(
                RechargeRequest(
                    transactionId = tx.id,
                    customerName = tx.customerName,
                    payingNumber = tx.payingNumber,
                    rechargeNumber = tx.rechargeNumber,
                    amount = tx.amount,
                    plan = tx.plan,
                    ussdCode = tx.ussdCode
                )
            )
        }
    }

    fun enqueue(request: RechargeRequest) {
        scope.launch {
            queue.send(request)
        }
    }

    private suspend fun process(request: RechargeRequest) {
        transactionRepository.updateStatus(request.transactionId, TransactionStatus.SENDING)

        val pin = settings.amtelPin.first()
        val delayMs = settings.ussdDelayMs.first().toLong()
        val overlayEnabled = settings.overlayEnabled.first()

        if (overlayEnabled && showOverlayAndAwaitCancel(request, OVERLAY_COUNTDOWN_MS)) {
            transactionRepository.updateStatus(
                request.transactionId,
                TransactionStatus.DISMISSED,
                "Cancelled via overlay"
            )
            delay(delayMs)
            return
        }

        val subId = settings.amtelSubscriptionId.first().takeIf { it >= 0 }

        val result = if (pin.isNotBlank()) {
            executeSilentUssd(request.ussdCode, subId)
        } else {
            executeInteractiveUssd(request.ussdCode, subId)
        }

        if (result.isSuccess) {
            transactionRepository.updateStatus(request.transactionId, TransactionStatus.SENT)
            scheduleConfirmationTimeout(request.transactionId)
        } else {
            markFailed(request, result.exceptionOrNull()?.message ?: "Unknown error")
        }

        delay(delayMs)
    }

    private suspend fun executeSilentUssd(
        ussdCode: String,
        subId: Int?
    ): Result<Unit> = withContext(Dispatchers.Main) {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.CALL_PHONE)
            != PackageManager.PERMISSION_GRANTED
        ) {
            return@withContext Result.failure(SecurityException("CALL_PHONE permission missing"))
        }

        val telephony = if (subId != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.getSystemService(TelephonyManager::class.java).createForSubscriptionId(subId)
        } else {
            context.getSystemService(TelephonyManager::class.java)
        }

        val result = kotlinx.coroutines.suspendCancellableCoroutine<Result<Unit>> { continuation ->
            telephony.sendUssdRequest(
                ussdCode,
                object : TelephonyManager.UssdResponseCallback() {
                    override fun onReceiveUssdResponse(
                        telephony: TelephonyManager,
                        request: String,
                        response: CharSequence
                    ) {
                        continuation.resumeWith(kotlin.Result.success(Result.success(Unit)))
                    }

                    override fun onReceiveUssdResponseFailed(
                        telephony: TelephonyManager,
                        request: String,
                        failureCode: Int
                    ) {
                        continuation.resumeWith(
                            kotlin.Result.success(
                                Result.failure(Exception("USSD failed with code $failureCode"))
                            )
                        )
                    }
                },
                Handler(Looper.getMainLooper())
            )
        }
        result
    }

    private fun executeInteractiveUssd(ussdCode: String, subId: Int?): Result<Unit> {
        return try {
            val intent = Intent(Intent.ACTION_CALL, Uri.parse("tel:${Uri.encode(ussdCode)}"))
            intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK
            if (subId != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val telecomManager = context.getSystemService(android.telecom.TelecomManager::class.java)
                val handle = telecomManager.callCapablePhoneAccounts.find { account ->
                    account.id.contains("$subId")
                }
                if (handle != null) {
                    intent.putExtra(android.telecom.TelecomManager.EXTRA_PHONE_ACCOUNT_HANDLE, handle)
                }
            }
            context.startActivity(intent)
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private suspend fun showOverlayAndAwaitCancel(
        request: RechargeRequest,
        durationMs: Long
    ): Boolean = kotlinx.coroutines.suspendCancellableCoroutine { continuation ->
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !Settings.canDrawOverlays(context)) {
            continuation.resumeWith(
                kotlin.Result.failure(
                    IllegalStateException("Overlay permission is required. Enable Display over other apps in Settings.")
                )
            )
            return@suspendCancellableCoroutine
        }

        val receiver = object : android.content.BroadcastReceiver() {
            override fun onReceive(c: Context, i: Intent) {
                if (continuation.isActive) continuation.resume(true)
            }
        }
        val filter = android.content.IntentFilter(RechargeOverlayService.ACTION_CANCEL_RECHARGE)
        ContextCompat.registerReceiver(
            context,
            receiver,
            filter,
            ContextCompat.RECEIVER_NOT_EXPORTED
        )

        RechargeOverlayService.start(
            context = context,
            customerName = request.customerName,
            rechargeNumber = request.rechargeNumber,
            amount = request.amount,
            planLabel = request.plan.displayLabel(),
            ussdCode = request.ussdCode,
            durationMs = durationMs.toInt()
        )

        continuation.invokeOnCancellation {
            runCatching { context.unregisterReceiver(receiver) }
            RechargeOverlayService.stop(context)
        }

        CoroutineScope(Dispatchers.Default).launch {
            delay(durationMs)
            if (continuation.isActive) {
                continuation.resume(false)
                runCatching { context.unregisterReceiver(receiver) }
                RechargeOverlayService.stop(context)
            }
        }
    }

    private suspend fun markFailed(request: RechargeRequest, message: String) {
        transactionRepository.updateStatus(request.transactionId, TransactionStatus.FAILED, message)
        notificationHelper.showAlert(
            "Recharge failed",
            "${request.customerName}: $message"
        )
    }

    private fun scheduleConfirmationTimeout(transactionId: Long) {
        CoroutineScope(Dispatchers.IO).launch {
            delay(CONFIRMATION_TIMEOUT_MS)
            val transaction = transactionRepository.getById(transactionId)
            if (transaction?.status == TransactionStatus.SENT) {
                transactionRepository.updateStatus(
                    transactionId,
                    TransactionStatus.FAILED,
                    "Confirmation timeout"
                )
            }
        }
    }

    companion object {
        private const val CONFIRMATION_TIMEOUT_MS = 60_000L
        private const val OVERLAY_COUNTDOWN_MS = 5_000L
    }
}

private fun PlanType.displayLabel(): String = when (this) {
    PlanType.BULAAL -> "Bulaal"
    PlanType.BULAAL_LITE -> "Bulaal Lite"
    PlanType.TANAAD_ZONE_1 -> "Tanaad Zone 1"
    PlanType.TANAAD_ZONE_2 -> "Tanaad Zone 2"
}
