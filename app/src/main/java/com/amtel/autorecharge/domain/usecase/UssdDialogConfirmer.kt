package com.amtel.autorecharge.domain.usecase

import com.amtel.autorecharge.domain.repository.TransactionRepository
import com.amtel.autorecharge.domain.ussd.UssdDialogClassifier
import com.amtel.autorecharge.domain.ussd.UssdDialogOutcome
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.withTimeoutOrNull
import javax.inject.Inject
import javax.inject.Singleton

/** Tells whether the user enabled the app's USSD dialog accessibility service. */
interface UssdDialogAccessibilityState {
    fun isServiceEnabled(): Boolean
}

/**
 * Reads the phone app's USSD result dialog to confirm a recharge before the 913 SMS
 * arrives, then lets the service click OK to close the dialog.
 */
interface UssdDialogConfirmer {
    fun isAvailable(): Boolean
    fun arm(transactionId: Long)
    fun disarm()
    fun isArmed(): Boolean

    /** Waits for the armed transaction's dialog to be classified, or null on timeout. */
    suspend fun awaitDecision(timeoutMs: Long): UssdDialogOutcome?

    /**
     * Reads one dialog text for the armed transaction, applies the result to the database,
     * and returns true when the listener may click OK to close the dialog.
     */
    suspend fun handleDialogText(text: String, packageName: String): Boolean
}

@Singleton
class DefaultUssdDialogConfirmer @Inject constructor(
    private val transactionRepository: TransactionRepository,
    private val callStateMonitor: CallStateMonitor,
    private val notificationHelper: SmsNotifier,
    private val accessibilityState: UssdDialogAccessibilityState
) : UssdDialogConfirmer {

    private val lock = Any()
    private var armedTransactionId: Long? = null
    private var armedAt: Long = 0L
    private var pendingDecision: CompletableDeferred<UssdDialogOutcome>? = null

    override fun isAvailable(): Boolean = accessibilityState.isServiceEnabled()

    override fun arm(transactionId: Long) {
        synchronized(lock) {
            armedTransactionId = transactionId
            armedAt = System.currentTimeMillis()
            pendingDecision = CompletableDeferred()
        }
    }

    override fun disarm() {
        synchronized(lock) {
            armedTransactionId = null
            armedAt = 0L
        }
    }

    override fun isArmed(): Boolean = synchronized(lock) {
        val id = armedTransactionId ?: return false
        if (System.currentTimeMillis() - armedAt > ARM_TTL_MS) {
            armedTransactionId = null
            false
        } else {
            id > 0
        }
    }

    override suspend fun awaitDecision(timeoutMs: Long): UssdDialogOutcome? {
        val decision = synchronized(lock) { pendingDecision } ?: return null
        return withTimeoutOrNull(timeoutMs) { decision.await() }
    }

    override suspend fun handleDialogText(text: String, packageName: String): Boolean {
        val (transactionId, decision) = synchronized(lock) {
            val id = armedTransactionId ?: return false
            val age = System.currentTimeMillis() - armedAt
            if (age > ARM_TTL_MS) {
                armedTransactionId = null
                return false
            }
            id to pendingDecision
        } ?: return false

        if (!looksLikeUssdDialog(text, packageName)) return false

        val outcome = UssdDialogClassifier.classify(text)
        if (outcome == UssdDialogOutcome.UNKNOWN) return false

        val transaction = transactionRepository.getById(transactionId) ?: return false
        val shortText = text.trim().replace(Regex("\\s+"), " ").take(MAX_MESSAGE_CHARS)
        when (outcome) {
            UssdDialogOutcome.SUCCESS -> {
                if (transactionRepository.confirmFromUssdDialog(transactionId)) {
                    transactionRepository.refreshDailySummary(notificationHelper)
                }
            }
            UssdDialogOutcome.FAILURE -> {
                if (callStateMonitor.isCallActive()) {
                    if (transactionRepository.markDialogUncertain(
                            transactionId,
                            "A call interrupted this USSD session. Check the Amtel balance before retrying."
                        )
                    ) {
                        notificationHelper.showAlert(
                            "Check the Amtel balance",
                            "${transaction.customerName}: A call interrupted the USSD session."
                        )
                        transactionRepository.refreshDailySummary(notificationHelper)
                    }
                } else if (transactionRepository.markDialogFailed(
                        transactionId,
                        "USSD reported a failure: $shortText"
                    )
                ) {
                    notificationHelper.showAlert(
                        "Recharge failed",
                        "${transaction.customerName}: USSD reported a failure."
                    )
                    transactionRepository.refreshDailySummary(notificationHelper)
                }
            }
            UssdDialogOutcome.PROMPT -> {
                if (transactionRepository.markDialogUncertain(
                        transactionId,
                        "USSD asked for another step. Check the Amtel balance before retrying."
                    )
                ) {
                    notificationHelper.showAlert(
                        "Check the Amtel balance",
                        "${transaction.customerName}: USSD asked for another step."
                    )
                    transactionRepository.refreshDailySummary(notificationHelper)
                }
            }
            UssdDialogOutcome.UNKNOWN -> return false
        }

        synchronized(lock) {
            decision?.complete(outcome)
            pendingDecision = null
            armedTransactionId = null
            armedAt = 0L
        }
        return true
    }

    private fun looksLikeUssdDialog(text: String, packageName: String): Boolean {
        val phoneUi = packageName.contains("dial", ignoreCase = true) ||
            packageName.contains("phone", ignoreCase = true) ||
            packageName.contains("contacts", ignoreCase = true)
        val ussdText = text.contains("USSD", ignoreCase = true) ||
            text.contains("recharge", ignoreCase = true) ||
            text.contains("balance", ignoreCase = true) ||
            text.contains("airtime", ignoreCase = true) ||
            text.contains("$") ||
            UssdDialogClassifier.classify(text) != UssdDialogOutcome.UNKNOWN
        return phoneUi || ussdText
    }

    private companion object {
        const val ARM_TTL_MS = 90_000L
        const val MAX_MESSAGE_CHARS = 120
    }
}
