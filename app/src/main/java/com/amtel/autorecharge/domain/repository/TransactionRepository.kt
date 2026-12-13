package com.amtel.autorecharge.domain.repository

import com.amtel.autorecharge.data.local.entity.TransactionEntity
import com.amtel.autorecharge.domain.model.TransactionStatus
import kotlinx.coroutines.flow.Flow

interface TransactionRepository {
    fun getAll(): Flow<List<TransactionEntity>>
    fun getSince(startOfDay: Long): Flow<List<TransactionEntity>>
    suspend fun getById(id: Long): TransactionEntity?
    suspend fun getByUniqueKey(key: String): TransactionEntity?
    suspend fun findPendingByRechargeAndAmount(rechargeNumber: String, amount: Double): TransactionEntity?
    suspend fun getTodayStats(startOfDay: Long): Pair<Int, Double>
    fun getActionNeededCount(): Flow<Int>
    suspend fun insert(transaction: TransactionEntity): Long
    suspend fun update(transaction: TransactionEntity)
    suspend fun updateStatus(id: Long, status: TransactionStatus, errorMessage: String? = null)
    suspend fun confirm(id: Long, ref: String)
}
