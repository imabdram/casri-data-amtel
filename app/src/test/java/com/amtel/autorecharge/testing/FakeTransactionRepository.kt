package com.amtel.autorecharge.testing

import androidx.paging.PagingSource
import com.amtel.autorecharge.data.local.entity.TransactionEntity
import com.amtel.autorecharge.data.local.model.TransactionListItem
import com.amtel.autorecharge.data.local.model.TransactionStatusCounts
import com.amtel.autorecharge.domain.model.TransactionHistoryFilter
import com.amtel.autorecharge.domain.model.TransactionStatus
import com.amtel.autorecharge.domain.repository.TransactionRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf

open class FakeTransactionRepository : TransactionRepository {

    val inserted = mutableListOf<TransactionEntity>()
    val statusUpdates = mutableListOf<Triple<Long, TransactionStatus, String?>>()
    val ussdUpdates = mutableListOf<Pair<Long, String>>()
    val markedSent = mutableListOf<Pair<Long, Long>>()

    var sending: List<TransactionEntity> = emptyList()
    var sent: List<TransactionEntity> = emptyList()
    var queued: List<TransactionEntity> = emptyList()
    var recentManualRecharge: TransactionEntity? = null

    override fun getAll(): Flow<List<TransactionEntity>> = MutableStateFlow(inserted.toList())
    override fun searchHistory(
        search: String,
        filter: TransactionHistoryFilter,
        fromTimestamp: Long,
        toTimestamp: Long
    ): PagingSource<Int, TransactionListItem> = error("Not used by these tests")

    override fun observeStatusCounts(): Flow<TransactionStatusCounts> = error("Not used by these tests")
    override suspend fun getQueued(): List<TransactionEntity> = queued
    override suspend fun getSending(): List<TransactionEntity> = sending
    override suspend fun getSent(): List<TransactionEntity> = sent

    override suspend fun setSentAtIfMissing(id: Long, sentAt: Long) {
        val index = inserted.indexOfFirst { it.id == id }
        if (index >= 0 && inserted[index].sentAt == null) {
            inserted[index] = inserted[index].copy(sentAt = sentAt)
        }
    }

    override fun getSince(startOfDay: Long): Flow<List<TransactionEntity>> =
        MutableStateFlow(inserted.toList())

    override fun observeTodayStats(startOfDay: Long): Flow<TransactionRepository.DashboardStats> =
        MutableStateFlow(TransactionRepository.DashboardStats(0, 0.0, 0, 0))

    override suspend fun getById(id: Long): TransactionEntity? = inserted.firstOrNull { it.id == id }

    override fun observeById(id: Long): Flow<TransactionEntity?> = flowOf(inserted.firstOrNull { it.id == id })

    override suspend fun claimForRetry(id: Long): Boolean {
        val index = inserted.indexOfFirst { it.id == id }
        if (index < 0) return false
        val current = inserted[index]
        if (current.status !in setOf(
                TransactionStatus.FAILED,
                TransactionStatus.UNCERTAIN,
                TransactionStatus.MANUAL_REVIEW
            )
        ) return false
        statusUpdates += Triple(id, TransactionStatus.QUEUED, null)
        inserted[index] = current.copy(
            status = TransactionStatus.QUEUED,
            errorMessage = null,
            sentAt = null,
            remoteApplied = false
        )
        return true
    }

    override suspend fun markSendingIfQueued(id: Long): Boolean {
        val index = inserted.indexOfFirst { it.id == id }
        if (index < 0 || inserted[index].status != TransactionStatus.QUEUED) return false
        statusUpdates += Triple(id, TransactionStatus.SENDING, inserted[index].errorMessage)
        inserted[index] = inserted[index].copy(status = TransactionStatus.SENDING)
        return true
    }

    override suspend fun updateStatusIfInFlight(
        id: Long,
        status: TransactionStatus,
        errorMessage: String?
    ): Boolean {
        val index = inserted.indexOfFirst { it.id == id }
        if (index < 0) return false
        if (inserted[index].status !in setOf(TransactionStatus.QUEUED, TransactionStatus.SENDING)) return false
        statusUpdates += Triple(id, status, errorMessage)
        inserted[index] = inserted[index].copy(status = status, errorMessage = errorMessage)
        return true
    }

    override suspend fun getRecentByCustomer(customerId: Long, limit: Int): List<TransactionEntity> =
        inserted.filter { it.customerId == customerId }.take(limit)
    override suspend fun getBySyncId(syncId: String): TransactionEntity? =
        inserted.firstOrNull { it.syncId == syncId }
    override suspend fun getByUniqueKey(key: String): TransactionEntity? =
        inserted.firstOrNull { it.uniqueKey == key }

    override suspend fun getByFingerprint(fingerprint: String): TransactionEntity? =
        inserted.firstOrNull { fingerprint.isNotBlank() && it.fingerprint == fingerprint }

    override suspend fun getByConfirmationRef(ref: String): TransactionEntity? =
        inserted.firstOrNull { it.amtelConfirmationRef == ref }

    override suspend fun findRecentFailedByRechargeAndAmount(
        rechargeNumber: String,
        amount: Double,
        since: Long
    ): TransactionEntity? = null

    override suspend fun findPendingByRechargeAndAmount(
        rechargeNumber: String,
        amount: Double
    ): TransactionEntity? =
        inserted.firstOrNull {
            it.rechargeNumber == rechargeNumber && it.amount == amount &&
                it.status in setOf(
                    TransactionStatus.SENDING,
                    TransactionStatus.SENT,
                    TransactionStatus.UNCERTAIN
                )
        }

    override suspend fun findRecentManualRecharge(
        customerId: Long,
        payingNumber: String,
        since: Long
    ): TransactionEntity? = recentManualRecharge

    override suspend fun getTodayStats(startOfDay: Long): Pair<Int, Double> = 0 to 0.0
    var todayAutomaticStats: Pair<Int, Double> = 0 to 0.0
    override suspend fun getTodayAutomaticStats(startOfDay: Long): Pair<Int, Double> = todayAutomaticStats
    var dailyTransactionSummary = TransactionRepository.DailyTransactionSummary(0, 0)
    override suspend fun getDailyTransactionSummary(
        startOfDay: Long
    ): TransactionRepository.DailyTransactionSummary = dailyTransactionSummary
    override fun getActionNeededCount(): Flow<Int> = MutableStateFlow(0)
    override fun observeQueueLength(): Flow<Int> = MutableStateFlow(0)
    override fun observeLastSuccessfulRecharge(): Flow<TransactionRepository.LastSuccessfulRecharge?> =
        MutableStateFlow(null)

    override suspend fun getSinceStats(since: Long): TransactionRepository.SinceStats =
        TransactionRepository.SinceStats(total = 0, confirmed = 0)

    override suspend fun insert(transaction: TransactionEntity): Long {
        val id = if (transaction.id > 0) transaction.id else (inserted.maxOfOrNull { it.id } ?: 0) + 1
        inserted += transaction.copy(id = id)
        return id
    }

    override suspend fun update(transaction: TransactionEntity) {
        val index = inserted.indexOfFirst { it.id == transaction.id }
        if (index >= 0) inserted[index] = transaction
    }

    override suspend fun updateStatus(id: Long, status: TransactionStatus, errorMessage: String?) {
        statusUpdates += Triple(id, status, errorMessage)
        val index = inserted.indexOfFirst { it.id == id }
        if (index >= 0) {
            inserted[index] = inserted[index].copy(
                status = status,
                errorMessage = errorMessage,
                sentAt = if (status == TransactionStatus.QUEUED) null else inserted[index].sentAt
            )
        }
    }

    override suspend fun markSent(id: Long, sentAt: Long) {
        val index = inserted.indexOfFirst { it.id == id }
        if (index >= 0 && inserted[index].status == TransactionStatus.SENDING) {
            markedSent += id to sentAt
            inserted[index] = inserted[index].copy(status = TransactionStatus.SENT, sentAt = sentAt)
        }
    }

    override suspend fun updateUssdCode(id: Long, ussdCode: String) {
        ussdUpdates += id to ussdCode
        val index = inserted.indexOfFirst { it.id == id }
        if (index >= 0) inserted[index] = inserted[index].copy(ussdCode = ussdCode)
    }

    override suspend fun markUncertainIfAwaitingConfirmationTimedOut(id: Long, sentAt: Long): Boolean = false

    override suspend fun confirm(id: Long, ref: String) {
        val index = inserted.indexOfFirst { it.id == id }
        if (index >= 0) {
            inserted[index] = inserted[index].copy(
                status = TransactionStatus.CONFIRMED,
                amtelConfirmationRef = ref
            )
        }
    }

    override suspend fun confirmFromUssdDialog(id: Long): Boolean {
        val index = inserted.indexOfFirst { it.id == id }
        if (index < 0) return false
        if (inserted[index].status !in setOf(
                TransactionStatus.SENDING,
                TransactionStatus.SENT,
                TransactionStatus.UNCERTAIN
            )
        ) return false
        statusUpdates += Triple(id, TransactionStatus.CONFIRMED, null)
        inserted[index] = inserted[index].copy(
            status = TransactionStatus.CONFIRMED,
            amtelConfirmationRef = "USSD_DIALOG",
            errorMessage = null
        )
        return true
    }

    override suspend fun markDialogFailed(id: Long, message: String): Boolean {
        val index = inserted.indexOfFirst { it.id == id }
        if (index < 0) return false
        if (inserted[index].status !in setOf(
                TransactionStatus.SENDING,
                TransactionStatus.SENT,
                TransactionStatus.UNCERTAIN
            )
        ) return false
        statusUpdates += Triple(id, TransactionStatus.FAILED, message)
        inserted[index] = inserted[index].copy(
            status = TransactionStatus.FAILED,
            errorMessage = message
        )
        return true
    }

    override suspend fun markDialogUncertain(id: Long, message: String): Boolean {
        val index = inserted.indexOfFirst { it.id == id }
        if (index < 0) return false
        if (inserted[index].status !in setOf(
                TransactionStatus.SENDING,
                TransactionStatus.SENT,
                TransactionStatus.UNCERTAIN
            )
        ) return false
        statusUpdates += Triple(id, TransactionStatus.UNCERTAIN, message)
        inserted[index] = inserted[index].copy(
            status = TransactionStatus.UNCERTAIN,
            errorMessage = message
        )
        return true
    }

    override suspend fun findDialogConfirmedByRechargeAndAmount(
        rechargeNumber: String,
        amount: Double,
        since: Long
    ): TransactionEntity? = inserted.firstOrNull {
        it.status == TransactionStatus.CONFIRMED &&
            it.amtelConfirmationRef == "USSD_DIALOG" &&
            it.rechargeNumber == rechargeNumber &&
            it.amount == amount &&
            it.timestamp >= since
    }

    override suspend fun replaceDialogConfirmationRef(id: Long, ref: String): Boolean {
        val index = inserted.indexOfFirst { it.id == id }
        if (index < 0 || inserted[index].amtelConfirmationRef != "USSD_DIALOG") return false
        inserted[index] = inserted[index].copy(amtelConfirmationRef = ref)
        return true
    }
}
