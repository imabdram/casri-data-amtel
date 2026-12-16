package com.amtel.autorecharge.data.repository

import com.amtel.autorecharge.data.local.dao.TransactionDao
import com.amtel.autorecharge.data.local.entity.TransactionEntity
import com.amtel.autorecharge.data.local.model.TransactionListItem
import com.amtel.autorecharge.data.local.model.TransactionStatusCounts
import com.amtel.autorecharge.domain.model.TransactionHistoryFilter
import com.amtel.autorecharge.domain.model.TransactionStatus
import androidx.paging.PagingSource
import com.amtel.autorecharge.domain.repository.TransactionRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class TransactionRepositoryImpl @Inject constructor(
    private val transactionDao: TransactionDao
) : TransactionRepository {

    override fun getAll(): Flow<List<TransactionEntity>> = transactionDao.getAll()

    override fun searchHistory(
        search: String,
        filter: TransactionHistoryFilter,
        fromTimestamp: Long,
        toTimestamp: Long
    ): PagingSource<Int, TransactionListItem> =
        transactionDao.searchHistory(search, filter.name, fromTimestamp, toTimestamp)

    override fun observeStatusCounts(): Flow<TransactionStatusCounts> =
        transactionDao.observeStatusCounts()

    override suspend fun getQueued(): List<TransactionEntity> = withContext(Dispatchers.IO) {
        transactionDao.getQueued()
    }

    override suspend fun getSending(): List<TransactionEntity> = withContext(Dispatchers.IO) {
        transactionDao.getSending()
    }

    override suspend fun getSent(): List<TransactionEntity> = withContext(Dispatchers.IO) {
        transactionDao.getSent()
    }

    override suspend fun setSentAtIfMissing(id: Long, sentAt: Long) = withContext(Dispatchers.IO) {
        transactionDao.setSentAtIfMissing(id, sentAt)
    }

    override fun getSince(startOfDay: Long): Flow<List<TransactionEntity>> =
        transactionDao.getSince(startOfDay)

    override fun observeTodayStats(startOfDay: Long): Flow<TransactionRepository.DashboardStats> =
        transactionDao.observeTodayStats(startOfDay).map { stats ->
            TransactionRepository.DashboardStats(
                todayRecharges = stats.todayRecharges,
                todayTotal = stats.todayTotal,
                pendingCount = stats.pendingCount,
                failedCount = stats.failedCount
            )
        }

    override suspend fun getById(id: Long): TransactionEntity? = withContext(Dispatchers.IO) {
        transactionDao.getById(id)
    }

    override suspend fun getByUniqueKey(key: String): TransactionEntity? = withContext(Dispatchers.IO) {
        transactionDao.getByUniqueKey(key)
    }

    override suspend fun getByFingerprint(fingerprint: String): TransactionEntity? = withContext(Dispatchers.IO) {
        transactionDao.getByFingerprint(fingerprint)
    }

    override suspend fun getByConfirmationRef(ref: String): TransactionEntity? = withContext(Dispatchers.IO) {
        transactionDao.getByConfirmationRef(ref)
    }

    override suspend fun findRecentFailedByRechargeAndAmount(
        rechargeNumber: String,
        amount: Double,
        since: Long
    ): TransactionEntity? = withContext(Dispatchers.IO) {
        transactionDao.findRecentFailedByRechargeAndAmount(rechargeNumber, amount, since)
    }

    override suspend fun findPendingByRechargeAndAmount(
        rechargeNumber: String,
        amount: Double
    ): TransactionEntity? = withContext(Dispatchers.IO) {
        transactionDao.findPendingByRechargeAndAmount(rechargeNumber, amount)
    }

    override suspend fun findRecentManualRecharge(
        customerId: Long,
        payingNumber: String,
        since: Long
    ): TransactionEntity? = withContext(Dispatchers.IO) {
        transactionDao.findRecentManualRecharge(customerId, payingNumber, since)
    }

    override suspend fun getTodayStats(startOfDay: Long): Pair<Int, Double> =
        withContext(Dispatchers.IO) {
            val stats = transactionDao.getTodayStats(startOfDay)
            stats.count to stats.total
        }

    override fun getActionNeededCount(): Flow<Int> = transactionDao.getActionNeededCount()

    override fun observeQueueLength(): Flow<Int> = transactionDao.observeQueueLength()

    override fun observeLastSuccessfulRecharge(): Flow<TransactionRepository.LastSuccessfulRecharge?> =
        transactionDao.observeLastSuccessfulRecharge().map { summary ->
            summary?.let {
                TransactionRepository.LastSuccessfulRecharge(it.customerName, it.amount, it.timestamp)
            }
        }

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

    override suspend fun markSent(id: Long, sentAt: Long) = withContext(Dispatchers.IO) {
        transactionDao.markSent(id, sentAt)
    }

    override suspend fun updateUssdCode(id: Long, ussdCode: String) = withContext(Dispatchers.IO) {
        transactionDao.updateUssdCode(id, ussdCode)
    }

    override suspend fun failIfAwaitingConfirmationTimedOut(id: Long, sentAt: Long): Boolean =
        withContext(Dispatchers.IO) {
            transactionDao.failIfAwaitingConfirmationTimedOut(id, sentAt) > 0
        }

    override suspend fun confirm(id: Long, ref: String) = withContext(Dispatchers.IO) {
        transactionDao.confirm(id, ref)
    }
}
