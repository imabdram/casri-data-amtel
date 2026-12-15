package com.amtel.autorecharge.domain.usecase

import androidx.room.withTransaction
import com.amtel.autorecharge.data.local.AppDatabase
import com.amtel.autorecharge.data.local.entity.CustomerEntity
import com.amtel.autorecharge.data.local.entity.IgnoredNumberEntity
import com.amtel.autorecharge.domain.repository.CustomerRepository
import com.amtel.autorecharge.domain.repository.IgnoredNumberRepository
import javax.inject.Inject

class ResolveUnknownPaymentUseCase @Inject constructor(
    private val database: AppDatabase,
    private val customerRepository: CustomerRepository,
    private val ignoredNumberRepository: IgnoredNumberRepository
) {
    suspend fun addCustomerAndDismiss(paymentId: Long, customer: CustomerEntity): Long =
        database.withTransaction {
            val customerId = customerRepository.save(customer)
            database.unknownPaymentDao().dismiss(paymentId)
            customerId
        }

    suspend fun ignoreAndDismiss(paymentId: Long, ignoredNumber: IgnoredNumberEntity) {
        database.withTransaction {
            ignoredNumberRepository.insert(ignoredNumber)
            database.unknownPaymentDao().dismiss(paymentId)
        }
    }
}
