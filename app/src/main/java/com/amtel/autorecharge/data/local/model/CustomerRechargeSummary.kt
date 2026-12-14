package com.amtel.autorecharge.data.local.model

/** Read-only per-customer recharge summary used by the Customers list. */
data class CustomerRechargeSummary(
    val customerId: Long,
    val transactionCount: Int,
    val confirmedTotal: Double,
    val lastTransactionAt: Long?
)
