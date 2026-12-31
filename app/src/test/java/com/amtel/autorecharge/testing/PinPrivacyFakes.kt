package com.amtel.autorecharge.testing

import com.amtel.autorecharge.data.local.entity.PaymentFingerprintClaimEntity
import com.amtel.autorecharge.data.local.entity.TransactionEntity
import com.amtel.autorecharge.data.local.entity.UnknownPaymentEntity
import com.amtel.autorecharge.domain.model.RechargeRequest
import com.amtel.autorecharge.domain.usecase.CallStateMonitor
import com.amtel.autorecharge.domain.usecase.IncomingSmsDatabaseOps
import com.amtel.autorecharge.domain.usecase.RechargeQueue
import com.amtel.autorecharge.domain.usecase.RechargeSettings
import com.amtel.autorecharge.domain.usecase.SmsNotifier
import com.amtel.autorecharge.domain.usecase.UssdDialogConfirmer
import com.amtel.autorecharge.domain.usecase.UssdDispatcher
import com.amtel.autorecharge.domain.usecase.RechargeOverlayController
import com.amtel.autorecharge.domain.ussd.UssdDialogOutcome
import kotlinx.coroutines.flow.MutableStateFlow

const val SYNTHETIC_PIN = "2468"

open class FakeRechargeSettings(pin: String = SYNTHETIC_PIN) : RechargeSettings {
    override val masterSwitch = MutableStateFlow(true)
    override val amtelPin = MutableStateFlow(pin)
    override val amtelSubscriptionId = MutableStateFlow(1)
    override val amtelSimNotOnDevice = MutableStateFlow(false)
    override val ussdDelayMs = MutableStateFlow(0)
    override val overlayEnabled = MutableStateFlow(false)
    override val overlayCountdownSeconds = MutableStateFlow(10)
    override val autoRetryAfterCallInterrupt = MutableStateFlow(false)
    override val externalReviewWindowMs = MutableStateFlow(30 * 60 * 1000)

    var latestEvcBalance: Double? = null
        private set

    override suspend fun setLatestEvcBalance(balance: Double) {
        latestEvcBalance = balance
    }

    fun setPin(value: String) {
        amtelPin.value = value
    }
}

class FakeRechargeQueue : RechargeQueue {
    val requests = mutableListOf<RechargeRequest>()

    override fun enqueue(request: RechargeRequest) {
        requests += request
    }
}

class FakeSmsNotifier : SmsNotifier {
    val payments = mutableListOf<Triple<String, String, String?>>()
    val alerts = mutableListOf<Pair<String, String>>()
    val dailySummaries = mutableListOf<Pair<Int, Int>>()

    override fun showPaymentNotification(title: String, message: String, action: String?) {
        payments += Triple(title, message, action)
    }

    override fun showAlert(title: String, message: String) {
        alerts += title to message
    }

    override fun showDailySummary(completed: Int, failed: Int) {
        dailySummaries += completed to failed
    }
}

data class FakeDispatch(
    val ussdCode: String,
    val subscriptionId: Int,
    val silent: Boolean
)

class FakeUssdDispatcher : UssdDispatcher {
    val calls = mutableListOf<FakeDispatch>()

    override suspend fun dispatch(
        ussdCode: String,
        subscriptionId: Int,
        silent: Boolean
    ): Result<Unit> {
        calls += FakeDispatch(ussdCode, subscriptionId, silent)
        return Result.success(Unit)
    }
}

class FakeCallStateMonitor(
    var callActive: Boolean = false,
    private val onAwaitIdle: (suspend () -> Unit)? = null
) : CallStateMonitor {
    var idleChecks = 0

    override fun isCallActive(): Boolean = callActive

    override suspend fun awaitIdle(timeoutMs: Long): Boolean {
        idleChecks++
        val wasActive = callActive
        onAwaitIdle?.invoke()
        return !wasActive
    }
}

class FakeUssdDialogConfirmer : UssdDialogConfirmer {
    var available = false
    var armedId: Long? = null
    var decision: UssdDialogOutcome? = null

    override fun isAvailable(): Boolean = available
    override fun arm(transactionId: Long) {
        armedId = transactionId
    }
    override fun disarm() {
        armedId = null
    }
    override fun isArmed(): Boolean = armedId != null
    override suspend fun awaitDecision(timeoutMs: Long): UssdDialogOutcome? = decision
    override suspend fun handleDialogText(text: String, packageName: String): Boolean = false
}

class FakeRechargeOverlayController : RechargeOverlayController {
    var cancelled: Boolean = false

    override suspend fun awaitCancel(
        request: RechargeRequest,
        displayUssdCode: String,
        durationMs: Long
    ): Boolean = cancelled
}

class FakeIncomingSmsDatabaseOps : IncomingSmsDatabaseOps {
    val transactions = mutableListOf<TransactionEntity>()
    val unknownPayments = mutableListOf<UnknownPaymentEntity>()
    val fingerprintClaims = mutableListOf<PaymentFingerprintClaimEntity>()

    override suspend fun <T> runInTransaction(block: suspend () -> T): T = block()

    override suspend fun findTransactionByUniqueKey(key: String): TransactionEntity? =
        transactions.firstOrNull { it.uniqueKey == key }

    override suspend fun findTransactionByFingerprint(fingerprint: String): TransactionEntity? =
        transactions.firstOrNull { fingerprint.isNotBlank() && it.fingerprint == fingerprint }

    override suspend fun findUnknownByUniqueKey(key: String): UnknownPaymentEntity? =
        unknownPayments.firstOrNull { it.uniqueKey == key }

    override suspend fun findUnknownByFingerprint(fingerprint: String): UnknownPaymentEntity? =
        unknownPayments.firstOrNull { fingerprint.isNotBlank() && it.fingerprint == fingerprint }

    override suspend fun findIgnoredNumber(number: String): Boolean = false

    override suspend fun insertTransaction(transaction: TransactionEntity): Long {
        val id = (transactions.maxOfOrNull { it.id } ?: 0) + 1
        transactions += transaction.copy(id = id)
        return id
    }

    override suspend fun insertUnknownPayment(payment: UnknownPaymentEntity): Long {
        val id = (unknownPayments.maxOfOrNull { it.id } ?: 0) + 1
        unknownPayments += payment.copy(id = id)
        return id
    }

    override suspend fun insertFingerprintClaim(claim: PaymentFingerprintClaimEntity): Long {
        if (fingerprintClaims.any { it.fingerprint == claim.fingerprint }) return -1L
        fingerprintClaims += claim
        return fingerprintClaims.size.toLong()
    }

    override suspend fun deleteFingerprintClaim(fingerprint: String) {
        fingerprintClaims.removeAll { it.fingerprint == fingerprint }
    }
}

fun TransactionEntity.allFieldValues(): String = buildString {
    append(uniqueKey).append('|').append(provider).append('|').append(customerId).append('|')
    append(customerName).append('|').append(payingNumber).append('|').append(rechargeNumber).append('|')
    append(amount).append('|').append(plan).append('|').append(ussdCode).append('|').append(status).append('|')
    append(amtelConfirmationRef).append('|').append(errorMessage).append('|').append(rawSms).append('|')
    append(timestamp).append('|').append(providerEventTimestamp).append('|').append(receivedAt).append('|')
    append(fingerprint).append('|').append(sentAt)
}
