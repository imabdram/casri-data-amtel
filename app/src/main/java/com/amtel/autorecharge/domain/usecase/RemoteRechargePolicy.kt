package com.amtel.autorecharge.domain.usecase

import com.amtel.autorecharge.domain.model.TransactionStatus

/** Local eligibility rules applied to a remote recharge request before USSD is queued. */
object RemoteRechargePolicy {

    private val retryableStatuses = setOf(
        TransactionStatus.FAILED,
        TransactionStatus.MANUAL_REVIEW,
        TransactionStatus.INVALID_AMOUNT
    )

    /** Returns why the request must be rejected, or null when it can be queued. */
    fun rejectionReason(status: TransactionStatus, amount: Double): String? = when {
        status !in retryableStatuses -> "That transaction is no longer waiting for a retry."
        amount <= 0 -> "That transaction has no valid amount."
        else -> null
    }
}
