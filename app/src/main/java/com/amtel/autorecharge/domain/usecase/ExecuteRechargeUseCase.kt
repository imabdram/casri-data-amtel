package com.amtel.autorecharge.domain.usecase

import com.amtel.autorecharge.data.local.SettingsDataStore
import com.amtel.autorecharge.data.local.entity.CustomerEntity
import com.amtel.autorecharge.data.local.entity.TransactionEntity
import com.amtel.autorecharge.domain.model.RechargeRequest
import com.amtel.autorecharge.domain.model.TransactionStatus
import com.amtel.autorecharge.domain.repository.TransactionRepository
import com.amtel.autorecharge.domain.ussd.UssdFormatter
import com.amtel.autorecharge.service.UssdQueueManager
import kotlinx.coroutines.flow.first
import javax.inject.Inject

class ExecuteRechargeUseCase @Inject constructor(
    private val transactionRepository: TransactionRepository,
    private val ussdQueueManager: UssdQueueManager,
    private val settings: SettingsDataStore
) {

    suspend operator fun invoke(customer: CustomerEntity, amount: Double): Long {
        val hasPin = settings.amtelPin.first().isNotBlank()
        val ussdCode = UssdFormatter.buildMaskedForStorage(
            customer.plan,
            customer.rechargeNumber,
            amount,
            hasPin
        )

        val transaction = TransactionEntity(
            uniqueKey = "MANUAL_${customer.rechargeNumber}_${amount}_${System.currentTimeMillis()}",
            provider = "MANUAL",
            customerId = customer.id,
            customerName = customer.name,
            payingNumber = customer.payingNumber,
            rechargeNumber = customer.rechargeNumber,
            amount = amount,
            plan = customer.plan,
            ussdCode = ussdCode,
            status = TransactionStatus.QUEUED,
            rawSms = "",
            timestamp = System.currentTimeMillis()
        )

        val id = transactionRepository.insert(transaction)
        if (id != -1L) {
            ussdQueueManager.enqueue(
                RechargeRequest(
                    transactionId = id,
                    customerName = customer.name,
                    payingNumber = customer.payingNumber,
                    rechargeNumber = customer.rechargeNumber,
                    amount = amount,
                    plan = customer.plan,
                    ussdCode = ussdCode
                )
            )
        }
        return id
    }
}
