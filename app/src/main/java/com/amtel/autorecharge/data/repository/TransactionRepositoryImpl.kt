package com.amtel.autorecharge.data.repository

import com.amtel.autorecharge.data.local.dao.TransactionDao
import com.amtel.autorecharge.data.local.entity.TransactionEntity
import com.amtel.autorecharge.data.local.model.TransactionListItem
import com.amtel.autorecharge.data.local.model.TransactionStatusCounts
import com.amtel.autorecharge.domain.model.TransactionHistoryFilter
import com.amtel.autorecharge.domain.model.TransactionStatus
import androidx.paging.PagingSource
import com.amtel.autorecharge.domain.repository.TransactionRepository
import androidx.room.withTransaction
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class TransactionRepositoryImpl @Inject constructor(
    private val database: com.amtel.autorecharge.data.local.AppDatabase,
    private val transactionDao: TransactionDao,
    private val outboxDao: com.amtel.autorecharge.data.local.dao.CustomerSyncOutboxDao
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

    override suspend fun getRecentByCustomer(customerId: Long, limit: Int): List<TransactionEntity> =
        withContext(Dispatchers.IO) {
            transactionDao.getRecentByCustomer(customerId, limit)
        }

    override suspend fun setSentAtIfMissing(id: Long, sentAt: Long) = withContext(Dispatchers.IO) {
        database.withTransaction {
            // Recovery fills a missing sentAt on an already-SENT row. It is part of the
            // synchronized read model, so enqueue the updated row when it actually changes.
            if (transactionDao.setSentAtIfMissing(id, sentAt) > 0) touchAndEnqueue(id)
        }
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

    override fun observeById(id: Long): Flow<TransactionEntity?> = transactionDao.observeById(id)

    override suspend fun claimForRetry(id: Long): Boolean = withContext(Dispatchers.IO) {
        database.withTransaction {
            val changed = transactionDao.claimForRetry(id) > 0
            if (changed) touchAndEnqueue(id)
            changed
        }
    }

    override suspend fun markSendingIfQueued(id: Long): Boolean = withContext(Dispatchers.IO) {
        database.withTransaction {
            val changed = transactionDao.markSendingIfQueued(id) > 0
            if (changed) touchAndEnqueue(id)
            changed
        }
    }

    override suspend fun updateStatusIfInFlight(
        id: Long,
        status: TransactionStatus,
        errorMessage: String?
    ): Boolean = withContext(Dispatchers.IO) {
        database.withTransaction {
            val changed = transactionDao.updateStatusIfInFlight(id, status, errorMessage) > 0
            if (changed) touchAndEnqueue(id)
            changed
        }
    }

    override suspend fun getBySyncId(syncId: String): TransactionEntity? = withContext(Dispatchers.IO) {
        transactionDao.getBySyncId(syncId)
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

    override suspend fun getTodayAutomaticStats(startOfDay: Long): Pair<Int, Double> =
        withContext(Dispatchers.IO) {
            val stats = transactionDao.getTodayAutomaticStats(startOfDay)
            stats.count to stats.total
        }

    override suspend fun getDailyTransactionSummary(
        startOfDay: Long
    ): TransactionRepository.DailyTransactionSummary = withContext(Dispatchers.IO) {
        val summary = transactionDao.getDailyTransactionSummary(startOfDay)
        TransactionRepository.DailyTransactionSummary(summary.completed, summary.failed)
    }

    override fun getActionNeededCount(): Flow<Int> = transactionDao.getActionNeededCount()

    override fun observeQueueLength(): Flow<Int> = transactionDao.observeQueueLength()

    override fun observeLastSuccessfulRecharge(): Flow<TransactionRepository.LastSuccessfulRecharge?> =
        transactionDao.observeLastSuccessfulRecharge().map { summary ->
            summary?.let {
                TransactionRepository.LastSuccessfulRecharge(it.customerName, it.amount, it.timestamp)
            }
        }

    override suspend fun getSinceStats(since: Long): TransactionRepository.SinceStats =
        withContext(Dispatchers.IO) {
            val stats = transactionDao.getSinceStats(since)
            TransactionRepository.SinceStats(stats.total, stats.confirmed)
        }

    override suspend fun insert(transaction: TransactionEntity): Long = withContext(Dispatchers.IO) {
        database.withTransaction {
            val now = System.currentTimeMillis()
            val toSave = transaction.copy(updatedAt = if (transaction.updatedAt > 0) transaction.updatedAt else now)
            val id = transactionDao.insert(toSave)
            if (id != -1L) {
                val saved = transactionDao.getById(id) ?: toSave.copy(id = id)
                enqueue(saved)
            }
            id
        }
    }

    override suspend fun update(transaction: TransactionEntity) = withContext(Dispatchers.IO) {
        database.withTransaction {
            val saved = transaction.copy(
                updatedAt = System.currentTimeMillis(),
                syncVersion = transaction.syncVersion + 1
            )
            transactionDao.update(saved)
            enqueue(saved)
        }
    }

    override suspend fun updateStatus(
        id: Long,
        status: TransactionStatus,
        errorMessage: String?
    ) = withContext(Dispatchers.IO) {
        database.withTransaction {
            transactionDao.updateStatus(id, status, errorMessage)
            // A user-initiated retry re-queues the row; startup recovery must treat it as
            // this phone's work again instead of skipping it as a remote-only record.
            if (status == TransactionStatus.QUEUED) transactionDao.clearRemoteApplied(id)
            touchAndEnqueue(id)
        }
    }

    override suspend fun markSent(id: Long, sentAt: Long) = withContext(Dispatchers.IO) {
        database.withTransaction {
            if (transactionDao.markSent(id, sentAt) > 0) touchAndEnqueue(id)
        }
    }

    override suspend fun updateUssdCode(id: Long, ussdCode: String) = withContext(Dispatchers.IO) {
        // USSD codes stay device-local and sanitized; they are not synchronized.
        transactionDao.updateUssdCode(id, ussdCode)
    }

    override suspend fun markUncertainIfAwaitingConfirmationTimedOut(id: Long, sentAt: Long): Boolean =
        withContext(Dispatchers.IO) {
            database.withTransaction {
                val changed = transactionDao.markUncertainIfAwaitingConfirmationTimedOut(id, sentAt) > 0
                if (changed) touchAndEnqueue(id)
                changed
            }
        }

    override suspend fun confirm(id: Long, ref: String) = withContext(Dispatchers.IO) {
        database.withTransaction {
            transactionDao.confirm(id, ref)
            touchAndEnqueue(id)
        }
    }

    override suspend fun confirmFromUssdDialog(id: Long): Boolean = withContext(Dispatchers.IO) {
        database.withTransaction {
            val changed = transactionDao.confirmFromUssdDialog(id) > 0
            if (changed) touchAndEnqueue(id)
            changed
        }
    }

    override suspend fun markDialogFailed(id: Long, message: String): Boolean =
        withContext(Dispatchers.IO) {
            database.withTransaction {
                val changed = transactionDao.markDialogFailed(id, message) > 0
                if (changed) touchAndEnqueue(id)
                changed
            }
        }

    override suspend fun markDialogUncertain(id: Long, message: String): Boolean =
        withContext(Dispatchers.IO) {
            database.withTransaction {
                val changed = transactionDao.markDialogUncertain(id, message) > 0
                if (changed) touchAndEnqueue(id)
                changed
            }
        }

    override suspend fun findDialogConfirmedByRechargeAndAmount(
        rechargeNumber: String,
        amount: Double,
        since: Long
    ): TransactionEntity? = withContext(Dispatchers.IO) {
        transactionDao.findDialogConfirmedByRechargeAndAmount(rechargeNumber, amount, since)
    }

    override suspend fun replaceDialogConfirmationRef(id: Long, ref: String): Boolean =
        withContext(Dispatchers.IO) {
            database.withTransaction {
                val changed = transactionDao.replaceDialogConfirmationRef(id, ref) > 0
                if (changed) touchAndEnqueue(id)
                changed
            }
        }

    private suspend fun touchAndEnqueue(id: Long) {
        val current = transactionDao.getById(id) ?: return
        val updated = current.copy(updatedAt = System.currentTimeMillis(), syncVersion = current.syncVersion + 1)
        transactionDao.update(updated)
        enqueue(updated)
    }

    private suspend fun enqueue(tx: TransactionEntity) {
        com.amtel.autorecharge.data.sync.SyncEventOutbox.enqueue(
            outboxDao = outboxDao,
            entityType = com.amtel.autorecharge.data.local.entity.CustomerSyncOutboxEntity.ENTITY_TRANSACTION,
            entityId = tx.syncId,
            operation = "upsert",
            entityVersion = tx.syncVersion,
            payload = com.amtel.autorecharge.data.repository.CustomerSyncRoomApplier.transactionPayload(tx)
        )
    }
}
