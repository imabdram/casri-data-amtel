package com.amtel.autorecharge.data.repository

import androidx.room.withTransaction
import com.amtel.autorecharge.data.local.AppDatabase
import com.amtel.autorecharge.data.local.entity.CustomerSyncStateEntity

internal class CustomerAccountSwitchCleaner(
    private val database: AppDatabase
) {
    suspend fun clearForAccountSwitch(accountId: String, deviceId: String) {
        database.withTransaction {
            check(database.transactionDao().countPendingRechargeWork() == 0) {
                "Wait for queued, sending, or awaiting-confirmation recharges to finish before switching accounts."
            }
            database.customerDao().deleteAll()
            database.customerSyncOutboxDao().deleteAll()
            database.transactionDao().deleteAll()
            database.unknownPaymentDao().deleteAll()
            database.paymentFingerprintClaimDao().deleteAll()
            database.ignoredNumberDao().deleteAll()
            database.externalRechargeDao().deleteAll()
            database.amtelSalesEventDao().deleteAll()
            database.debtEventDao().deleteAll()
            database.walletBalanceDao().deleteAll()
            database.customerSyncStateDao().save(
                CustomerSyncStateEntity(
                    accountId = accountId,
                    deviceId = deviceId
                )
            )
        }
    }
}
