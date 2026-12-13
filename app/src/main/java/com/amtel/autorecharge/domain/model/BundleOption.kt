package com.amtel.autorecharge.domain.model

data class BundleOption(
    val amount: Double,
    val label: String,
    val plan: PlanType
)
