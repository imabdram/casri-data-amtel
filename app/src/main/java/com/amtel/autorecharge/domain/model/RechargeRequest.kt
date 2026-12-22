package com.amtel.autorecharge.domain.model

data class RechargeRequest(
    val transactionId: Long,
    val customerName: String,
    val payingNumber: String,
    val rechargeNumber: String,
    val amount: Double,
    val plan: PlanType,
    val ussdCode: String
)
