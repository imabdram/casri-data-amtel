package com.amtel.autorecharge.domain.usecase

import com.amtel.autorecharge.data.local.SettingsDataStore
import com.amtel.autorecharge.data.local.entity.TransactionEntity
import com.amtel.autorecharge.data.local.entity.UnknownPaymentEntity
import com.amtel.autorecharge.domain.model.ParsedSms
import com.amtel.autorecharge.domain.model.RechargeRequest
import com.amtel.autorecharge.domain.model.TransactionStatus
import com.amtel.autorecharge.domain.repository.BundleRepository
import com.amtel.autorecharge.domain.repository.CustomerRepository
import com.amtel.autorecharge.domain.repository.IgnoredNumberRepository
import com.amtel.autorecharge.domain.repository.TransactionRepository
import com.amtel.autorecharge.domain.repository.UnknownPaymentRepository
import com.amtel.autorecharge.domain.ussd.UssdFormatter
import com.amtel.autorecharge.notification.NotificationHelper
import com.amtel.autorecharge.service.UssdQueueManager
import kotlinx.coroutines.flow.first
import javax.inject.Inject

class ProcessIncomingSmsUseCase @Inject constructor(
    private val customerRepository: CustomerRepository,
    private val transactionRepository: TransactionRepository,
    private val unknownPaymentRepository: UnknownPaymentRepository,
    private val ignoredNumberRepository: IgnoredNumberRepository,
    private val bundleRepository: BundleRepository,
    private val settings: SettingsDataStore,
    private val ussdQueueManager: UssdQueueManager,
    private val notificationHelper: NotificationHelper
) {

    suspend operator fun invoke(parsed: ParsedSms) {
        val masterOn = settings.masterSwitch.first()

        when (parsed) {
            is ParsedSms.Payment -> handlePayment(parsed, masterOn)
            is ParsedSms.AmtelConfirmation -> handleConfirmation(parsed)
        }
    }

    private suspend fun handlePayment(payment: ParsedSms.Payment, masterOn: Boolean) {
        if (!masterOn) return

        val existingTransaction = transactionRepository.getByUniqueKey(payment.uniqueKey)
        if (existingTransaction != null) return

        val existingUnknown = unknownPaymentRepository.getByUniqueKey(payment.uniqueKey)
        if (existingUnknown != null) return

        if (ignoredNumberRepository.getByNumber(payment.payingNumber) != null) return

        val customer = customerRepository.findByNumber(payment.payingNumber)
        if (customer == null) {
            val id = unknownPaymentRepository.insert(
                UnknownPaymentEntity(
                    uniqueKey = payment.uniqueKey,
                    provider = payment.provider,
                    senderName = payment.senderName,
                    payingNumber = payment.payingNumber,
                    amount = payment.amount,
                    rawSms = payment.rawSms,
                    timestamp = payment.timestamp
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

        if (!customer.isEnabled) return

        val isValidAmount = bundleRepository.isValidAmount(customer.plan, payment.amount)
        val pin = settings.amtelPin.first()
        val ussdCode = UssdFormatter.buildUssd(customer.plan, customer.rechargeNumber, payment.amount, pin)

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
            status = if (isValidAmount) TransactionStatus.QUEUED else TransactionStatus.INVALID_AMOUNT,
            rawSms = payment.rawSms,
            timestamp = payment.timestamp
        )

        val id = transactionRepository.insert(transaction)
        if (id == -1L) return

        if (isValidAmount) {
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
        } else {
            notificationHelper.showPaymentNotification(
                "Invalid Amount",
                "\$${payment.amount} from ${customer.name}",
                "transactions"
            )
        }
    }

    private suspend fun handleConfirmation(confirmation: ParsedSms.AmtelConfirmation) {
        settings.setLatestEvcBalance(confirmation.newEvcBalance)

        val transaction = transactionRepository.findPendingByRechargeAndAmount(
            confirmation.rechargeNumber,
            confirmation.amount
        )
        if (transaction != null) {
            transactionRepository.confirm(transaction.id, confirmation.ref)
        }
    }
}
