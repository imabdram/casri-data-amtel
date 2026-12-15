package com.amtel.autorecharge.data.online

import android.os.Build
import com.amtel.autorecharge.BuildConfig
import com.amtel.autorecharge.data.local.SettingsDataStore
import com.amtel.autorecharge.data.local.AmtelSimReadiness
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
    private val settings: SettingsDataStore
) {
    val isConfigured: Boolean get() =
        OnlineApiConfiguration.missingUrlMessage(BuildConfig.ONLINE_API_BASE_URL) == null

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
            session
        }
    }

    suspend fun prepareSession(session: OnlineSession): Result<OnlineSession> = withContext(Dispatchers.IO) {
        runCatching {
            if (session.passwordChangeRequired) session else registerDevice(session)
        }
    }

    suspend fun saveSession(session: OnlineSession) = withContext(Dispatchers.IO) {
        sessionStore.save(session)
    }

    suspend fun changePassword(currentPassword: String, newPassword: String): Result<OnlineSession> = withContext(Dispatchers.IO) {
        runCatching {
            val session = checkNotNull(sessionStore.get()) { "Sign in again to change your password." }
            post("/api/mobile/auth/change-password", JSONObject()
                .put("currentPassword", currentPassword)
                .put("newPassword", newPassword), session.sessionCookies)
            registerDevice(session.copy(passwordChangeRequired = false)).also(sessionStore::save)
        }
    }

    private suspend fun registerDevice(session: OnlineSession): OnlineSession {
        val amtelSendReady = AmtelSimReadiness.isReady(
            settings.amtelSubscriptionId.first(),
            settings.amtelSimNotOnDevice.first()
        )
        val paymentSmsReady =
            settings.paymentSmsSubscriptionId.first() != SettingsDataStore.PAYMENT_SMS_NOT_ON_DEVICE
        val device = post(
            "/api/mobile/devices",
            JSONObject()
                .put("installationId", sessionStore.installationId())
                .put("displayName", "${Build.MANUFACTURER} ${Build.MODEL}".trim().take(100))
                .put("appVersion", BuildConfig.VERSION_NAME)
                .put("amtelSendReady", amtelSendReady)
                .put("sahalSmsReady", paymentSmsReady)
                .put("mycashSmsReady", paymentSmsReady)
                .put("evcSmsReady", paymentSmsReady),
            session.sessionCookies
        )
        return session.copy(deviceId = device.getString("deviceId"), passwordChangeRequired = false)
    }

    fun signOut() = sessionStore.clear()

    private fun post(path: String, body: JSONObject, sessionCookies: String? = null): JSONObject {
        check(isConfigured) { OnlineApiConfiguration.MISSING_URL_MESSAGE }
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
