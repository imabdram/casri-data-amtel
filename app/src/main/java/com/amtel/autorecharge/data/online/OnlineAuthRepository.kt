package com.amtel.autorecharge.data.online

import android.content.Context
import android.os.Build
import com.amtel.autorecharge.BuildConfig
import com.amtel.autorecharge.data.local.SettingsDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import javax.inject.Singleton
import javax.inject.Inject

@Singleton
class OnlineAuthRepository @Inject constructor(
    private val sessionStore: OnlineSessionStore,
    private val settings: SettingsDataStore,
    @ApplicationContext private val context: Context
) {
    val isConfigured: Boolean get() = BuildConfig.ONLINE_API_BASE_URL.isNotBlank()

    suspend fun signIn(identifier: String, password: String): Result<OnlineSession> = withContext(Dispatchers.IO) {
        runCatching {
            check(isConfigured) { "Online sign-in is not configured in this app build." }
            val login = post(
                "/api/mobile/auth/login",
                JSONObject().put("identifier", identifier.trim()).put("password", password)
            )
            val session = OnlineSession(
                sessionCookies = login.getString("sessionCookies"),
                accountId = login.getString("accountId"),
                username = login.getString("username"),
                email = login.getString("email"),
                passwordChangeRequired = login.optBoolean("passwordChangeRequired", false)
            )
            if (session.passwordChangeRequired) {
                sessionStore.save(session)
                return@runCatching session
            }
            registerDevice(session)
        }
    }

    suspend fun changePassword(currentPassword: String, newPassword: String): Result<OnlineSession> = withContext(Dispatchers.IO) {
        runCatching {
            val session = checkNotNull(sessionStore.get()) { "Sign in again to change your password." }
            post("/api/mobile/auth/change-password", JSONObject()
                .put("currentPassword", currentPassword)
                .put("newPassword", newPassword), session.sessionCookies)
            registerDevice(session.copy(passwordChangeRequired = false))
        }
    }

    private suspend fun registerDevice(session: OnlineSession): OnlineSession {
            val amtelsendReady = settings.amtelSubscriptionId.first() >= 0
            val paymentSmsReady = settings.paymentSmsSubscriptionId.first() != SettingsDataStore.PAYMENT_SMS_NOT_ON_DEVICE
            val device = post(
                "/api/mobile/devices",
                JSONObject()
                    .put("installationId", sessionStore.installationId())
                    .put("displayName", "${Build.MANUFACTURER} ${Build.MODEL}".trim().take(100))
                    .put("appVersion", BuildConfig.VERSION_NAME)
                    .put("amtelSendReady", amtelsendReady)
                    .put("sahalSmsReady", paymentSmsReady)
                    .put("mycashSmsReady", paymentSmsReady)
                    .put("evcSmsReady", paymentSmsReady),
                session.sessionCookies
            )
            val registered = session.copy(deviceId = device.getString("deviceId"), passwordChangeRequired = false)
            sessionStore.save(registered)
            return registered
    }

    fun signOut() = sessionStore.clear()

    private fun post(path: String, body: JSONObject, sessionCookies: String? = null): JSONObject {
        val baseUrl = BuildConfig.ONLINE_API_BASE_URL.trimEnd('/')
        val connection = (URL("$baseUrl$path").openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 12_000
            readTimeout = 15_000
            doOutput = true
            setRequestProperty("Content-Type", "application/json")
            setRequestProperty("Accept", "application/json")
            sessionCookies?.let { setRequestProperty("Authorization", "Bearer $it") }
        }
        try {
            connection.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            val status = connection.responseCode
            val stream = if (status in 200..299) connection.inputStream else connection.errorStream
            val response = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            val json = runCatching { JSONObject(response) }.getOrElse { JSONObject() }
            if (status !in 200..299) error(json.optString("error", "Online request failed."))
            return json
        } finally {
            connection.disconnect()
        }
    }
}
