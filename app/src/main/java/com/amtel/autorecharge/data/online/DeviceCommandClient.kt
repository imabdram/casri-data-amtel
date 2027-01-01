package com.amtel.autorecharge.data.online

import com.amtel.autorecharge.BuildConfig
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

internal data class DeviceCommand(
    val id: String,
    val type: String,
    val payload: JSONObject,
    val expiresAt: String?,
    val createdAt: String?,
    val idempotencyKey: String?
)

internal data class CommandPullResponse(
    val commands: List<DeviceCommand>,
    val settings: JSONObject
)

internal class DeviceCommandClient(
    private val configuredBaseUrl: String = BuildConfig.ONLINE_API_BASE_URL
) {
    fun pull(sessionToken: String, deviceId: String, limit: Int = 20): CommandPullResponse {
        val baseUrl = configuredBaseUrl.trimEnd('/')
        OnlineApiConfiguration.missingUrlMessage(baseUrl)?.let { throw CustomerSyncConfigurationException(it) }
        val body = JSONObject().put("deviceId", deviceId).put("limit", limit)
        val response = postJson("$baseUrl/api/mobile/commands/pull", sessionToken, body)
        val commands = response.optJSONArray("commands") ?: JSONArray()
        return CommandPullResponse(
            commands = buildList(commands.length()) {
                for (i in 0 until commands.length()) {
                    val c = commands.getJSONObject(i)
                    add(DeviceCommand(
                        id = c.getString("id"),
                        type = c.getString("type"),
                        payload = c.optJSONObject("payload") ?: JSONObject(),
                        expiresAt = c.optString("expiresAt").takeIf { it.isNotBlank() },
                        createdAt = c.optString("createdAt").takeIf { it.isNotBlank() },
                        idempotencyKey = c.optString("idempotencyKey").takeIf { it.isNotBlank() }
                    ))
                }
            },
            settings = response.optJSONObject("settings") ?: JSONObject()
        )
    }

    fun ack(sessionToken: String, deviceId: String, commandId: String, status: String, result: JSONObject? = null, errorMessage: String? = null) {
        val baseUrl = configuredBaseUrl.trimEnd('/')
        OnlineApiConfiguration.missingUrlMessage(baseUrl)?.let { throw CustomerSyncConfigurationException(it) }
        val body = JSONObject()
            .put("deviceId", deviceId)
            .put("commandId", commandId)
            .put("status", status)
            .put("result", result)
            .put("errorMessage", errorMessage)
        postJson("$baseUrl/api/mobile/commands/ack", sessionToken, body)
    }

    private fun postJson(url: String, sessionToken: String, body: JSONObject): JSONObject {
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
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
            val json = runCatching { JSONObject(text) }.getOrElse { JSONObject() }
            if (status !in 200..299) {
                throw CustomerSyncHttpException(status, json.optString("error").ifBlank { "Command request failed." }, json.optString("code").takeIf { it.isNotBlank() })
            }
            return json
        } finally {
            connection.disconnect()
        }
    }
}
