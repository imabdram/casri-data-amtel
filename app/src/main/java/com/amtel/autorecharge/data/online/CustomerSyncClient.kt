package com.amtel.autorecharge.data.online

import com.amtel.autorecharge.BuildConfig
import com.amtel.autorecharge.data.local.entity.CustomerSyncOutboxEntity
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

internal data class PulledCustomerEvent(
    val sequence: Long,
    val eventId: String,
    val entityId: String,
    val entityType: String,
    val operation: String,
    val entityVersion: Int,
    val updatedAt: Long,
    val payload: JSONObject?,
    /** Server-recorded origin device; lets a phone skip echoes of its own uploads. */
    val deviceId: String? = null
)

internal data class CustomerSyncResponse(
    val events: List<PulledCustomerEvent>,
    val cursor: Long
)

internal class CustomerSyncHttpException(
    val statusCode: Int,
    val errorMessage: String,
    val errorCode: String? = null
) : IOException(errorMessage)

internal class CustomerSyncConfigurationException(message: String) : IOException(message)

internal class CustomerSyncClient(
    private val configuredBaseUrl: String = BuildConfig.ONLINE_API_BASE_URL
) {
    fun post(
        sessionToken: String,
        deviceId: String,
        cursor: Long,
        outbox: List<CustomerSyncOutboxEntity>
    ): CustomerSyncResponse {
        val baseUrl = configuredBaseUrl.trimEnd('/')
        OnlineApiConfiguration.missingUrlMessage(baseUrl)?.let {
            throw CustomerSyncConfigurationException(it)
        }
        val body = JSONObject()
            .put("deviceId", deviceId)
            .put("cursor", cursor)
            .put("events", JSONArray().apply {
                outbox.forEach { pending ->
                    put(JSONObject()
                        .put("eventId", pending.eventId)
                        .put("entityId", pending.entityId)
                        .put("entityType", pending.entityType)
                        .put("operation", pending.operation)
                        .put("entityVersion", pending.entityVersion)
                        .put("payload", pending.payload?.let(::JSONObject) ?: JSONObject.NULL))
                }
            })
        val connection = (URL("$baseUrl/api/mobile/sync").openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 12_000
            readTimeout = 20_000
            doOutput = true
            setRequestProperty("Content-Type", "application/json")
            setRequestProperty("Accept", "application/json")
            setRequestProperty("Authorization", "Bearer $sessionToken")
        }
        try {
            connection.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            val status = connection.responseCode
            val stream = if (status in 200..299) connection.inputStream else connection.errorStream
            val text = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            val response = try {
                JSONObject(text)
            } catch (_: JSONException) {
                JSONObject()
            }
            if (status !in 200..299) {
                throw CustomerSyncHttpException(
                    status,
                    response.optString("error").ifBlank { "Sync request failed." },
                    response.optString("code").takeIf { it.isNotBlank() }
                )
            }
            val events = response.getJSONArray("events")
            return CustomerSyncResponse(
                events = buildList(events.length()) {
                    for (index in 0 until events.length()) {
                        val event = events.getJSONObject(index)
                        add(
                            PulledCustomerEvent(
                                sequence = event.getLong("sequence"),
                                eventId = event.getString("eventId"),
                                entityId = event.getString("entityId"),
                                entityType = event.optString("entityType", "customer"),
                                operation = event.getString("operation"),
                                entityVersion = event.getInt("entityVersion"),
                                updatedAt = event.payloadUpdatedAt(),
                                payload = event.optJSONObject("payload"),
                                deviceId = event.optString("deviceId").takeIf { it.isNotBlank() }
                            )
                        )
                    }
                },
                cursor = response.getLong("cursor")
            )
        } finally {
            connection.disconnect()
        }
    }

    private fun JSONObject.payloadUpdatedAt(): Long {
        val payload = optJSONObject("payload")
        if (payload != null && payload.has("updatedAt")) return payload.getLong("updatedAt")
        val createdAt = get("createdAt")
        return when (createdAt) {
            is Number -> createdAt.toLong()
            is String -> createdAt.toLongOrNull()
                ?: java.time.Instant.parse(createdAt).toEpochMilli()
            else -> error("Sync event is missing its server creation timestamp.")
        }
    }
}
