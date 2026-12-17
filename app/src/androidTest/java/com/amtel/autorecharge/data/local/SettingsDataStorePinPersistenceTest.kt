package com.amtel.autorecharge.data.local

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * Verifies the existing encrypted DataStore path used by onboarding and Settings.
 *
 * Device-only. The previous PIN is restored in a finally block; the raw preference bytes must
 * never contain the PIN in plain text.
 */
@RunWith(AndroidJUnit4::class)
class SettingsDataStorePinPersistenceTest {

    @Test
    fun pinIsEncryptedAtRestAndReadableThroughTheStore() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = SettingsDataStore(context)
        val original = store.amtelPin.first()
        val testPin = "918273"
        try {
            store.setAmtelPin(testPin)

            assertEquals(testPin, store.amtelPin.first())

            val file = File(context.filesDir, "datastore/casri_data_amtel_settings.preferences_pb")
            assertTrue(file.exists())
            assertFalse(file.readText(Charsets.ISO_8859_1).contains(testPin))
        } finally {
            store.setAmtelPin(original)
        }
    }
}
