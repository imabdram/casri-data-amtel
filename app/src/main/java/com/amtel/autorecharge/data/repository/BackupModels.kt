package com.amtel.autorecharge.data.repository

import com.amtel.autorecharge.domain.model.PlanType
import kotlinx.serialization.Serializable

@Serializable
internal data class BackupCustomer(
    val name: String,
    val payingNumber: String,
    val payingNumber2: String? = null,
    val rechargeNumber: String,
    val plan: PlanType,
    val isEnabled: Boolean = true,
    val createdAt: Long = System.currentTimeMillis(),
    val syncId: String? = null,
    val entityVersion: Int = 1,
    val updatedAt: Long = 0,
    val deletedAt: Long? = null,
    val debtAmount: Double = 0.0
)

@Serializable
internal data class BackupIgnoredNumber(
    val normalizedNumber: String,
    val senderName: String,
    val ignoredAt: Long = System.currentTimeMillis()
)

@Serializable
internal data class BackupData(
    val version: Int,
    val appVersion: String,
    val exportedAt: Long,
    val customers: List<BackupCustomer>,
    val ignoredNumbers: List<BackupIgnoredNumber>
)
