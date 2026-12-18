package com.amtel.autorecharge.data.online

import android.os.Build
import com.amtel.autorecharge.BuildConfig
import com.amtel.autorecharge.data.local.SettingsDataStore
import com.amtel.autorecharge.data.local.AmtelSimReadiness
import com.amtel.autorecharge.domain.automation.OnlineSessionClearer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.time.Instant
import javax.inject.Singleton
import javax.inject.Inject

/** A device registered to the signed-in operator account. */
data class OnlineDevice(
    val id: String,
    val displayName: String,
    val appVersion: String,
    val amtelSendReady: Boolean,
    val sahalSmsReady: Boolean,
    val mycashSmsReady: Boolean,
    val evcSmsReady: Boolean,
    val lastSeenAt: Long?,
    val createdAt: Long?
)

data class OnlineDeviceList(
    val devices: List<OnlineDevice>
)

/** A pending phone-to-phone recharge request. Financial details stay on the phones. */
data class RemoteRechargeRequest(
    val id: String,
    val transactionSyncId: String,
    val requestedByDeviceId: String,
    val targetDeviceId: String,
    val expectedUpdatedAt: Long,
    val status: String,
    val message: String?,
    val expiresAt: Long?
)

@Singleton
class OnlineAuthRepository @Inject constructor(
    private val sessionStore: OnlineSessionStore,
    private val settings: SettingsDataStore
) : OnlineSessionClearer {
    val isConfigured: Boolean get() =
        OnlineApiConfiguration.missingUrlMessage(BuildConfig.ONLINE_API_BASE_URL) == null

    /** This phone's registered device ID, or null/blank before registration. */
    val currentDeviceId: String? get() = sessionStore.get()?.deviceId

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
                passwordChangeRequired = login.optBoolean("passwordChangeRequired", false),
                fullName = login.optString("fullName", "")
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

    /** Loads the active devices registered to the signed-in account from the server. */
    suspend fun listDevices(): Result<OnlineDeviceList> = withContext(Dispatchers.IO) {
        runCatching {
            val session = checkNotNull(sessionStore.get()) { "Sign in to manage account devices." }
            check(session.deviceId.isNotBlank()) { "Register this phone before managing devices." }
            val response = request("GET", "/api/mobile/devices", null, session.sessionCookies)
            val array = response.getJSONArray("devices")
            val devices = buildList(array.length()) {
                for (index in 0 until array.length()) {
                    val device = array.getJSONObject(index)
                    add(
                        OnlineDevice(
                            id = device.getString("id"),
                            displayName = device.optString("displayName", "Android device"),
                            appVersion = device.optString("appVersion", "unknown"),
                            amtelSendReady = device.optBoolean("amtelSendReady", false),
                            sahalSmsReady = device.optBoolean("sahalSmsReady", false),
                            mycashSmsReady = device.optBoolean("mycashSmsReady", false),
                            evcSmsReady = device.optBoolean("evcSmsReady", false),
                            lastSeenAt = device.optTimestamp("lastSeenAt"),
                            createdAt = device.optTimestamp("createdAt")
                        )
                    )
                }
            }
            OnlineDeviceList(devices = devices)
        }
    }

    /** Asks another registered phone to retry this transaction. The other phone validates it. */
    suspend fun requestRemoteRecharge(
        targetDeviceId: String,
        transactionSyncId: String,
        expectedUpdatedAt: Long,
        idempotencyKey: String
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val session = checkNotNull(sessionStore.get()) { "Sign in to send a recharge to another phone." }
            check(session.deviceId.isNotBlank()) { "Register this phone before sending a recharge." }
            val response = post(
                "/api/mobile/recharge-requests",
                JSONObject()
                    .put("deviceId", session.deviceId)
                    .put("targetDeviceId", targetDeviceId)
                    .put("transactionSyncId", transactionSyncId)
                    .put("expectedUpdatedAt", expectedUpdatedAt)
                    .put("idempotencyKey", idempotencyKey),
                session.sessionCookies
            )
            response.optString("requestId").ifBlank { error("The server did not return a request ID.") }
        }
    }

    /** Reads one request's current status; works from the source or the target phone. */
    suspend fun remoteRechargeStatus(requestId: String): Result<RemoteRechargeRequest?> = withContext(Dispatchers.IO) {
        runCatching {
            val session = checkNotNull(sessionStore.get()) { "Sign in to check this request." }
            check(session.deviceId.isNotBlank()) { "Register this phone first." }
            val response = request(
                "GET",
                "/api/mobile/recharge-requests?deviceId=${session.deviceId}&requestId=$requestId",
                null,
                session.sessionCookies
            )
            response.optJSONArray("requests")
                ?.takeIf { it.length() > 0 }
                ?.getJSONObject(0)
                ?.toRemoteRechargeRequest()
        }
    }

    /** Cancels a still-pending request from the phone that created it. */
    suspend fun cancelRemoteRecharge(requestId: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val session = checkNotNull(sessionStore.get()) { "Sign in to cancel this request." }
            request(
                "PUT",
                "/api/mobile/recharge-requests",
                JSONObject()
                    .put("deviceId", session.deviceId)
                    .put("requestId", requestId)
                    .put("action", "cancel"),
                session.sessionCookies
            )
        }.map { }
    }

    /** Lists recharge requests waiting for this phone. */
    suspend fun pendingRemoteRecharges(): Result<List<RemoteRechargeRequest>> = withContext(Dispatchers.IO) {
        runCatching {
            val session = checkNotNull(sessionStore.get()) { "Sign in to receive remote recharges." }
            check(session.deviceId.isNotBlank()) { "Register this phone first." }
            val response = request(
                "GET",
                "/api/mobile/recharge-requests?deviceId=${session.deviceId}",
                null,
                session.sessionCookies
            )
            val array = response.optJSONArray("requests") ?: org.json.JSONArray()
            buildList(array.length()) {
                for (index in 0 until array.length()) {
                    add(array.getJSONObject(index).toRemoteRechargeRequest())
                }
            }
        }
    }

    /** Atomically takes ownership of one request so two phones cannot both execute it. */
    suspend fun claimRemoteRecharge(requestId: String): Result<RemoteRechargeRequest> = withContext(Dispatchers.IO) {
        runCatching {
            val session = checkNotNull(sessionStore.get()) { "Sign in to receive remote recharges." }
            val response = request(
                "PUT",
                "/api/mobile/recharge-requests",
                JSONObject()
                    .put("deviceId", session.deviceId)
                    .put("requestId", requestId)
                    .put("action", "claim"),
                session.sessionCookies
            )
            response.getJSONObject("request").toRemoteRechargeRequest()
        }
    }

    /** Reports whether this phone accepted the request into its recharge queue. */
    suspend fun reportRemoteRecharge(
        requestId: String,
        accepted: Boolean,
        message: String? = null
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val session = checkNotNull(sessionStore.get()) { "Sign in to receive remote recharges." }
            request(
                "PUT",
                "/api/mobile/recharge-requests",
                JSONObject()
                    .put("deviceId", session.deviceId)
                    .put("requestId", requestId)
                    .put("action", if (accepted) "accepted" else "rejected")
                    .put("message", message ?: JSONObject.NULL),
                session.sessionCookies
            )
        }.map { }
    }

    private fun JSONObject.toRemoteRechargeRequest(): RemoteRechargeRequest = RemoteRechargeRequest(
        id = getString("id"),
        transactionSyncId = getString("transactionSyncId"),
        requestedByDeviceId = optString("requestedByDeviceId", ""),
        targetDeviceId = optString("targetDeviceId", ""),
        expectedUpdatedAt = optLong("expectedUpdatedAt", 0L),
        status = optString("status", "PENDING"),
        message = if (isNull("message")) null else optString("message", "").ifBlank { null },
        expiresAt = optTimestamp("expiresAt")
    )

    /**
     * Revokes another device in the account. The bearer session authenticates the operator and
     * the server verifies that both the current and target device belong to the account.
     */
    suspend fun revokeDevice(deviceId: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val session = checkNotNull(sessionStore.get()) { "Sign in to manage account devices." }
            check(session.deviceId.isNotBlank()) { "Register this phone before managing devices." }
            check(deviceId != session.deviceId) { "The phone you are using cannot remove itself." }
            request(
                "DELETE",
                "/api/mobile/devices",
                JSONObject()
                    .put("currentDeviceId", session.deviceId)
                    .put("deviceId", deviceId),
                session.sessionCookies
            )
        }.map { }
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

    fun signOut() = clear()

    override fun clear() {
        sessionStore.clear()
    }

    private fun post(path: String, body: JSONObject, sessionCookies: String? = null): JSONObject =
        request("POST", path, body, sessionCookies)

    private fun request(
        method: String,
        path: String,
        body: JSONObject?,
        sessionCookies: String? = null
    ): JSONObject {
        check(isConfigured) { OnlineApiConfiguration.MISSING_URL_MESSAGE }
        val baseUrl = BuildConfig.ONLINE_API_BASE_URL.trimEnd('/')
        val connection = (URL("$baseUrl$path").openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = 12_000
            readTimeout = 15_000
            doOutput = body != null
            setRequestProperty("Content-Type", "application/json")
            setRequestProperty("Accept", "application/json")
            sessionCookies?.let { setRequestProperty("Authorization", "Bearer $it") }
        }
        try {
            if (body != null) {
                connection.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            }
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

    private fun JSONObject.optTimestamp(name: String): Long? {
        val value = opt(name) ?: return null
        return when (value) {
            is Number -> value.toLong()
            is String -> runCatching { Instant.parse(value).toEpochMilli() }.getOrNull()
            else -> null
        }
    }
}
