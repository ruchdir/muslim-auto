package com.ruchdir.muslimauto.home

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Handler
import android.os.Looper
import android.util.LruCache
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import kotlin.math.PI
import kotlin.math.atan
import kotlin.math.ln
import kotlin.math.sinh
import kotlin.math.tan

/** Web Mercator, in pixels of a world that is 256 × 2^zoom wide. */
object MapProjection {
    const val TILE = 256
    fun x(longitude: Double, zoom: Int): Double = (longitude + 180.0) / 360.0 * (TILE shl zoom)

    fun y(latitude: Double, zoom: Int): Double {
        val radians = Math.toRadians(latitude.coerceIn(-85.0, 85.0))
        return (1.0 - ln(tan(PI / 4 + radians / 2)) / PI) / 2.0 * (TILE shl zoom)
    }

    fun longitude(x: Double, zoom: Int): Double = x / (TILE shl zoom) * 360.0 - 180.0

    fun latitude(y: Double, zoom: Int): Double =
        Math.toDegrees(atan(sinh(PI * (1.0 - 2.0 * y / (TILE shl zoom)))))
}

/**
 * OpenStreetMap's standard tiles, fetched only for what is on screen, as its tile usage policy
 * asks: the app names itself, keeps each tile for a week and never downloads areas in bulk.
 */
object MapTiles {

    private const val KEEP_MS = 7 * 24 * 60 * 60 * 1000L
    private const val RETRY_MS = 30_000L

    private val memory = object : LruCache<String, Bitmap>(24 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount
    }
    private val pending = ConcurrentHashMap.newKeySet<String>()
    private val failed = ConcurrentHashMap<String, Long>()
    private val pool by lazy { Executors.newFixedThreadPool(2) }
    private val main by lazy { Handler(Looper.getMainLooper()) }

    /** Tests draw their own tiles here, so that they need no network. */
    internal var override: ((zoom: Int, x: Int, y: Int) -> Bitmap?)? = null

    /** The tile if it is at hand. Otherwise it is fetched and [onReady] is called when it is. */
    fun get(context: Context, zoom: Int, x: Int, y: Int, onReady: () -> Unit): Bitmap? {
        override?.let { return it(zoom, x, y) }
        val key = "$zoom/$x/$y"
        memory.get(key)?.let { return it }
        if (System.currentTimeMillis() - (failed[key] ?: 0L) < RETRY_MS || !pending.add(key)) return null
        val app = context.applicationContext
        pool.execute {
            val tile = load(app, key)
            if (tile != null) memory.put(key, tile) else failed[key] = System.currentTimeMillis()
            pending.remove(key)
            if (tile != null) main.post(onReady)
        }
        return null
    }

    private fun load(context: Context, key: String): Bitmap? {
        val file = File(context.cacheDir, "tiles/$key.png")
        if (file.isFile && System.currentTimeMillis() - file.lastModified() < KEEP_MS) {
            BitmapFactory.decodeFile(file.path)?.let { return it }
        }
        runCatching {
            val connection = URL("https://tile.openstreetmap.org/$key.png").openConnection() as HttpURLConnection
            connection.connectTimeout = 8_000
            connection.readTimeout = 10_000
            connection.setRequestProperty("User-Agent", "Muslim Auto/${version(context)} (Android)")
            try {
                check(connection.responseCode == 200)
                val bytes = connection.inputStream.use { it.readBytes() }
                file.parentFile?.mkdirs()
                file.writeBytes(bytes)
            } finally {
                connection.disconnect()
            }
        }
        // Without a network an old tile is better than a hole.
        return if (file.isFile) BitmapFactory.decodeFile(file.path) else null
    }

    private fun version(context: Context): String =
        runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }
            .getOrNull() ?: "1"
}
