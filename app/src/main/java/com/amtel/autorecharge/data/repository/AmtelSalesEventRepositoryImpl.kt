package com.amtel.autorecharge.data.repository

import com.amtel.autorecharge.data.local.dao.AmtelSalesEventDao
import com.amtel.autorecharge.data.local.entity.AmtelSalesEventEntity
import com.amtel.autorecharge.domain.repository.AmtelSalesEventRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AmtelSalesEventRepositoryImpl @Inject constructor(
    private val dao: AmtelSalesEventDao
) : AmtelSalesEventRepository {
    override suspend fun record(event: AmtelSalesEventEntity): Long = withContext(Dispatchers.IO) {
        dao.insert(event)
    }

    override fun observeTodaySales(startOfDay: Long): Flow<Double> = dao.observeTodaySales(startOfDay)
}
