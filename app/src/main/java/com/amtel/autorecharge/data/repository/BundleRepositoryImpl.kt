package com.amtel.autorecharge.data.repository

import com.amtel.autorecharge.data.local.dao.BundleDao
import com.amtel.autorecharge.data.local.entity.BundleEntity
import com.amtel.autorecharge.domain.model.BundleDefaults
import com.amtel.autorecharge.domain.model.PlanType
import com.amtel.autorecharge.domain.repository.BundleRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class BundleRepositoryImpl @Inject constructor(
    private val bundleDao: BundleDao
) : BundleRepository {

    override fun getAll(): Flow<List<BundleEntity>> = bundleDao.getAll()

    override fun getForPlan(plan: PlanType): Flow<List<BundleEntity>> = bundleDao.getForPlan(plan)

    override suspend fun isValidAmount(plan: PlanType, amount: Double): Boolean =
        withContext(Dispatchers.IO) {
            bundleDao.isValidAmount(plan, amount) > 0
        }

    override suspend fun update(bundle: BundleEntity) = withContext(Dispatchers.IO) {
        bundleDao.update(bundle)
    }

    override suspend fun delete(bundle: BundleEntity) = withContext(Dispatchers.IO) {
        bundleDao.delete(bundle)
    }

    override suspend fun seedDefaultsIfEmpty() = withContext(Dispatchers.IO) {
        if (bundleDao.count() == 0) {
            bundleDao.insertAll(
                BundleDefaults.all.map {
                    BundleEntity(plan = it.plan, amount = it.amount, label = it.label)
                }
            )
        }
    }
}
