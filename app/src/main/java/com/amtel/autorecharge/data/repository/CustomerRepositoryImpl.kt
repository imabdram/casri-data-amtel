package com.amtel.autorecharge.data.repository

import com.amtel.autorecharge.data.local.dao.CustomerDao
import com.amtel.autorecharge.data.local.entity.CustomerEntity
import com.amtel.autorecharge.data.local.model.CustomerRechargeSummary
import com.amtel.autorecharge.domain.repository.CustomerRepository
import com.amtel.autorecharge.domain.ussd.PhoneNormalizer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class CustomerRepositoryImpl @Inject constructor(
    private val customerDao: CustomerDao
) : CustomerRepository {

    override fun getAll(): Flow<List<CustomerEntity>> = customerDao.getAll()

    override suspend fun getById(id: Long): CustomerEntity? = withContext(Dispatchers.IO) {
        customerDao.getById(id)
    }

    override suspend fun findByNumber(number: String): CustomerEntity? = withContext(Dispatchers.IO) {
        customerDao.findByNumber(number)
    }

    override fun search(query: String): Flow<List<CustomerEntity>> = customerDao.search(query)

    override fun observeRechargeSummaries(): Flow<List<CustomerRechargeSummary>> =
        customerDao.observeRechargeSummaries()

    override fun observeCount(): Flow<Int> = customerDao.observeCount()

    override suspend fun findByAnyNumberExcept(number: String, excludeId: Long): CustomerEntity? =
        withContext(Dispatchers.IO) {
            customerDao.findByAnyNumberExcept(PhoneNormalizer.normalize(number), excludeId)
        }

    override suspend fun save(customer: CustomerEntity): Long = withContext(Dispatchers.IO) {
        val normalized = customer.copy(
            payingNumber = PhoneNormalizer.normalize(customer.payingNumber),
            payingNumber2 = customer.payingNumber2
                ?.takeIf { it.isNotBlank() }
                ?.let { PhoneNormalizer.normalize(it) },
            rechargeNumber = PhoneNormalizer.normalize(customer.rechargeNumber)
        )
        if (normalized.id == 0L) customerDao.insert(normalized) else {
            customerDao.update(normalized)
            normalized.id
        }
    }

    override suspend fun update(customer: CustomerEntity) = withContext(Dispatchers.IO) {
        customerDao.update(
            customer.copy(
                payingNumber = PhoneNormalizer.normalize(customer.payingNumber),
                payingNumber2 = customer.payingNumber2
                    ?.takeIf { it.isNotBlank() }
                    ?.let { PhoneNormalizer.normalize(it) },
                rechargeNumber = PhoneNormalizer.normalize(customer.rechargeNumber)
            )
        )
    }

    override suspend fun delete(customer: CustomerEntity) = withContext(Dispatchers.IO) {
        customerDao.delete(customer)
    }

    override suspend fun count(): Int = withContext(Dispatchers.IO) {
        customerDao.count()
    }
}
