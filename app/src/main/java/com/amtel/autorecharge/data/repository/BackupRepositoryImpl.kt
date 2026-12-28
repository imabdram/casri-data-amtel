package com.amtel.autorecharge.data.repository

import android.content.Context
import android.net.Uri
import androidx.room.withTransaction
import com.amtel.autorecharge.BuildConfig
import com.amtel.autorecharge.data.local.AppDatabase
import com.amtel.autorecharge.data.local.dao.IgnoredNumberDao
import com.amtel.autorecharge.data.local.entity.CustomerEntity
import com.amtel.autorecharge.data.local.entity.IgnoredNumberEntity
import com.amtel.autorecharge.domain.repository.BackupRepository
import com.amtel.autorecharge.domain.repository.CustomerRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class BackupRepositoryImpl @Inject constructor(
    @ApplicationContext private val context: Context,
    private val database: AppDatabase,
    private val customerRepository: CustomerRepository,
    private val ignoredNumberRepository: com.amtel.autorecharge.domain.repository.IgnoredNumberRepository,
    private val ignoredNumberDao: IgnoredNumberDao
) : BackupRepository {

    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        isLenient = true
    }

    override suspend fun export(uri: Uri): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val customers = customerRepository.getAllIncludingDeleted().map {
                BackupCustomer(
                    name = it.name,
                    payingNumber = it.payingNumber,
                    payingNumber2 = it.payingNumber2,
                    rechargeNumber = it.rechargeNumber,
                    plan = it.plan,
                    isEnabled = it.isEnabled,
                    createdAt = it.createdAt,
                    syncId = it.syncId,
                    entityVersion = it.entityVersion,
                    updatedAt = it.updatedAt,
                    deletedAt = it.deletedAt,
                    debtAmount = it.debtAmount
                )
            }
            val ignored = ignoredNumberDao.getAll().first().map {
                BackupIgnoredNumber(
                    normalizedNumber = it.normalizedNumber,
                    senderName = it.senderName,
                    ignoredAt = it.ignoredAt
                )
            }
            val data = BackupData(
                version = CURRENT_BACKUP_VERSION,
                appVersion = BuildConfig.VERSION_NAME,
                exportedAt = System.currentTimeMillis(),
                customers = customers,
                ignoredNumbers = ignored
            )
            context.contentResolver.openOutputStream(uri, "w")?.use { stream ->
                stream.write(json.encodeToString(BackupData.serializer(), data).toByteArray())
            } ?: throw IllegalStateException("Could not open output stream")
            customers.size + ignored.size
        }
    }

    override suspend fun import(uri: Uri): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val text = context.contentResolver.openInputStream(uri)?.use {
                it.readBytes().decodeToString()
            } ?: throw IllegalStateException("Could not open input stream")
            importFromJson(text)
        }
    }

    /**
     * Imports a backup payload. A customer whose paying or recharge number already belongs to an
     * existing customer is skipped so an import can never create a duplicate customer.
     * Public for regression tests.
     */
    suspend fun importFromJson(text: String): Int {
        val data = json.decodeFromString(BackupData.serializer(), text)
        if (data.version > CURRENT_BACKUP_VERSION) {
            throw IllegalStateException("Backup version ${data.version} is not supported")
        }

        // One transaction: a failure or cancellation restores nothing and enqueues no sync events.
        return database.withTransaction {
            var count = 0
            data.customers.forEach { customer ->
                if (!hasExistingNumber(customer) &&
                    (customer.syncId.isNullOrBlank() || customerRepository.findBySyncId(customer.syncId) == null)
                ) {
                    customerRepository.save(
                        CustomerEntity(
                            id = 0,
                            name = customer.name,
                            payingNumber = customer.payingNumber,
                            payingNumber2 = customer.payingNumber2,
                            rechargeNumber = customer.rechargeNumber,
                            plan = customer.plan,
                            isEnabled = customer.isEnabled,
                            createdAt = customer.createdAt,
                            syncId = customer.syncId?.let(::validSyncId)
                                ?: java.util.UUID.randomUUID().toString(),
                            entityVersion = customer.entityVersion.coerceAtLeast(1),
                            updatedAt = customer.updatedAt,
                            deletedAt = customer.deletedAt,
                            debtAmount = customer.debtAmount.coerceAtLeast(0.0)
                        )
                    )
                    count++
                }
            }
            data.ignoredNumbers.forEach { ignored ->
                // Re-importing an existing ignored number would bump its version and queue another sync event.
                if (ignoredNumberDao.getByNumber(ignored.normalizedNumber) != null) return@forEach
                ignoredNumberRepository.insert(
                    IgnoredNumberEntity(
                        normalizedNumber = ignored.normalizedNumber,
                        senderName = ignored.senderName,
                        ignoredAt = ignored.ignoredAt
                    )
                )
                count++
            }
            count
        }
    }

    private suspend fun hasExistingNumber(customer: BackupCustomer): Boolean {
        val numbers = listOfNotNull(
            customer.payingNumber.takeIf { it.isNotBlank() },
            customer.payingNumber2?.takeIf { it.isNotBlank() },
            customer.rechargeNumber.takeIf { it.isNotBlank() }
        )
        return numbers.any { customerRepository.findByAnyNumberExcept(it, 0L) != null }
    }

    private fun validSyncId(value: String): String? =
        runCatching { java.util.UUID.fromString(value).toString() }
            .getOrNull()
            ?.takeIf { it.equals(value, ignoreCase = true) }

    companion object {
        private const val CURRENT_BACKUP_VERSION = 2
    }
}
