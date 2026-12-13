package com.amtel.autorecharge.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.amtel.autorecharge.data.local.dao.CustomerDao
import com.amtel.autorecharge.data.local.dao.IgnoredNumberDao
import com.amtel.autorecharge.data.local.dao.TransactionDao
import com.amtel.autorecharge.data.local.dao.UnknownPaymentDao
import com.amtel.autorecharge.data.local.entity.CustomerEntity
import com.amtel.autorecharge.data.local.entity.IgnoredNumberEntity
import com.amtel.autorecharge.data.local.entity.TransactionEntity
import com.amtel.autorecharge.data.local.entity.UnknownPaymentEntity

@Database(
    entities = [
        CustomerEntity::class,
        TransactionEntity::class,
        UnknownPaymentEntity::class,
        IgnoredNumberEntity::class
    ],
    version = 1,
    exportSchema = true
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun customerDao(): CustomerDao
    abstract fun transactionDao(): TransactionDao
    abstract fun unknownPaymentDao(): UnknownPaymentDao
    abstract fun ignoredNumberDao(): IgnoredNumberDao
}
