package com.amtel.autorecharge.data.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.ContextCompat
import com.amtel.autorecharge.BuildConfig
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONException
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.net.UnknownHostException
import javax.inject.Inject
import javax.net.ssl.SSLException

data class AppUpdate(val versionName: String, val releaseUrl: String, val apkUrl: String)

sealed interface UpdateCheckResult {
    data class UpToDate(val currentVersion: String, val latestVersion: String) : UpdateCheckResult
    data class Available(val update: AppUpdate) : UpdateCheckResult
    data class Failed(val message: String) : UpdateCheckResult
}

/** Checks GitHub only after the user taps the update button. */
class GithubReleaseUpdateChecker @Inject constructor(
    @ApplicationContext private val context: Context
) {
    suspend fun check(): UpdateCheckResult = withContext(Dispatchers.IO) {
        val connection = (URL(RELEASE_API_URL).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 10_000
            readTimeout = 15_000
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("User-Agent", "casri-data-amtel/${BuildConfig.VERSION_NAME}")
        }
        try {
            if (connection.responseCode !in 200..299) {
                return@withContext UpdateCheckResult.Failed("GitHub returned HTTP ${connection.responseCode}")
            }
            val release = JSONObject(connection.inputStream.bufferedReader().use { it.readText() })
            val tag = release.optString("tag_name").trim().removePrefix("v")
            if (tag.isBlank()) return@withContext UpdateCheckResult.Failed("Release version is missing")
            val apk = release.optJSONArray("assets")?.let { assets ->
                (0 until assets.length()).map { assets.getJSONObject(it) }
                    .firstOrNull { it.optString("name").endsWith(".apk", ignoreCase = true) }
            }
            val apkUrl = apk?.optString("browser_download_url").orEmpty()
            if (apkUrl.isBlank()) return@withContext UpdateCheckResult.Failed("The latest release has no APK asset")
            val currentVersion = BuildConfig.VERSION_NAME
            if (!isNewer(tag, currentVersion)) {
                return@withContext UpdateCheckResult.UpToDate(
                    currentVersion = currentVersion,
                    latestVersion = tag
                )
            }
            UpdateCheckResult.Available(
                AppUpdate(tag, release.optString("html_url", RELEASES_URL), apkUrl)
            )
        } catch (_: UnknownHostException) {
            UpdateCheckResult.Failed("No internet connection. Check your network and try again.")
        } catch (_: SocketTimeoutException) {
            UpdateCheckResult.Failed("GitHub took too long to respond. Try again.")
        } catch (_: SSLException) {
            UpdateCheckResult.Failed("Secure connection to GitHub failed. Check the phone date/time.")
        } catch (_: JSONException) {
            UpdateCheckResult.Failed("GitHub returned an unreadable release response.")
        } catch (error: Exception) {
            val detail = error.message?.take(80)?.takeIf { it.isNotBlank() }
            UpdateCheckResult.Failed(
                if (detail != null) "Could not connect to GitHub: $detail"
                else "Could not connect to GitHub"
            )
        } finally {
            connection.disconnect()
        }
    }

    fun openDownload(url: String) {
        ContextCompat.startActivity(
            context,
            Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            null
        )
    }

    private fun isNewer(candidate: String, installed: String): Boolean {
        val candidateParts = candidate.split(".").map { it.toIntOrNull() ?: 0 }
        val installedParts = installed.removePrefix("v").split(".").map { it.toIntOrNull() ?: 0 }
        return (0 until maxOf(candidateParts.size, installedParts.size)).firstNotNullOfOrNull { index ->
            (candidateParts.getOrElse(index) { 0 } - installedParts.getOrElse(index) { 0 })
                .takeIf { it != 0 }
        }?.let { it > 0 } ?: false
    }

    private companion object {
        const val RELEASE_API_URL = "https://api.github.com/repos/imabdram/casri-data-amtel/releases/latest"
        const val RELEASES_URL = "https://github.com/imabdram/casri-data-amtel/releases"
    }
}
