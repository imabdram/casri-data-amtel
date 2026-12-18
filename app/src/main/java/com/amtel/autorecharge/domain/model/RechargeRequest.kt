package com.amtel.autorecharge.domain.model

data class RechargeRequest(
    val transactionId: Long,
    val customerName: String,
    val payingNumber: String,
    val rechargeNumber: String,
    val amount: Double,
    val plan: PlanType,
    val ussdCode: String,
    /** Remote requests keep the cancel overlay even when the overlay setting is off. */
    val requireOverlay: Boolean = false
)
