package com.amtel.autorecharge.data.local.model

import com.amtel.autorecharge.domain.model.PlanType
import com.amtel.autorecharge.domain.model.TransactionStatus

/** Lightweight history row. Deliberately excludes raw SMS and USSD payloads. */
data class TransactionListItem(
    val id: Long,
    val customerId: Long?,
    val customerName: String,
    val payingNumber: String,
    val rechargeNumber: String,
    val amount: Double,
    val plan: PlanType,
    val status: TransactionStatus,
    val timestamp: Long,
    val errorMessage: String? = null
)
