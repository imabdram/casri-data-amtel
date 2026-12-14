package com.amtel.autorecharge.domain.repository

import com.amtel.autorecharge.data.local.entity.AmtelSalesEventEntity
import kotlinx.coroutines.flow.Flow

interface AmtelSalesEventRepository {
    suspend fun record(event: AmtelSalesEventEntity): Long
    fun observeTodaySales(startOfDay: Long): Flow<Double>
}
