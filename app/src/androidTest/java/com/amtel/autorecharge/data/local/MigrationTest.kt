package com.amtel.autorecharge.data.local

import androidx.room.Room
import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertNotNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.IOException

/**
 * Instrumented migration test scaffold.
 *
 * The database is currently at version 1 with no migrations. When schema
 * changes land, add a `Migration` in `DatabaseModule` and extend this test
 * with `helper.createDatabase(TEST_DB, 1)` → `runMigrationsAndValidate(...)`.
 *
 * Requires an emulator or device: `./gradlew connectedDebugAndroidTest`.
 */
@RunWith(AndroidJUnit4::class)
class MigrationTest {

    private val TEST_DB = "migration-test"

    @get:Rule
    val helper: MigrationTestHelper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        AppDatabase::class.java,
        emptyList(),
        FrameworkSQLiteOpenHelperFactory()
    )

    @Test
    @Throws(IOException::class)
    fun databaseBuildsAtLatestVersion() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val db = Room.databaseBuilder(context, AppDatabase::class.java, TEST_DB).build()
        assertNotNull(db.openHelper.readableDatabase)
        db.close()
        context.deleteDatabase(TEST_DB)
    }
}
