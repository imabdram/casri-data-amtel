package com.amtel.autorecharge.domain.usecase

import com.amtel.autorecharge.data.local.entity.PaymentFingerprintClaimEntity
import com.amtel.autorecharge.data.local.entity.TransactionEntity
import com.amtel.autorecharge.data.local.entity.UnknownPaymentEntity
import com.amtel.autorecharge.domain.model.RechargeRequest
import kotlinx.coroutines.flow.Flow

/** Small internal seams that let JVM tests drive the real PIN-privacy paths. */
interface RechargeQueue {
    fun enqueue(request: RechargeRequest)
}

interface RechargeSettings {
    val masterSwitch: Flow<Boolean>
    val amtelPin: Flow<String>
    val amtelSubscriptionId: Flow<Int>
    val amtelSimNotOnDevice: Flow<Boolean>
    val ussdDelayMs: Flow<Int>
    val overlayEnabled: Flow<Boolean>
    val overlayCountdownSeconds: Flow<Int>
    val autoRetryAfterCallInterrupt: Flow<Boolean>
    val externalReviewWindowMs: Flow<Int>
    suspend fun setLatestEvcBalance(balance: Double)
}

interface IncomingSmsDatabaseOps {
    suspend fun <T> runInTransaction(block: suspend () -> T): T
    suspend fun findTransactionByUniqueKey(key: String): TransactionEntity?
    suspend fun findTransactionByFingerprint(fingerprint: String): TransactionEntity?
    suspend fun findUnknownByUniqueKey(key: String): UnknownPaymentEntity?
    suspend fun findUnknownByFingerprint(fingerprint: String): UnknownPaymentEntity?
    suspend fun findIgnoredNumber(number: String): Boolean
    suspend fun insertTransaction(transaction: TransactionEntity): Long
    suspend fun insertUnknownPayment(payment: UnknownPaymentEntity): Long
    suspend fun insertFingerprintClaim(claim: PaymentFingerprintClaimEntity): Long
    suspend fun deleteFingerprintClaim(fingerprint: String)
}

interface SmsNotifier {
    fun showPaymentNotification(title: String, message: String, action: String? = null)
    fun showAlert(title: String, message: String)

    /** One fixed notification that updates in place with today's completed and failed counts. */
    fun showDailySummary(completed: Int, failed: Int)
}

interface UssdDispatcher {
    suspend fun dispatch(
        ussdCode: String,
        subscriptionId: Int,
        silent: Boolean
    ): Result<Unit>
}

/** Tells whether a phone call may interrupt (or already blocks) a USSD session. */
interface CallStateMonitor {
    fun isCallActive(): Boolean

    /** Waits until no call is active. Returns false when [timeoutMs] passes first. */
    suspend fun awaitIdle(timeoutMs: Long): Boolean
}

interface RechargeOverlayController {
    suspend fun awaitCancel(
        request: RechargeRequest,
        displayUssdCode: String,
        durationMs: Long
    ): Boolean
}
