package com.ruchdir.muslimauto.home

import android.content.Context
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/**
 * Data from UmmahAPI (ummahapi.com). The service is free and needs no key, but states no licence
 * for its data, so the app fetches it for the person using it and keeps a copy on that phone only.
 * Never put a copy in the repository or the APK.
 */
internal object UmmahApi {

    private const val BASE = "https://ummahapi.com/api/"
    private const val TIMEOUT_MS = 10_000
    private const val FRESH_MS = 30L * 24 * 60 * 60 * 1000

    /**
     * The reply to [path] as [parse] reads it: the kept copy while it is under a month old, else a
     * new one, else the old copy. Null when there is neither. Only a reply that parses is kept.
     * Blocks; call it off the main thread.
     */
    fun <T : Any> cached(context: Context, path: String, fileName: String, parse: (String) -> T?): T? {
        val file = File(context.applicationContext.filesDir, fileName)
        val kept = runCatching { parse(file.readText()) }.getOrNull()
        if (kept != null && System.currentTimeMillis() - file.lastModified() < FRESH_MS) return kept
        val body = fetch(path) ?: return kept
        val fresh = parse(body) ?: return kept
        runCatching { file.writeText(body) }
        return fresh
    }

    private fun fetch(path: String): String? = runCatching {
        val connection = (URL(BASE + path).openConnection() as HttpURLConnection).apply {
            connectTimeout = TIMEOUT_MS
            readTimeout = TIMEOUT_MS
            setRequestProperty("User-Agent", "Muslim Auto/1.0")
        }
        try {
            if (connection.responseCode !in 200..299) null
            else connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } finally {
            connection.disconnect()
        }
    }.getOrNull()
}
