package com.amtel.autorecharge.data.repository

import androidx.room.withTransaction
import com.amtel.autorecharge.data.local.AppDatabase
import com.amtel.autorecharge.data.local.dao.WalletBalanceDao
import com.amtel.autorecharge.data.local.entity.WalletBalanceEntity
import com.amtel.autorecharge.domain.model.ParsedSms
import com.amtel.autorecharge.domain.model.WalletBalance
import com.amtel.autorecharge.domain.model.WalletType
import com.amtel.autorecharge.domain.parser.WalletBalanceClassifier
import com.amtel.autorecharge.domain.repository.WalletBalanceRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class WalletBalanceRepositoryImpl @Inject constructor(
    private val database: AppDatabase,
    private val dao: WalletBalanceDao
) : WalletBalanceRepository {

    override fun observeAll(): Flow<List<WalletBalance>> = dao.observeAll().map { rows ->
        rows.mapNotNull { row ->
            val wallet = WalletType.entries.find { it.name == row.wallet } ?: return@mapNotNull null
            WalletBalance(
                wallet = wallet,
                balance = row.balance,
                currency = row.currency,
                updatedAt = row.updatedAt,
                source = row.source
            )
        }
    }

    override suspend fun recordFromPayment(payment: ParsedSms.Payment): Boolean =
        withContext(Dispatchers.IO) {
            val update = WalletBalanceClassifier.classify(payment) ?: return@withContext false
            val updatedAt = payment.providerEventTimestamp ?: payment.timestamp
            database.withTransaction {
                val existing = dao.get(update.wallet.name)
                if (existing != null && existing.updatedAt > updatedAt) return@withTransaction false
                dao.upsert(
                    WalletBalanceEntity(
                        wallet = update.wallet.name,
                        balance = update.balance,
                        currency = update.currency,
                        updatedAt = updatedAt,
                        source = WalletBalance.SOURCE_SMS
                    )
                )
                true
            }
        }
}
