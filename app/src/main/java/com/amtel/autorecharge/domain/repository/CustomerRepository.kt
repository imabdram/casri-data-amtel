package com.amtel.autorecharge.domain.repository

import com.amtel.autorecharge.data.local.entity.CustomerEntity
import com.amtel.autorecharge.data.local.model.CustomerRechargeSummary
import kotlinx.coroutines.flow.Flow

interface CustomerRepository {
    fun getAll(): Flow<List<CustomerEntity>>
    suspend fun getAllIncludingDeleted(): List<CustomerEntity>
    suspend fun getById(id: Long): CustomerEntity?
    suspend fun findBySyncId(syncId: String): CustomerEntity?
    /** The single customer owning [number], or null when none or more than one does. */
    suspend fun findByNumber(number: String): CustomerEntity?
    suspend fun findByAnyNumberExcept(number: String, excludeId: Long): CustomerEntity?
    fun search(query: String): Flow<List<CustomerEntity>>
    fun observeRechargeSummaries(): Flow<List<CustomerRechargeSummary>>
    fun observeCount(): Flow<Int>
    suspend fun save(customer: CustomerEntity, queueSync: Boolean = true): Long
    suspend fun update(customer: CustomerEntity)
    suspend fun delete(customer: CustomerEntity)
    suspend fun count(): Int
}
