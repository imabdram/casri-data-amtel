package com.amtel.autorecharge.domain.repository

import com.amtel.autorecharge.data.local.entity.CustomerEntity
import kotlinx.coroutines.flow.Flow

interface CustomerRepository {
    fun getAll(): Flow<List<CustomerEntity>>
    suspend fun getById(id: Long): CustomerEntity?
    suspend fun findByNumber(number: String): CustomerEntity?
    suspend fun findByAnyNumberExcept(number: String, excludeId: Long): CustomerEntity?
    fun search(query: String): Flow<List<CustomerEntity>>
    suspend fun save(customer: CustomerEntity): Long
    suspend fun update(customer: CustomerEntity)
    suspend fun delete(customer: CustomerEntity)
    suspend fun count(): Int
}
