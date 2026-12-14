package com.amtel.autorecharge.data.repository

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.amtel.autorecharge.data.local.AppDatabase
import com.amtel.autorecharge.data.local.entity.CustomerEntity
import com.amtel.autorecharge.domain.model.PlanType
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class BackupRepositoryImplTest {

    private lateinit var db: AppDatabase
    private lateinit var repository: BackupRepositoryImpl

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        repository = BackupRepositoryImpl(context, db.customerDao(), db.ignoredNumberDao())
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun importSkipsCustomerWhoseNumberAlreadyExists() = runBlocking {
        db.customerDao().insert(
            CustomerEntity(
                name = "Amina",
                payingNumber = "612345678",
                rechargeNumber = "717654321",
                plan = PlanType.BULAAL
            )
        )

        val imported = repository.importFromJson(
            """
            {
              "version": 1,
              "appVersion": "1.0.0",
              "exportedAt": 0,
              "customers": [
                {"name":"Amina","payingNumber":"612345678","payingNumber2":null,"rechargeNumber":"717654321","plan":"BULAAL","isEnabled":true,"createdAt":0}
              ],
              "ignoredNumbers": []
            }
            """.trimIndent()
        )

        assertEquals(0, imported)
        assertEquals(1, db.customerDao().count())
    }

    @Test
    fun importSkipsCustomerWhoseRechargeNumberAlreadyExists() = runBlocking {
        db.customerDao().insert(
            CustomerEntity(
                name = "Existing",
                payingNumber = "111111111",
                rechargeNumber = "717654321",
                plan = PlanType.BULAAL
            )
        )

        val imported = repository.importFromJson(
            """
            {
              "version": 1,
              "appVersion": "1.0.0",
              "exportedAt": 0,
              "customers": [
                {"name":"Amina","payingNumber":"612345678","rechargeNumber":"717654321","plan":"BULAAL"}
              ],
              "ignoredNumbers": []
            }
            """.trimIndent()
        )

        assertEquals(0, imported)
        assertEquals(1, db.customerDao().count())
    }

    @Test
    fun importAddsCustomerWithNewNumbers() = runBlocking {
        db.customerDao().insert(
            CustomerEntity(
                name = "Existing",
                payingNumber = "111111111",
                rechargeNumber = "222222222",
                plan = PlanType.BULAAL
            )
        )

        val imported = repository.importFromJson(
            """
            {
              "version": 1,
              "appVersion": "1.0.0",
              "exportedAt": 0,
              "customers": [
                {"name":"New","payingNumber":"612345678","rechargeNumber":"717654321","plan":"BULAAL"}
              ],
              "ignoredNumbers": []
            }
            """.trimIndent()
        )

        assertEquals(1, imported)
        assertEquals(2, db.customerDao().count())
    }
}
