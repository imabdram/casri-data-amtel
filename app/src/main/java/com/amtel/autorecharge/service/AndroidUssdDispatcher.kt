package com.amtel.autorecharge.service

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.telephony.SubscriptionManager
import android.telephony.TelephonyManager
import androidx.core.content.ContextCompat
import com.amtel.autorecharge.data.online.OnlineSessionStore
import com.amtel.autorecharge.domain.usecase.UssdDispatcher
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.Dispatchers
import java.util.concurrent.TimeoutException
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume

@Singleton
@OptIn(ExperimentalCoroutinesApi::class)
class AndroidUssdDispatcher @Inject constructor(
    @ApplicationContext private val context: Context,
    private val sessionStore: OnlineSessionStore
) : UssdDispatcher {

    override suspend fun dispatch(
        ussdCode: String,
        subscriptionId: Int,
        silent: Boolean
    ): Result<Unit> {
        // Last line before USSD: never send for a signed-out or erased account.
        if (sessionStore.get() == null) {
            return Result.failure(IllegalStateException("Sign in to send a recharge."))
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
                IllegalStateException(
                    "The selected Amtel SIM is no longer available. Select it again in Settings."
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
                            if (continuation.isActive) {
                                continuation.resume(Result.success(Unit), onCancellation = null)
                            }
                        }

                        override fun onReceiveUssdResponseFailed(
                            telephony: TelephonyManager,
                            request: String,
                            failureCode: Int
                        ) {
                            if (continuation.isActive) {
                                continuation.resume(
                                    Result.failure(Exception("USSD failed with code $failureCode")),
                                    onCancellation = null
                                )
                            }
                        }
                    },
                    android.os.Handler(android.os.Looper.getMainLooper())
                )
            }
        } ?: Result.failure(
            TimeoutException("USSD request timed out. Check the Amtel account before retrying.")
        )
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
        } catch (e: android.content.ActivityNotFoundException) {
            Result.failure(e)
        } catch (e: IllegalArgumentException) {
            Result.failure(e)
        }
    }

    private companion object {
        const val USSD_CALLBACK_TIMEOUT_MS = 30_000L
    }
}
