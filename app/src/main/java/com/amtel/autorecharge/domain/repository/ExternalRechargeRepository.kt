package com.amtel.autorecharge.domain.repository

import com.amtel.autorecharge.data.local.entity.ExternalRechargeEntity

interface ExternalRechargeRepository {
    suspend fun record(recharge: ExternalRechargeEntity): Long
    suspend fun findRecent(rechargeNumber: String, amount: Double, since: Long): ExternalRechargeEntity?
    suspend fun findRecentForNumber(rechargeNumber: String, since: Long): ExternalRechargeEntity?
    suspend fun findLatestByNumberAndAmount(rechargeNumber: String, amount: Double): ExternalRechargeEntity?
}
