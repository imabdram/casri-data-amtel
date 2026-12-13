package com.amtel.autorecharge.data.repository

import com.amtel.autorecharge.data.local.dao.IgnoredNumberDao
import com.amtel.autorecharge.data.local.entity.IgnoredNumberEntity
import com.amtel.autorecharge.domain.repository.IgnoredNumberRepository
import com.amtel.autorecharge.domain.ussd.PhoneNormalizer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class IgnoredNumberRepositoryImpl @Inject constructor(
    private val ignoredNumberDao: IgnoredNumberDao
) : IgnoredNumberRepository {

    override fun getAll(): Flow<List<IgnoredNumberEntity>> = ignoredNumberDao.getAll()

    override suspend fun getByNumber(number: String): IgnoredNumberEntity? =
        withContext(Dispatchers.IO) {
            ignoredNumberDao.getByNumber(number)
        }

    override suspend fun insert(entity: IgnoredNumberEntity) = withContext(Dispatchers.IO) {
        ignoredNumberDao.insert(
            entity.copy(normalizedNumber = PhoneNormalizer.normalize(entity.normalizedNumber))
        )
    }

    override suspend fun delete(entity: IgnoredNumberEntity) = withContext(Dispatchers.IO) {
        ignoredNumberDao.delete(entity)
    }
}
