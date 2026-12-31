package com.amtel.autorecharge.service

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.telephony.SubscriptionManager
import android.telephony.TelephonyManager
import androidx.core.content.ContextCompat
import com.amtel.autorecharge.data.online.OnlineSessionStore
import com.amtel.autorecharge.domain.model.UssdDispatchException
import com.amtel.autorecharge.domain.usecase.CallStateMonitor
import com.amtel.autorecharge.domain.usecase.UssdDialogConfirmer
import com.amtel.autorecharge.domain.usecase.UssdDispatcher
import com.amtel.autorecharge.domain.ussd.UssdDialogOutcome
import com.amtel.autorecharge.domain.ussd.UssdResponseClassifier
import com.amtel.autorecharge.domain.ussd.UssdResponseKind
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
@OptIn(ExperimentalCoroutinesApi::class)
class AndroidUssdDispatcher @Inject constructor(
    @ApplicationContext private val context: Context,
    private val sessionStore: OnlineSessionStore,
    private val callStateMonitor: CallStateMonitor,
    private val dialogConfirmer: UssdDialogConfirmer
) : UssdDispatcher {

    override suspend fun dispatch(
        ussdCode: String,
        subscriptionId: Int,
        silent: Boolean
    ): Result<Unit> {
        // Last line before USSD: never send for a signed-out or erased account.
        if (sessionStore.get() == null) {
            return Result.failure(
                UssdDispatchException.NotSent("Sign in to send a recharge.")
            )
        }
        // Never dial through a stale stored ID after a SIM is removed or moved. If phone-state
        // access is unavailable, keep the existing dispatcher behavior and let telephony fail.
        val activeSubscriptionIds = runCatching {
            context.getSystemService(SubscriptionManager::class.java)
                ?.activeSubscriptionInfoList
                ?.map { it.subscriptionId }
                ?.toSet()
                ?: emptySet()
        }.getOrNull()
        if (activeSubscriptionIds != null && subscriptionId !in activeSubscriptionIds) {
            return Result.failure(
                UssdDispatchException.NotSent(
                    "The selected Amtel SIM is no longer available. Select it again in Settings."
                )
            )
        }
        if (callStateMonitor.isCallActive()) {
            return Result.failure(
                UssdDispatchException.CallInterrupted(
                    "A call is in progress. Waiting for the call to end before recharging.",
                    maybeSent = false
                )
            )
        }
        return if (silent) {
            executeSilentUssd(ussdCode, subscriptionId)
        } else {
            executeInteractiveUssd(ussdCode, subscriptionId)
        }
    }

    private suspend fun executeSilentUssd(
        ussdCode: String,
        subId: Int
    ): Result<Unit> = withContext(Dispatchers.Main) {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.CALL_PHONE)
            != PackageManager.PERMISSION_GRANTED
        ) {
            return@withContext Result.failure(
                UssdDispatchException.NotSent("CALL_PHONE permission missing")
            )
        }

        val telephony = context.getSystemService(TelephonyManager::class.java)
            ?.createForSubscriptionId(subId)
            ?: return@withContext Result.failure(
                UssdDispatchException.NotSent(
                    "The selected Amtel SIM is unavailable for USSD. Select it again in Settings."
                )
            )

        val response = CompletableDeferred<Result<Unit>>()
        try {
            telephony.sendUssdRequest(
                ussdCode,
                object : TelephonyManager.UssdResponseCallback() {
                    override fun onReceiveUssdResponse(
                        telephony: TelephonyManager,
                        request: String,
                        responseText: CharSequence
                    ) {
                        val text = responseText.toString()
                        response.complete(
                            when (UssdResponseClassifier.classify(text)) {
                                UssdResponseKind.COMPLETED -> Result.success(Unit)
                                UssdResponseKind.INTERACTIVE_PROMPT -> Result.failure(
                                    UssdDispatchException.Uncertain(
                                        "USSD asked for another step. Check the Amtel balance before retrying."
                                    )
                                )
                                UssdResponseKind.ERROR -> Result.failure(
                                    // If a call arrived before the watcher polled, the error text
                                    // may come from the interrupted session rather than a rejection.
                                    if (callStateMonitor.isCallActive()) {
                                        UssdDispatchException.CallInterrupted(
                                            "A call interrupted this USSD session. Check the Amtel balance before retrying.",
                                            maybeSent = true
                                        )
                                    } else {
                                        UssdDispatchException.NotSent(
                                            "USSD was rejected: ${text.take(MAX_RESPONSE_CHARS)}"
                                        )
                                    }
                                )
                            }
                        )
                    }

                    override fun onReceiveUssdResponseFailed(
                        telephony: TelephonyManager,
                        request: String,
                        failureCode: Int
                    ) {
                        // The request reached the network but failed; money may still have moved.
                        response.complete(
                            Result.failure(
                                if (callStateMonitor.isCallActive()) {
                                    UssdDispatchException.CallInterrupted(
                                        "A call interrupted this USSD session. Check the Amtel balance before retrying.",
                                        maybeSent = true
                                    )
                                } else {
                                    UssdDispatchException.Uncertain(
                                        "USSD failed with code $failureCode. Check the Amtel balance before retrying."
                                    )
                                }
                            )
                        )
                    }
                },
                Handler(Looper.getMainLooper())
            )
        } catch (error: Exception) {
            return@withContext Result.failure(
                UssdDispatchException.NotSent(
                    error.message ?: "USSD could not be started. Try again."
                )
            )
        }

        withTimeoutOrNull(USSD_CALLBACK_TIMEOUT_MS) {
            coroutineScope {
                // Keep listening briefly when a call starts: on many phones an already-sent silent
                // USSD still returns its real reply while ringing.
                val callWatcher = launch {
                    while (isActive) {
                        if (callStateMonitor.isCallActive()) {
                            delay(CALL_INTERRUPT_CALLBACK_GRACE_MS)
                            response.complete(
                                Result.failure(
                                    UssdDispatchException.CallInterrupted(
                                        "A call interrupted this USSD session. Check the Amtel balance before retrying.",
                                        maybeSent = true
                                    )
                                )
                            )
                            return@launch
                        }
                        delay(CALL_POLL_INTERVAL_MS)
                    }
                }
                response.await().also { callWatcher.cancel() }
            }
        } ?: Result.failure(
            UssdDispatchException.Uncertain(
                "USSD request timed out. Check the Amtel account before retrying."
            )
        )
    }

    private suspend fun executeInteractiveUssd(ussdCode: String, subId: Int): Result<Unit> {
        return try {
            val intent = Intent(Intent.ACTION_CALL, Uri.parse("tel:${Uri.encode(ussdCode)}"))
            intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK
            val telecomManager = context.getSystemService(android.telecom.TelecomManager::class.java)
            val handle = telecomManager.callCapablePhoneAccounts.firstOrNull { account ->
                account.id == subId.toString() || account.id.substringAfterLast(':') == subId.toString()
            } ?: return Result.failure(
                UssdDispatchException.NotSent(
                    "The selected Amtel SIM is unavailable for USSD. Select it again in Settings."
                )
            )
            intent.putExtra(android.telecom.TelecomManager.EXTRA_PHONE_ACCOUNT_HANDLE, handle)
            context.startActivity(intent)
            awaitInteractiveDialogResult()
        } catch (e: SecurityException) {
            Result.failure(UssdDispatchException.NotSent(e.message ?: "Calling permission missing"))
        } catch (e: android.content.ActivityNotFoundException) {
            Result.failure(
                UssdDispatchException.NotSent("No phone app can open USSD. Try again.")
            )
        } catch (e: IllegalArgumentException) {
            Result.failure(UssdDispatchException.NotSent(e.message ?: "Invalid USSD code"))
        }
    }

    /**
     * When the USSD dialog reader is enabled, wait for the phone app's result dialog. A
     * success confirms the transaction through [UssdDialogConfirmer]; a failure or prompt
     * becomes an error instead of a silent success. Without the reader, use SMS confirmation.
     */
    private suspend fun awaitInteractiveDialogResult(): Result<Unit> {
        if (!dialogConfirmer.isAvailable() || !dialogConfirmer.isArmed()) {
            return Result.success(Unit)
        }
        val outcome = dialogConfirmer.awaitDecision(INTERACTIVE_DIALOG_TIMEOUT_MS)
        return when (outcome) {
            UssdDialogOutcome.SUCCESS -> Result.success(Unit)
            UssdDialogOutcome.FAILURE -> Result.failure(
                if (callStateMonitor.isCallActive()) {
                    UssdDispatchException.CallInterrupted(
                        "A call interrupted this USSD session. Check the Amtel balance before retrying.",
                        maybeSent = true
                    )
                } else {
                    UssdDispatchException.NotSent(
                        "USSD reported a failure. Check the Amtel balance before retrying."
                    )
                }
            )
            UssdDialogOutcome.PROMPT -> Result.failure(
                UssdDispatchException.Uncertain(
                    "USSD asked for another step. Check the Amtel balance before retrying."
                )
            )
            UssdDialogOutcome.UNKNOWN -> Result.success(Unit)
            null -> if (callStateMonitor.isCallActive()) {
                Result.failure(
                    UssdDispatchException.CallInterrupted(
                        "A call interrupted this USSD session. Check the Amtel balance before retrying.",
                        maybeSent = true
                    )
                )
            } else {
                // No dialog seen; keep the normal SENT + 913 SMS confirmation path.
                Result.success(Unit)
            }
        }
    }

    private companion object {
        const val USSD_CALLBACK_TIMEOUT_MS = 30_000L
        const val INTERACTIVE_DIALOG_TIMEOUT_MS = 20_000L
        const val CALL_INTERRUPT_CALLBACK_GRACE_MS = 10_000L
        const val CALL_POLL_INTERVAL_MS = 500L
        const val MAX_RESPONSE_CHARS = 120
    }
}
