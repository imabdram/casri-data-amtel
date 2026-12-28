package com.amtel.autorecharge.di

import com.amtel.autorecharge.data.repository.BackupRepositoryImpl
import com.amtel.autorecharge.data.repository.AmtelSalesEventRepositoryImpl
import com.amtel.autorecharge.data.repository.BundleRepositoryImpl
import com.amtel.autorecharge.data.repository.ExternalRechargeRepositoryImpl
import com.amtel.autorecharge.data.repository.CustomerRepositoryImpl
import com.amtel.autorecharge.data.repository.IgnoredNumberRepositoryImpl
import com.amtel.autorecharge.data.repository.TransactionRepositoryImpl
import com.amtel.autorecharge.data.repository.UnknownPaymentRepositoryImpl
import com.amtel.autorecharge.data.repository.WalletBalanceRepositoryImpl
import com.amtel.autorecharge.data.repository.DebtRepositoryImpl
import com.amtel.autorecharge.domain.repository.BackupRepository
import com.amtel.autorecharge.domain.repository.AmtelSalesEventRepository
import com.amtel.autorecharge.domain.repository.BundleRepository
import com.amtel.autorecharge.domain.repository.DebtRepository
import com.amtel.autorecharge.domain.repository.ExternalRechargeRepository
import com.amtel.autorecharge.domain.repository.CustomerRepository
import com.amtel.autorecharge.domain.repository.IgnoredNumberRepository
import com.amtel.autorecharge.domain.repository.TransactionRepository
import com.amtel.autorecharge.domain.repository.UnknownPaymentRepository
import com.amtel.autorecharge.domain.repository.WalletBalanceRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {

    @Binds
    @Singleton
    abstract fun bindCustomerRepository(impl: CustomerRepositoryImpl): CustomerRepository

    @Binds
    @Singleton
    abstract fun bindTransactionRepository(impl: TransactionRepositoryImpl): TransactionRepository

    @Binds
    @Singleton
    abstract fun bindUnknownPaymentRepository(impl: UnknownPaymentRepositoryImpl): UnknownPaymentRepository

    @Binds
    @Singleton
    abstract fun bindIgnoredNumberRepository(impl: IgnoredNumberRepositoryImpl): IgnoredNumberRepository

    @Binds
    @Singleton
    abstract fun bindBackupRepository(impl: BackupRepositoryImpl): BackupRepository

    @Binds
    @Singleton
    abstract fun bindBundleRepository(impl: BundleRepositoryImpl): BundleRepository

    @Binds
    @Singleton
    abstract fun bindExternalRechargeRepository(impl: ExternalRechargeRepositoryImpl): ExternalRechargeRepository

    @Binds
    @Singleton
    abstract fun bindAmtelSalesEventRepository(impl: AmtelSalesEventRepositoryImpl): AmtelSalesEventRepository

    @Binds
    @Singleton
    abstract fun bindWalletBalanceRepository(impl: WalletBalanceRepositoryImpl): WalletBalanceRepository

    @Binds
    @Singleton
    abstract fun bindDebtRepository(impl: DebtRepositoryImpl): DebtRepository
}
