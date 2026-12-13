package com.amtel.autorecharge.domain.repository

import com.amtel.autorecharge.data.local.entity.BundleEntity
import com.amtel.autorecharge.domain.model.PlanType
import kotlinx.coroutines.flow.Flow

interface BundleRepository {
    fun getAll(): Flow<List<BundleEntity>>
    fun getForPlan(plan: PlanType): Flow<List<BundleEntity>>
    suspend fun isValidAmount(plan: PlanType, amount: Double): Boolean
    suspend fun update(bundle: BundleEntity)
    suspend fun delete(bundle: BundleEntity)
    suspend fun seedDefaultsIfEmpty()
}
