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

    /** Manual debt change (set/add). Records an audit event. */
    suspend fun setDebt(customerId: Long, newDebtAmount: Double, note: String?)

    /** Restores debt by undoing a previous payment-applied event. */
    suspend fun reverseEvent(eventId: Long): Boolean
}
