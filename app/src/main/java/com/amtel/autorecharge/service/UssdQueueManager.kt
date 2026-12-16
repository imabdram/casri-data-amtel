package com.amtel.autorecharge.service

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.telephony.TelephonyManager
import android.content.ActivityNotFoundException
import androidx.core.content.ContextCompat
import com.amtel.autorecharge.data.local.SettingsDataStore
import com.amtel.autorecharge.data.local.AmtelSimReadiness
import com.amtel.autorecharge.domain.model.RechargeRequest
import com.amtel.autorecharge.domain.model.TransactionStatus
import com.amtel.autorecharge.domain.repository.TransactionRepository
import com.amtel.autorecharge.domain.ussd.UssdFormatter
import com.amtel.autorecharge.notification.NotificationHelper
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.suspendCancellableCoroutine
import android.util.Log
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume
import java.util.concurrent.TimeoutException

@Singleton
class UssdQueueManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val transactionRepository: TransactionRepository,
    private val settings: SettingsDataStore,
    private val notificationHelper: NotificationHelper
) {

    private val queue = Channel<RechargeRequest>(Channel.UNLIMITED)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    init {
        scope.launch {
            try {
                recoverQueue()
            } catch (error: CancellationException) {
                throw error
            } catch (error: Throwable) {
                Log.e("UssdQueueManager", "Queue recovery failed; continuing with consumer loop", error)
            }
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

    /** Recover safe queued work and fail requests whose dispatch outcome is uncertain. */
    private suspend fun recoverQueue() {
        transactionRepository.getSending().forEach { tx ->
            markFailed(
                RechargeRequest(
                    transactionId = tx.id,
                    customerName = tx.customerName,
                    payingNumber = tx.payingNumber,
                    rechargeNumber = tx.rechargeNumber,
                    amount = tx.amount,
                    plan = tx.plan,
                    ussdCode = tx.ussdCode
                ),
                "The app stopped while this recharge was being sent. Check the Amtel account before retrying."
            )
        }
        transactionRepository.getSent().forEach { tx ->
            val sentAt = tx.sentAt ?: System.currentTimeMillis()
            transactionRepository.setSentAtIfMissing(tx.id, sentAt)
            scheduleConfirmationTimeout(tx.id, sentAt)
        }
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
        if (!settings.masterSwitch.first()) {
            markFailed(request, "Automatic recharge is off. Review this payment before retrying.")
            return
        }
        val subscriptionId = settings.amtelSubscriptionId.first()
        val simNotOnDevice = settings.amtelSimNotOnDevice.first()
        if (!AmtelSimReadiness.isReady(subscriptionId, simNotOnDevice)) {
            val reason = AmtelSimReadiness.status(subscriptionId, simNotOnDevice)
            markFailed(request, "$reason. Select the correct Amtel SIM in Settings before recharging.")
            return
        }
        transactionRepository.updateStatus(request.transactionId, TransactionStatus.SENDING)

        val pin = settings.amtelPin.first()
        val delayMs = settings.ussdDelayMs.first().toLong()
        val overlayEnabled = settings.overlayEnabled.first()
        val ussdCode = UssdFormatter.buildUssd(
            request.plan,
            request.rechargeNumber,
            request.amount,
            pin
        )
        val displayUssdCode = UssdFormatter.maskForDisplay(
            request.plan,
            request.rechargeNumber,
            request.amount,
            ussdCode
        )
        transactionRepository.updateUssdCode(request.transactionId, displayUssdCode)

        if (overlayEnabled && showOverlayAndAwaitCancel(request, displayUssdCode, OVERLAY_COUNTDOWN_MS)) {
            transactionRepository.updateStatus(
                request.transactionId,
                TransactionStatus.DISMISSED,
                "Cancelled via overlay"
            )
            delay(delayMs)
            return
        }

        if (!settings.masterSwitch.first()) {
            markFailed(request, "Automatic recharge was turned off before dispatch.")
            return
        }
        val currentSubscriptionId = settings.amtelSubscriptionId.first()
        val currentSimNotOnDevice = settings.amtelSimNotOnDevice.first()
        if (!AmtelSimReadiness.isReady(currentSubscriptionId, currentSimNotOnDevice)) {
            val reason = AmtelSimReadiness.status(currentSubscriptionId, currentSimNotOnDevice)
            markFailed(request, "$reason. Select the correct Amtel SIM in Settings before recharging.")
            return
        }

        val result = if (pin.isNotBlank()) {
            executeSilentUssd(ussdCode, currentSubscriptionId)
        } else {
            executeInteractiveUssd(ussdCode, currentSubscriptionId)
        }

        if (result.isSuccess) {
            val sentAt = System.currentTimeMillis()
            transactionRepository.markSent(request.transactionId, sentAt)
            scheduleConfirmationTimeout(request.transactionId, sentAt)
        } else {
            markFailed(request, result.exceptionOrNull()?.message ?: "Unknown error")
        }

        delay(delayMs)
    }

    private suspend fun executeSilentUssd(
        ussdCode: String,
        subId: Int
    ): Result<Unit> = withContext(Dispatchers.Main) {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.CALL_PHONE)
            != PackageManager.PERMISSION_GRANTED
        ) {
            return@withContext Result.failure(SecurityException("CALL_PHONE permission missing"))
        }

        val telephony = context.getSystemService(TelephonyManager::class.java)
            .createForSubscriptionId(subId)

        withTimeoutOrNull(USSD_CALLBACK_TIMEOUT_MS) {
            suspendCancellableCoroutine<Result<Unit>> { continuation ->
                telephony.sendUssdRequest(
                    ussdCode,
                    object : TelephonyManager.UssdResponseCallback() {
                        override fun onReceiveUssdResponse(
                            telephony: TelephonyManager,
                            request: String,
                            response: CharSequence
                        ) {
                            if (continuation.isActive) continuation.resume(Result.success(Unit))
                        }

                        override fun onReceiveUssdResponseFailed(
                            telephony: TelephonyManager,
                            request: String,
                            failureCode: Int
                        ) {
                            if (continuation.isActive) {
                                continuation.resume(
                                    Result.failure(Exception("USSD failed with code $failureCode"))
                                )
                            }
                        }
                    },
                    android.os.Handler(android.os.Looper.getMainLooper())
                )
            }
        } ?: Result.failure(TimeoutException("USSD request timed out. Check the Amtel account before retrying."))
    }

    private fun executeInteractiveUssd(ussdCode: String, subId: Int): Result<Unit> {
        return try {
            val intent = Intent(Intent.ACTION_CALL, Uri.parse("tel:${Uri.encode(ussdCode)}"))
            intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK
            val telecomManager = context.getSystemService(android.telecom.TelecomManager::class.java)
            val handle = telecomManager.callCapablePhoneAccounts.firstOrNull { account ->
                account.id == subId.toString() || account.id.substringAfterLast(':') == subId.toString()
            } ?: return Result.failure(
                IllegalStateException("The selected Amtel SIM is unavailable for USSD. Select it again in Settings.")
            )
            intent.putExtra(android.telecom.TelecomManager.EXTRA_PHONE_ACCOUNT_HANDLE, handle)
            context.startActivity(intent)
            Result.success(Unit)
        } catch (e: SecurityException) {
            Result.failure(e)
        } catch (e: ActivityNotFoundException) {
            Result.failure(e)
        } catch (e: IllegalArgumentException) {
            Result.failure(e)
        }
    }

    private suspend fun showOverlayAndAwaitCancel(
        request: RechargeRequest,
        displayUssdCode: String,
        durationMs: Long
    ): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !Settings.canDrawOverlays(context)) {
            throw IllegalStateException(
                "Overlay permission is required. Enable Display over other apps in Settings."
            )
        }

        var receiver: android.content.BroadcastReceiver? = null
        var receiverRegistered = false
        try {
            return withTimeoutOrNull(durationMs) {
                suspendCancellableCoroutine { continuation ->
                    val cancelReceiver = object : android.content.BroadcastReceiver() {
                        override fun onReceive(c: Context, i: Intent) {
                            if (continuation.isActive) continuation.resume(true)
                        }
                    }
                    receiver = cancelReceiver
                    ContextCompat.registerReceiver(
                        context,
                        cancelReceiver,
                        android.content.IntentFilter(RechargeOverlayService.ACTION_CANCEL_RECHARGE),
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

    private suspend fun markFailed(request: RechargeRequest, message: String) {
        transactionRepository.updateStatus(request.transactionId, TransactionStatus.FAILED, message)
        notificationHelper.showAlert(
            "Recharge failed",
            "${request.customerName}: $message"
        )
    }

    private fun scheduleConfirmationTimeout(transactionId: Long, sentAt: Long) {
        scope.launch {
            val remainingMs = (sentAt + CONFIRMATION_TIMEOUT_MS - System.currentTimeMillis())
                .coerceAtLeast(0)
            delay(remainingMs)
            transactionRepository.failIfAwaitingConfirmationTimedOut(transactionId, sentAt)
        }
    }

    companion object {
        private const val CONFIRMATION_TIMEOUT_MS = 60_000L
        private const val USSD_CALLBACK_TIMEOUT_MS = 30_000L
        private const val OVERLAY_COUNTDOWN_MS = 5_000L
    }
}
