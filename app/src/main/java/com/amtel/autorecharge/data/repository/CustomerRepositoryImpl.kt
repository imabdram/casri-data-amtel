package com.amtel.autorecharge.data.repository

import com.amtel.autorecharge.data.local.dao.CustomerDao
import com.amtel.autorecharge.data.local.entity.CustomerEntity
import com.amtel.autorecharge.domain.repository.CustomerRepository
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

    override suspend fun save(customer: CustomerEntity): Long = withContext(Dispatchers.IO) {
        if (customer.id == 0L) customerDao.insert(customer) else {
            customerDao.update(customer)
            customer.id
        }
    }

    override suspend fun update(customer: CustomerEntity) = withContext(Dispatchers.IO) {
        customerDao.update(customer)
    }

    override suspend fun delete(customer: CustomerEntity) = withContext(Dispatchers.IO) {
        customerDao.delete(customer)
    }

    override suspend fun count(): Int = withContext(Dispatchers.IO) {
        customerDao.count()
    }
}
