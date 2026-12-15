package com.amtel.autorecharge.di

import android.content.Context
import androidx.room.Room
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.amtel.autorecharge.data.local.AppDatabase
import com.amtel.autorecharge.data.local.entity.CustomerSyncOutboxEntity
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton
import org.json.JSONObject
import java.util.UUID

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
            .addMigrations(*AppDatabase.ALL_MIGRATIONS, MIGRATION_6_7)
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

    val MIGRATION_6_7 = object : Migration(6, 7) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE `customers` ADD COLUMN `syncId` TEXT NOT NULL DEFAULT ''")
            db.execSQL("ALTER TABLE `customers` ADD COLUMN `entityVersion` INTEGER NOT NULL DEFAULT 1")
            db.execSQL("ALTER TABLE `customers` ADD COLUMN `updatedAt` INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE `customers` ADD COLUMN `deletedAt` INTEGER")
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `customer_sync_outbox` (
                    `eventId` TEXT NOT NULL,
                    `entityId` TEXT NOT NULL,
                    `operation` TEXT NOT NULL,
                    `entityVersion` INTEGER NOT NULL,
                    `payload` TEXT,
                    `status` TEXT NOT NULL,
                    `attempts` INTEGER NOT NULL,
                    `nextAttemptAt` INTEGER NOT NULL,
                    `createdAt` INTEGER NOT NULL,
                    PRIMARY KEY(`eventId`)
                )
                """.trimIndent()
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_customer_sync_outbox_entityId_createdAt` ON `customer_sync_outbox` (`entityId`, `createdAt`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_customer_sync_outbox_status_nextAttemptAt` ON `customer_sync_outbox` (`status`, `nextAttemptAt`)")
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `customer_sync_state` (
                    `id` INTEGER NOT NULL,
                    `accountId` TEXT NOT NULL,
                    `deviceId` TEXT NOT NULL,
                    `cursor` INTEGER NOT NULL,
                    `lastSuccessfulSyncAt` INTEGER,
                    PRIMARY KEY(`id`)
                )
                """.trimIndent()
            )

            db.query("SELECT id, name, payingNumber, payingNumber2, rechargeNumber, plan, isEnabled, createdAt FROM customers").use { cursor ->
                while (cursor.moveToNext()) {
                    val localId = cursor.getLong(0)
                    val syncId = UUID.randomUUID().toString()
                    val createdAt = cursor.getLong(7)
                    val version = 1
                    val payload = JSONObject()
                        .put("name", cursor.getString(1))
                        .put("payingNumber", cursor.getString(2))
                        .put("payingNumber2", if (cursor.isNull(3)) JSONObject.NULL else cursor.getString(3))
                        .put("rechargeNumber", cursor.getString(4))
                        .put("plan", cursor.getString(5))
                        .put("isEnabled", cursor.getInt(6) != 0)
                        .put("createdAt", createdAt)
                    db.execSQL(
                        "UPDATE customers SET syncId = ?, entityVersion = ?, updatedAt = ? WHERE id = ?",
                        arrayOf(syncId, version, createdAt, localId)
                    )
                    db.execSQL(
                        """
                        INSERT OR IGNORE INTO customer_sync_outbox
                        (eventId, entityId, operation, entityVersion, payload, status, attempts, nextAttemptAt, createdAt)
                        VALUES (?, ?, 'upsert', ?, ?, ?, 0, 0, ?)
                        """.trimIndent(),
                        arrayOf(UUID.randomUUID().toString(), syncId, version, payload.toString(), CustomerSyncOutboxEntity.PENDING, createdAt)
                    )
                }
            }
            db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_customers_syncId` ON `customers` (`syncId`)")
        }
    }
}
