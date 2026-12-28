package com.amtel.autorecharge.di

import android.content.Context
import androidx.room.Room
import com.amtel.autorecharge.data.local.AppDatabase
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): AppDatabase {
        return Room.databaseBuilder(
            context,
            AppDatabase::class.java,
            "casri_data_amtel.db"
        )
            .addMigrations(*AppDatabase.ALL_MIGRATIONS)
            .build()
    }

    @Provides
    fun provideBundleDao(database: AppDatabase) = database.bundleDao()

    @Provides
    fun provideExternalRechargeDao(database: AppDatabase) = database.externalRechargeDao()

    @Provides
    fun provideAmtelSalesEventDao(database: AppDatabase) = database.amtelSalesEventDao()

    @Provides
    fun provideCustomerDao(database: AppDatabase) = database.customerDao()

    @Provides
    fun provideCustomerSyncOutboxDao(database: AppDatabase) = database.customerSyncOutboxDao()

    @Provides
    fun provideCustomerSyncStateDao(database: AppDatabase) = database.customerSyncStateDao()

    @Provides
    fun provideTransactionDao(database: AppDatabase) = database.transactionDao()

    @Provides
    fun provideUnknownPaymentDao(database: AppDatabase) = database.unknownPaymentDao()

    @Provides
    fun provideIgnoredNumberDao(database: AppDatabase) = database.ignoredNumberDao()

    @Provides
    fun provideWalletBalanceDao(database: AppDatabase) = database.walletBalanceDao()

    @Provides
    fun provideDebtEventDao(database: AppDatabase) = database.debtEventDao()

}
