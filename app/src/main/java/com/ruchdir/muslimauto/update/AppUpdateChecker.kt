package com.ruchdir.muslimauto.update

import android.app.DownloadManager
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class ReleaseInfo(
    val tagName: String,
    val releaseName: String,
    val releaseNotes: String,
    val htmlUrl: String,
    val apkName: String?,
    val apkDownloadUrl: String?,
    val apkSizeBytes: Long
)

sealed interface UpdateCheckResult {
    data class UpdateAvailable(val currentVersion: String, val release: ReleaseInfo) : UpdateCheckResult
    data class UpToDate(val currentVersion: String, val latestTag: String) : UpdateCheckResult
    data class Error(val message: String) : UpdateCheckResult
    /** Releases could not be read unauthenticated (HTTP 404); open the releases page in a browser. */
    data object SignInNeeded : UpdateCheckResult
}

/**
 * Checks GitHub Releases (`ruchdir/muslim-auto`) for newer versions and downloads
 * the release APK directly into the user's Downloads folder via Android's
 * system DownloadManager (no runtime storage permission needed on Android 10–17).
 */
object AppUpdateChecker {

    /** Releases page opened in a browser as fallback. */
    const val RELEASES_PAGE = "https://github.com/ruchdir/muslim-auto/releases/latest"

    private const val LATEST_RELEASE_API =
        "https://api.github.com/repos/ruchdir/muslim-auto/releases/latest"

    suspend fun checkLatestRelease(
        currentVersionName: String,
        supportedAbis: Array<String> = Build.SUPPORTED_ABIS
    ): UpdateCheckResult = withContext(Dispatchers.IO) {
        try {
            val conn = (URL(LATEST_RELEASE_API).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 8_000
                readTimeout = 10_000
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "Muslim Auto/$currentVersionName")
            }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val body = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            conn.disconnect()

            // GitHub returns 404 when no public release is accessible unauthenticated.
            if (code == HttpURLConnection.HTTP_NOT_FOUND) {
                return@withContext UpdateCheckResult.SignInNeeded
            }
            if (code !in 200..299 || body.isBlank()) {
                return@withContext UpdateCheckResult.Error("GitHub HTTP $code")
            }

            val release = parseReleaseJson(body, supportedAbis)
                ?: return@withContext UpdateCheckResult.Error("Invalid release metadata")

            if (isNewerVersion(release.tagName, currentVersionName)) {
                UpdateCheckResult.UpdateAvailable(currentVersionName, release)
            } else {
                UpdateCheckResult.UpToDate(currentVersionName, release.tagName)
            }
        } catch (e: Exception) {
            UpdateCheckResult.Error(e.message ?: "Network error")
        }
    }

    internal fun parseReleaseJson(
        jsonString: String,
        supportedAbis: Array<String> = arrayOf("arm64-v8a")
    ): ReleaseInfo? {
        return runCatching {
            val obj = JSONObject(jsonString)
            val tag = obj.optString("tag_name").trim()
            if (tag.isBlank()) return@runCatching null
            val name = obj.optString("name").trim().ifBlank { tag }
            val notes = obj.optString("body").trim()
            val htmlUrl = obj.optString("html_url").trim()
                .ifBlank { "https://github.com/ruchdir/muslim-auto/releases/latest" }
            val assets = obj.optJSONArray("assets") ?: JSONArray()

            val apkAssets = mutableListOf<Triple<String, String, Long>>()
            for (i in 0 until assets.length()) {
                val a = assets.optJSONObject(i) ?: continue
                val assetName = a.optString("name").trim()
                val downloadUrl = a.optString("browser_download_url").trim()
                val size = a.optLong("size", 0L)
                if (assetName.endsWith(".apk", ignoreCase = true) && downloadUrl.isNotBlank()) {
                    apkAssets.add(Triple(assetName, downloadUrl, size))
                }
            }

            val prefersArm64 = supportedAbis.any { it.equals("arm64-v8a", ignoreCase = true) }
            val picked = if (prefersArm64) {
                apkAssets.firstOrNull { it.first.contains("arm64", ignoreCase = true) }
                    ?: apkAssets.firstOrNull { it.first.contains("universal", ignoreCase = true) }
                    ?: apkAssets.firstOrNull()
            } else {
                apkAssets.firstOrNull { it.first.contains("universal", ignoreCase = true) }
                    ?: apkAssets.firstOrNull()
            }

            ReleaseInfo(
                tagName = tag,
                releaseName = name,
                releaseNotes = notes,
                htmlUrl = htmlUrl,
                apkName = picked?.first,
                apkDownloadUrl = picked?.second,
                apkSizeBytes = picked?.third ?: 0L
            )
        }.getOrNull()
    }

    /**
     * Compares semantic versions like "v1.0.8" vs "1.0.7".
     * Returns true strictly when [remoteTag] is newer than [currentVersionName].
     */
    fun isNewerVersion(remoteTag: String, currentVersionName: String): Boolean {
        val remoteParts = parseSemverParts(remoteTag)
        val currentParts = parseSemverParts(currentVersionName)
        if (remoteParts.isEmpty() || currentParts.isEmpty()) return false
        val len = maxOf(remoteParts.size, currentParts.size)
        for (i in 0 until len) {
            val r = remoteParts.getOrElse(i) { 0 }
            val c = currentParts.getOrElse(i) { 0 }
            if (r != c) return r > c
        }
        return false
    }

    private fun parseSemverParts(raw: String): List<Int> {
        val cleaned = raw.trim()
            .removePrefix("v")
            .removePrefix("V")
            .substringBefore('-')
            .substringBefore('+')
        if (cleaned.isBlank()) return emptyList()
        return cleaned.split('.').mapNotNull { it.trim().toIntOrNull() }
    }

    fun formatSizeMb(bytes: Long): String {
        if (bytes <= 0L) return ""
        val mb = bytes / (1024.0 * 1024.0)
        return String.format(java.util.Locale.US, "%.1f MB", mb)
    }

    /**
     * Enqueues the release APK into Android's DownloadManager saving directly to
     * `Downloads/<apkName>`. Returns the DownloadManager enqueue ID, or null on failure.
     */
    fun enqueueApkDownload(context: Context, release: ReleaseInfo): Long? {
        val url = release.apkDownloadUrl ?: return null
        val fileName = release.apkName ?: "muslimauto-${release.tagName}-release.apk"
        return runCatching {
            val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as? DownloadManager
                ?: return@runCatching null
            val request = DownloadManager.Request(Uri.parse(url)).apply {
                setTitle("Muslim Auto ${release.tagName}")
                setDescription(fileName)
                setMimeType("application/vnd.android.package-archive")
                setNotificationVisibility(
                    DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED
                )
                setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, fileName)
                setAllowedOverMetered(true)
                setAllowedOverRoaming(true)
            }
            dm.enqueue(request)
        }.getOrNull()
    }
}
