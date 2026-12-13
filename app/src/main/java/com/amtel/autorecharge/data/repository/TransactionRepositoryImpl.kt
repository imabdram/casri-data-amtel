package com.amtel.autorecharge.data.repository

import com.amtel.autorecharge.data.local.dao.TransactionDao
import com.amtel.autorecharge.data.local.entity.TransactionEntity
import com.amtel.autorecharge.domain.model.TransactionStatus
import com.amtel.autorecharge.domain.repository.TransactionRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class TransactionRepositoryImpl @Inject constructor(
    private val transactionDao: TransactionDao
) : TransactionRepository {

    override fun getAll(): Flow<List<TransactionEntity>> = transactionDao.getAll()

    override fun getSince(startOfDay: Long): Flow<List<TransactionEntity>> =
        transactionDao.getSince(startOfDay)

    override suspend fun getById(id: Long): TransactionEntity? = withContext(Dispatchers.IO) {
        transactionDao.getById(id)
    }

    override suspend fun getByUniqueKey(key: String): TransactionEntity? = withContext(Dispatchers.IO) {
        transactionDao.getByUniqueKey(key)
    }

    override suspend fun findPendingByRechargeAndAmount(
        rechargeNumber: String,
        amount: Double
    ): TransactionEntity? = withContext(Dispatchers.IO) {
        transactionDao.findPendingByRechargeAndAmount(rechargeNumber, amount)
    }

    override suspend fun getTodayStats(startOfDay: Long): Pair<Int, Double> =
        withContext(Dispatchers.IO) {
            val stats = transactionDao.getTodayStats(startOfDay)
            stats.count to stats.total
        }

    override fun getActionNeededCount(): Flow<Int> = transactionDao.getActionNeededCount()

    override suspend fun insert(transaction: TransactionEntity): Long = withContext(Dispatchers.IO) {
        transactionDao.insert(transaction)
    }

    override suspend fun update(transaction: TransactionEntity) = withContext(Dispatchers.IO) {
        transactionDao.update(transaction)
    }

    override suspend fun updateStatus(
        id: Long,
        status: TransactionStatus,
        errorMessage: String?
    ) = withContext(Dispatchers.IO) {
        transactionDao.updateStatus(id, status, errorMessage)
    }

    override suspend fun confirm(id: Long, ref: String) = withContext(Dispatchers.IO) {
        transactionDao.confirm(id, ref)
    }
}
