package com.amtel.autorecharge.data.repository

import com.amtel.autorecharge.data.local.dao.ExternalRechargeDao
import com.amtel.autorecharge.data.local.entity.ExternalRechargeEntity
import com.amtel.autorecharge.domain.repository.ExternalRechargeRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ExternalRechargeRepositoryImpl @Inject constructor(
    private val dao: ExternalRechargeDao
) : ExternalRechargeRepository {

    override suspend fun record(recharge: ExternalRechargeEntity): Long = withContext(Dispatchers.IO) {
        dao.insert(recharge)
    }

    override suspend fun findRecent(
        rechargeNumber: String,
        amount: Double,
        since: Long
    ): ExternalRechargeEntity? = withContext(Dispatchers.IO) {
        dao.findRecent(rechargeNumber, amount, since)
    }

    override suspend fun findRecentForNumber(rechargeNumber: String, since: Long): ExternalRechargeEntity? =
        withContext(Dispatchers.IO) { dao.findRecentForNumber(rechargeNumber, since) }

    override suspend fun findLatestByNumberAndAmount(rechargeNumber: String, amount: Double): ExternalRechargeEntity? =
        withContext(Dispatchers.IO) { dao.findLatestByNumberAndAmount(rechargeNumber, amount) }
}
