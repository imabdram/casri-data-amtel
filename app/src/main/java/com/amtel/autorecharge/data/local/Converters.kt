package com.amtel.autorecharge.data.local

import androidx.room.TypeConverter
import com.amtel.autorecharge.domain.model.PlanType
import com.amtel.autorecharge.domain.model.TransactionStatus

class Converters {

    @TypeConverter
    fun fromPlanType(value: PlanType?): String? = value?.name

    @TypeConverter
    fun toPlanType(value: String?): PlanType? = value?.let { PlanType.valueOf(it) }

    @TypeConverter
    fun fromTransactionStatus(value: TransactionStatus?): String? = value?.name

    @TypeConverter
    fun toTransactionStatus(value: String?): TransactionStatus? = value?.let { TransactionStatus.valueOf(it) }
}
