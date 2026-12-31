package com.amtel.autorecharge.domain.usecase

import com.amtel.autorecharge.data.local.entity.TransactionEntity
import com.amtel.autorecharge.data.local.entity.CustomerEntity
import com.amtel.autorecharge.data.local.entity.ExternalRechargeEntity
import com.amtel.autorecharge.data.local.entity.AmtelSalesEventEntity
import com.amtel.autorecharge.data.local.entity.PaymentFingerprintClaimEntity
import com.amtel.autorecharge.data.local.entity.UnknownPaymentEntity
import com.amtel.autorecharge.domain.debt.DebtLedger
import com.amtel.autorecharge.domain.model.ParsedSms
import com.amtel.autorecharge.domain.model.RechargeRequest
import com.amtel.autorecharge.domain.model.TransactionStatus
import com.amtel.autorecharge.domain.repository.BundleRepository
import com.amtel.autorecharge.domain.repository.DebtApplicationResult
import com.amtel.autorecharge.domain.repository.DebtRepository
import com.amtel.autorecharge.domain.repository.ExternalRechargeRepository
import com.amtel.autorecharge.domain.repository.AmtelSalesEventRepository
import com.amtel.autorecharge.domain.repository.CustomerRepository
import com.amtel.autorecharge.domain.repository.IgnoredNumberRepository
import com.amtel.autorecharge.domain.repository.TransactionRepository
import com.amtel.autorecharge.domain.repository.UnknownPaymentRepository
import com.amtel.autorecharge.domain.repository.WalletBalanceRepository
import com.amtel.autorecharge.domain.ussd.UssdFormatter
import kotlinx.coroutines.flow.first
import java.util.Calendar
import java.util.Locale
import javax.inject.Inject

class ProcessIncomingSmsUseCase @Inject constructor(
    private val database: IncomingSmsDatabaseOps,
    private val customerRepository: CustomerRepository,
    private val transactionRepository: TransactionRepository,
    private val externalRechargeRepository: ExternalRechargeRepository,
    private val amtelSalesEventRepository: AmtelSalesEventRepository,
    private val unknownPaymentRepository: UnknownPaymentRepository,
    private val ignoredNumberRepository: IgnoredNumberRepository,
    private val bundleRepository: BundleRepository,
    private val settings: RechargeSettings,
    private val ussdQueueManager: RechargeQueue,
    private val notificationHelper: SmsNotifier,
    private val walletBalanceRepository: WalletBalanceRepository,
    private val debtRepository: DebtRepository
) {

    suspend operator fun invoke(parsed: ParsedSms) {
        val masterOn = settings.masterSwitch.first()

        when (parsed) {
            is ParsedSms.Payment -> handlePayment(parsed, masterOn)
            is ParsedSms.AmtelConfirmation -> handleConfirmation(parsed)
            is ParsedSms.MyCashTopUp -> runCatching { walletBalanceRepository.recordMyCashTopUp(parsed) }
        }
    }

    private suspend fun handlePayment(payment: ParsedSms.Payment, masterOn: Boolean) {
        // The balance summary is secondary: a storage failure must never block SMS payment
        // processing, duplicate protection, or recharge queueing.
        runCatching { walletBalanceRepository.recordFromPayment(payment) }

        val existingTransaction = transactionRepository.getByUniqueKey(payment.uniqueKey)
        if (existingTransaction != null) return
        val existingFingerprint = transactionRepository.getByFingerprint(payment.fingerprint)
        if (existingFingerprint != null) return

        val existingUnknown = unknownPaymentRepository.getByUniqueKey(payment.uniqueKey)
        if (existingUnknown != null) return
        val existingUnknownFingerprint = unknownPaymentRepository.getByFingerprint(payment.fingerprint)
        if (existingUnknownFingerprint != null) return

        if (ignoredNumberRepository.getByNumber(payment.payingNumber) != null) return

        if (!masterOn) {
            val customer = customerRepository.findByNumber(payment.payingNumber)
            if (customer == null) {
                insertUnknownIfNew(
                    UnknownPaymentEntity(
                        uniqueKey = payment.uniqueKey,
                        provider = payment.provider,
                        senderName = payment.senderName,
                        payingNumber = payment.payingNumber,
                        amount = payment.amount,
                        rawSms = payment.rawSms,
                        timestamp = payment.timestamp,
                        providerEventTimestamp = payment.providerEventTimestamp,
                        receivedAt = payment.timestamp,
                        fingerprint = payment.fingerprint
                    )
                )
            } else if (customer.debtAmount > 0.0001) {
                applyDebtPayment(payment, customer)
            } else {
                recordForReview(
                    payment = payment,
                    customer = customer,
                    reason = "Automatic recharge was off when this payment was received",
                    notificationTitle = "Payment received while recharge was off"
                )
            }
            return
        }

        val customer = customerRepository.findByNumber(payment.payingNumber)
        if (customer == null) {
            val id = insertUnknownIfNew(
                UnknownPaymentEntity(
                    uniqueKey = payment.uniqueKey,
                    provider = payment.provider,
                    senderName = payment.senderName,
                    payingNumber = payment.payingNumber,
                    amount = payment.amount,
                    rawSms = payment.rawSms,
                    timestamp = payment.timestamp,
                    providerEventTimestamp = payment.providerEventTimestamp,
                    receivedAt = payment.timestamp,
                    fingerprint = payment.fingerprint
                )
            )
            if (id == -1L) return
            notificationHelper.showPaymentNotification(
                "Unknown Payment",
                "\$${payment.amount} from ${payment.senderName}",
                "unknown"
            )
            return
        }

        if (!customer.isEnabled) {
            recordForReview(
                payment = payment,
                customer = customer,
                reason = "Receiving payments is off for this customer",
                notificationTitle = "Payment from a paused customer"
            )
            return
        }

        if (customer.debtAmount > 0.0001) {
            applyDebtPayment(payment, customer)
            return
        }

        val isValidAmount = bundleRepository.isValidAmount(customer.plan, payment.amount)
        val hasPin = settings.amtelPin.first().isNotBlank()
        val ussdCode = UssdFormatter.buildMaskedForStorage(
            customer.plan,
            customer.rechargeNumber,
            payment.amount,
            hasPin
        )
        val reviewWindowMs = settings.externalReviewWindowMs.first().toLong()
        val recentExactExternalRecharge = externalRechargeRepository.findRecent(
            rechargeNumber = customer.rechargeNumber,
            amount = payment.amount,
            since = payment.timestamp - reviewWindowMs
        )
        val latestExactExternalRecharge = externalRechargeRepository.findLatestByNumberAndAmount(
            customer.rechargeNumber,
            payment.amount
        )
        val manualRecharge = transactionRepository.findRecentManualRecharge(
            customerId = customer.id,
            payingNumber = payment.payingNumber,
            since = payment.timestamp - reviewWindowMs
        )
        val eventMatchedExternalRecharge = latestExactExternalRecharge?.let { external ->
            val paymentEvent = payment.providerEventTimestamp
            val externalEvent = external.providerEventTimestamp
            paymentEvent != null && externalEvent != null &&
                    kotlin.math.abs(paymentEvent - externalEvent) <= MAX_EXTERNAL_RECONCILIATION_WINDOW_MS
        } == true
        val recentNumberExternalRecharge = externalRechargeRepository.findRecentForNumber(
            customer.rechargeNumber,
            payment.timestamp - reviewWindowMs
        )
        val externalAmountMismatch = recentNumberExternalRecharge != null &&
                kotlin.math.abs(recentNumberExternalRecharge.amount - payment.amount) > AMOUNT_EPSILON
        val possibleExternalRecharge = recentExactExternalRecharge
            ?: latestExactExternalRecharge?.takeIf { eventMatchedExternalRecharge }
        val requiresManualReview =
            manualRecharge != null || possibleExternalRecharge != null || externalAmountMismatch
        val reviewReason = when {
            manualRecharge != null ->
                "A manual recharge was recently queued for this customer or payment number; review before sending again"
            externalAmountMismatch -> "External recharge detected with a different amount; review required"
            possibleExternalRecharge != null -> "Possible duplicate: external recharge ${possibleExternalRecharge.confirmationRef} was recorded recently"
            else -> null
        }

        val transaction = TransactionEntity(
            uniqueKey = payment.uniqueKey,
            provider = payment.provider,
            customerId = customer.id,
            customerName = customer.name,
            payingNumber = payment.payingNumber,
            rechargeNumber = customer.rechargeNumber,
            amount = payment.amount,
            plan = customer.plan,
            ussdCode = ussdCode,
            status = when {
                !isValidAmount -> TransactionStatus.INVALID_AMOUNT
                requiresManualReview -> TransactionStatus.MANUAL_REVIEW
                else -> TransactionStatus.QUEUED
            },
            rawSms = payment.rawSms,
            errorMessage = reviewReason,
            timestamp = payment.timestamp,
            providerEventTimestamp = payment.providerEventTimestamp,
            receivedAt = payment.timestamp,
            fingerprint = payment.fingerprint
        )

        val id = insertTransactionIfNew(transaction)
        if (id == -1L) return

        if (isValidAmount && !requiresManualReview) {
            ussdQueueManager.enqueue(
                RechargeRequest(
                    transactionId = id,
                    customerName = customer.name,
                    payingNumber = payment.payingNumber,
                    rechargeNumber = customer.rechargeNumber,
                    amount = payment.amount,
                    plan = customer.plan,
                    ussdCode = ussdCode
                )
            )
            notificationHelper.showPaymentNotification(
                "Payment received",
                "${customer.name}: \$${"%.2f".format(Locale.US, payment.amount)} recharge queued · ${automaticCompletedTodaySummary()}",
                "transactions"
            )
        } else if (requiresManualReview) {
            notificationHelper.showPaymentNotification(
                when {
                    manualRecharge != null -> "Recent manual recharge needs review"
                    externalAmountMismatch -> "External recharge amount mismatch"
                    else -> "Possible duplicate recharge"
                },
                "${customer.name} needs manual review before sending",
                "transactions"
            )
        } else {
            notificationHelper.showPaymentNotification(
                "Invalid Amount",
                "\$${payment.amount} from ${customer.name}",
                "transactions"
            )
        }
    }

    /** Records a payment that must not be recharged automatically, so the money is never lost. */
    private suspend fun recordForReview(
        payment: ParsedSms.Payment,
        customer: CustomerEntity,
        reason: String,
        notificationTitle: String
    ) {
        val hasPin = settings.amtelPin.first().isNotBlank()
        val transaction = TransactionEntity(
            uniqueKey = payment.uniqueKey,
            provider = payment.provider,
            customerId = customer.id,
            customerName = customer.name,
            payingNumber = payment.payingNumber,
            rechargeNumber = customer.rechargeNumber,
            amount = payment.amount,
            plan = customer.plan,
            ussdCode = UssdFormatter.buildMaskedForStorage(
                customer.plan,
                customer.rechargeNumber,
                payment.amount,
                hasPin
            ),
            status = TransactionStatus.MANUAL_REVIEW,
            errorMessage = reason,
            rawSms = payment.rawSms,
            timestamp = payment.timestamp,
            providerEventTimestamp = payment.providerEventTimestamp,
            receivedAt = payment.timestamp,
            fingerprint = payment.fingerprint
        )
        val id = insertTransactionIfNew(transaction)
        if (id != -1L) {
            notificationHelper.showPaymentNotification(
                notificationTitle,
                "${customer.name}: review this payment in Transactions",
                "transactions"
            )
        }
    }

    private suspend fun applyDebtPayment(payment: ParsedSms.Payment, customer: CustomerEntity) {
        val debt = DebtLedger.normalizeBalance(customer.debtAmount)
        if (debt <= EPSILON) return
        val hasPin = settings.amtelPin.first().isNotBlank()
        val maskedUssd = UssdFormatter.buildMaskedForStorage(
            customer.plan,
            customer.rechargeNumber,
            payment.amount,
            hasPin
        )
        val debtPortion = minOf(debt, payment.amount)
        val excess = (payment.amount - debtPortion).coerceAtLeast(0.0)
        val isOverpayment = excess > EPSILON
        val remainingAfterPayment = (debt - payment.amount).coerceAtLeast(0.0)
        val debtReason = when {
            isOverpayment ->
                "Payment applied to debt (\$${fmt(debtPortion)}). Debt cleared. No recharge sent."
            remainingAfterPayment <= EPSILON ->
                "Payment applied to debt (\$${fmt(payment.amount)}). Debt cleared. No recharge sent."
            else ->
                "Payment applied to debt (\$${fmt(payment.amount)}). Remaining debt \$${fmt(remainingAfterPayment)}. No recharge sent."
        }
        val excessReason =
            "Payment cleared the debt. Excess \$${fmt(excess)} needs manual review (no recharge sent)."

        var debtTransactionId = -1L
        var excessTransactionId = -1L
        var result: DebtApplicationResult? = null
        database.runInTransaction {
            if (isOverpayment) {
                // Split the payment: the debt part is a DEBT_APPLIED row, the excess is held for review.
                val debtTx = TransactionEntity(
                    uniqueKey = "${payment.uniqueKey}#debt",
                    provider = payment.provider,
                    customerId = customer.id,
                    customerName = customer.name,
                    payingNumber = payment.payingNumber,
                    rechargeNumber = customer.rechargeNumber,
                    amount = debtPortion,
                    plan = customer.plan,
                    ussdCode = maskedUssd,
                    status = TransactionStatus.DEBT_APPLIED,
                    errorMessage = debtReason,
                    rawSms = "",
                    timestamp = payment.timestamp,
                    providerEventTimestamp = payment.providerEventTimestamp,
                    receivedAt = payment.timestamp,
                    fingerprint = ""
                )
                debtTransactionId = insertTransactionIfNew(debtTx)
                if (debtTransactionId != -1L) {
                    result = debtRepository.applyPayment(
                        customerId = customer.id,
                        amount = debtPortion,
                        transactionId = debtTransactionId,
                        note = debtReason
                    )
                    if (result != null) {
                        val excessTx = TransactionEntity(
                            uniqueKey = payment.uniqueKey,
                            provider = payment.provider,
                            customerId = customer.id,
                            customerName = customer.name,
                            payingNumber = payment.payingNumber,
                            rechargeNumber = customer.rechargeNumber,
                            amount = excess,
                            plan = customer.plan,
                            ussdCode = maskedUssd,
                            status = TransactionStatus.MANUAL_REVIEW,
                            errorMessage = excessReason,
                            rawSms = payment.rawSms,
                            timestamp = payment.timestamp,
                            providerEventTimestamp = payment.providerEventTimestamp,
                            receivedAt = payment.timestamp,
                            fingerprint = payment.fingerprint
                        )
                        excessTransactionId = insertTransactionIfNew(excessTx)
                    }
                }
            } else {
                val tx = TransactionEntity(
                    uniqueKey = payment.uniqueKey,
                    provider = payment.provider,
                    customerId = customer.id,
                    customerName = customer.name,
                    payingNumber = payment.payingNumber,
                    rechargeNumber = customer.rechargeNumber,
                    amount = payment.amount,
                    plan = customer.plan,
                    ussdCode = maskedUssd,
                    status = TransactionStatus.DEBT_APPLIED,
                    errorMessage = debtReason,
                    rawSms = payment.rawSms,
                    timestamp = payment.timestamp,
                    providerEventTimestamp = payment.providerEventTimestamp,
                    receivedAt = payment.timestamp,
                    fingerprint = payment.fingerprint
                )
                debtTransactionId = insertTransactionIfNew(tx)
                if (debtTransactionId != -1L) {
                    result = debtRepository.applyPayment(
                        customerId = customer.id,
                        amount = payment.amount,
                        transactionId = debtTransactionId,
                        note = debtReason
                    )
                }
            }
        }
        val applied = result ?: return
        if (debtTransactionId == -1L) return
        transactionRepository.refreshDailySummary(notificationHelper)

        if (isOverpayment && excessTransactionId != -1L) {
            notificationHelper.showPaymentNotification(
                "Debt cleared, excess needs review",
                "${customer.name}: \$${fmt(debtPortion)} applied to debt. Excess \$${fmt(excess)} needs review.",
                "transactions"
            )
        } else {
            notificationHelper.showPaymentNotification(
                if (remainingAfterPayment <= EPSILON) "Debt cleared" else "Payment applied to debt",
                "${customer.name}: \$${fmt(payment.amount)} applied to debt. Remaining \$${fmt(applied.balanceAfter)}.",
                "transactions"
            )
        }
    }

    private fun fmt(amount: Double): String = "%.2f".format(Locale.US, amount)

    private suspend fun insertUnknownIfNew(payment: UnknownPaymentEntity): Long =
        database.runInTransaction {
            if (isDuplicate(payment.uniqueKey, payment.fingerprint)) {
                -1L
            } else if (database.findIgnoredNumber(payment.payingNumber)) {
                -1L
            } else if (!claimFingerprint(payment.fingerprint, payment.timestamp)) {
                -1L
            } else {
                val id = database.insertUnknownPayment(payment)
                if (id == -1L) releaseFingerprintClaim(payment.fingerprint)
                id
            }
        }

    private suspend fun insertTransactionIfNew(transaction: TransactionEntity): Long =
        database.runInTransaction {
            if (isDuplicate(transaction.uniqueKey, transaction.fingerprint)) {
                -1L
            } else if (database.findIgnoredNumber(transaction.payingNumber)) {
                -1L
            } else if (!claimFingerprint(transaction.fingerprint, transaction.timestamp)) {
                -1L
            } else {
                val id = database.insertTransaction(transaction)
                if (id == -1L) releaseFingerprintClaim(transaction.fingerprint)
                id
            }
        }

    private suspend fun claimFingerprint(fingerprint: String, createdAt: Long): Boolean {
        if (fingerprint.isBlank()) return true
        return database.insertFingerprintClaim(
            PaymentFingerprintClaimEntity(fingerprint = fingerprint, createdAt = createdAt)
        ) != -1L
    }

    private suspend fun releaseFingerprintClaim(fingerprint: String) {
        if (fingerprint.isBlank()) return
        database.deleteFingerprintClaim(fingerprint)
    }

    private suspend fun isDuplicate(uniqueKey: String, fingerprint: String): Boolean {
        return database.findTransactionByUniqueKey(uniqueKey) != null ||
            database.findUnknownByUniqueKey(uniqueKey) != null ||
            (fingerprint.isNotBlank() &&
                (database.findTransactionByFingerprint(fingerprint) != null ||
                    database.findUnknownByFingerprint(fingerprint) != null))
    }

    private suspend fun handleConfirmation(confirmation: ParsedSms.AmtelConfirmation) {
        if (!confirmation.isReversal && confirmation.updatesEvcBalance) {
            settings.setLatestEvcBalance(confirmation.newEvcBalance)
            if (confirmation.newEvcBalance < LOW_AMTEL_BALANCE_THRESHOLD) {
                notificationHelper.showAlert(
                    "Low Amtel balance",
                    "Your Amtel balance is \$${"%.2f".format(java.util.Locale.US, confirmation.newEvcBalance)}. Please top up before recharging."
                )
            }
        }

        // A top-up of our own EVC balance is not a sale: never add it to Sales today or
        // reconcile it against pending customer recharges.
        if (confirmation.isTopUp) return

        amtelSalesEventRepository.record(
            AmtelSalesEventEntity(
                eventRef = confirmation.ref,
                reversedRef = confirmation.reversedRef,
                rechargeNumber = confirmation.rechargeNumber.takeIf { it.isNotBlank() },
                amount = confirmation.amount,
                isReversal = confirmation.isReversal,
                timestamp = confirmation.providerEventTimestamp ?: confirmation.timestamp,
                providerEventTimestamp = confirmation.providerEventTimestamp,
                receivedAt = confirmation.timestamp
            )
        )

        if (confirmation.isReversal) return

        val transaction = transactionRepository.findPendingByRechargeAndAmount(
            confirmation.rechargeNumber,
            confirmation.amount
        )
        if (transaction != null) {
            transactionRepository.confirm(transaction.id, confirmation.ref)
            transactionRepository.refreshDailySummary(notificationHelper)
        } else {
            // A USSD dialog may have confirmed this recharge already. Attach the late 913 SMS
            // to that row instead of creating a duplicate external recharge.
            val dialogConfirmed = transactionRepository.findDialogConfirmedByRechargeAndAmount(
                rechargeNumber = confirmation.rechargeNumber,
                amount = confirmation.amount,
                since = confirmation.timestamp - MAX_EXTERNAL_RECONCILIATION_WINDOW_MS
            )
            if (dialogConfirmed != null) {
                transactionRepository.replaceDialogConfirmationRef(dialogConfirmed.id, confirmation.ref)
                return
            }
            val lateFailed = transactionRepository.findRecentFailedByRechargeAndAmount(
                rechargeNumber = confirmation.rechargeNumber,
                amount = confirmation.amount,
                since = confirmation.timestamp - MAX_EXTERNAL_RECONCILIATION_WINDOW_MS
            )
            if (lateFailed != null) {
                transactionRepository.confirm(lateFailed.id, confirmation.ref)
                transactionRepository.refreshDailySummary(notificationHelper)
                return
            }
            if (transactionRepository.getByConfirmationRef(confirmation.ref) == null) {
                externalRechargeRepository.record(
                    ExternalRechargeEntity(
                        confirmationRef = confirmation.ref,
                        rechargeNumber = confirmation.rechargeNumber,
                        amount = confirmation.amount,
                        newEvcBalance = confirmation.newEvcBalance,
                        timestamp = confirmation.timestamp,
                        providerEventTimestamp = confirmation.providerEventTimestamp,
                        receivedAt = confirmation.timestamp
                    )
                )
            }
        }
    }

    /** Running total of today's confirmed automatic recharges for the payment notification. */
    private suspend fun automaticCompletedTodaySummary(): String {
        val startOfDay = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val (count, total) = transactionRepository.getTodayAutomaticStats(startOfDay)
        return "$count automatic recharges completed today (\$${"%.2f".format(Locale.US, total)})"
    }

    companion object {
        private const val EPSILON = 0.0001
        private const val AMOUNT_EPSILON = 0.0001
        private const val MAX_EXTERNAL_RECONCILIATION_WINDOW_MS = 24 * 60 * 60 * 1000L
        private const val LOW_AMTEL_BALANCE_THRESHOLD = 2.0
    }
}
