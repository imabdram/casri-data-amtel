package com.amtel.autorecharge.domain.repository

import com.amtel.autorecharge.data.local.entity.DebtEventEntity
import kotlinx.coroutines.flow.Flow

data class DebtApplicationResult(
    val appliedAmount: Double,
    val balanceBefore: Double,
    val balanceAfter: Double,
    val cleared: Boolean,
    val excessAmount: Double
)

interface DebtRepository {
    fun observeEvents(customerId: Long): Flow<List<DebtEventEntity>>
    suspend fun getEvents(customerId: Long): List<DebtEventEntity>

    /**
     * Applies [amount] to [customerId]'s debt atomically. Idempotent per [transactionId].
     * Returns null when [transactionId] was already applied.
     */
    suspend fun applyPayment(
        customerId: Long,
        amount: Double,
        transactionId: Long,
        note: String?
    ): DebtApplicationResult?

    /** Manual debt change (absolute balance). Records an audit event. */
    suspend fun setDebt(customerId: Long, newDebtAmount: Double, note: String?)

    /** Adds [amount] to the current debt (increment). Returns null for an invalid amount. */
    suspend fun addDebt(customerId: Long, amount: Double, note: String?): DebtApplicationResult?

    /** Records a manual payment against the current debt. Returns null when there is no debt. */
    suspend fun recordPayment(customerId: Long, amount: Double, note: String?): DebtApplicationResult?

    /** Undoes a previous event without overwriting newer debt changes. Cannot reverse twice. */
    suspend fun reverseEvent(eventId: Long): Boolean
}
