package com.ruchdir.muslimauto.home

import org.json.JSONObject
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/** The measuring station a PM2.5 figure came from, and when it was measured, in Thai time. */
data class AirStation(
    val nameTh: String,
    val nameEn: String,
    val time: LocalDateTime,
    /** The station's average of the last 24 hours, used when its hourly figure cannot be had. */
    val isDayMean: Boolean
)

/**
 * Readings from the Pollution Control Department's stations and Bangkok's (Air4Thai). The list of
 * stations is fetched whole and the nearest chosen here, so the phone's position is not sent.
 */
object Air4Thai {
    val ZONE: ZoneId = ZoneId.of("Asia/Bangkok")
    const val FEED_URL = "https://air4thai.pcd.go.th/services/getNewAQI_JSON.php"

    /** Farther than this a station says little about the air here. */
    private const val MAX_KM = 25.0
    private val MAX_AGE: Duration = Duration.ofHours(3)
    private val STAMP = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")

    data class Station(
        val id: String,
        val nameTh: String,
        val nameEn: String,
        val dayMean: Double,
        val time: LocalDateTime
    )

    /** Whether asking is worth it: a box a little wider than Thailand. */
    fun covers(latitude: Double, longitude: Double): Boolean =
        latitude in 5.4..20.7 && longitude in 97.1..105.9

    /** Each station's hourly figures for today and yesterday. */
    fun historyUrl(stationId: String, today: LocalDate): String =
        "https://air4thai.pcd.go.th/forweb/getHistoryData.php?stationID=$stationId&param=PM25&type=hr" +
            "&sdate=${today.minusDays(1)}&edate=$today&stime=00&etime=23"

    /** The nearest station within reach that has reported lately; null if there is none. */
    fun nearest(feed: JSONObject, latitude: Double, longitude: Double, now: LocalDateTime): Station? {
        val stations = feed.optJSONArray("stations") ?: return null
        return (0 until stations.length()).mapNotNull { index ->
            val station = stations.optJSONObject(index) ?: return@mapNotNull null
            val distance = kilometres(
                latitude,
                longitude,
                station.optString("lat").toDoubleOrNull() ?: return@mapNotNull null,
                station.optString("long").toDoubleOrNull() ?: return@mapNotNull null
            )
            if (distance > MAX_KM) return@mapNotNull null
            val last = station.optJSONObject("AQILast") ?: return@mapNotNull null
            // A station with nothing to report says -1.
            val value = last.optJSONObject("PM25")?.optString("value")?.toDoubleOrNull()
                ?.takeIf { it >= 0 } ?: return@mapNotNull null
            val time = parse("${last.optString("date")} ${last.optString("time")}:00")
                ?.takeIf { isFresh(it, now) } ?: return@mapNotNull null
            distance to Station(
                id = station.optString("stationID"),
                nameTh = station.optString("nameTH"),
                nameEn = station.optString("nameEN"),
                dayMean = value,
                time = time
            )
        }.minByOrNull { it.first }?.second
    }

    /** The latest hourly figure that is not stale, with its time. */
    fun latestHour(history: JSONObject, now: LocalDateTime): Pair<Double, LocalDateTime>? {
        val rows = history.optJSONArray("stations")?.optJSONObject(0)?.optJSONArray("data") ?: return null
        return (0 until rows.length()).mapNotNull { index ->
            val row = rows.optJSONObject(index) ?: return@mapNotNull null
            val value = row.optDouble("PM25", -1.0).takeIf { it >= 0 } ?: return@mapNotNull null
            val time = parse(row.optString("DATETIMEDATA"))?.takeIf { isFresh(it, now) }
                ?: return@mapNotNull null
            value to time
        }.maxByOrNull { it.second }
    }

    private fun parse(stamp: String): LocalDateTime? =
        runCatching { LocalDateTime.parse(stamp, STAMP) }.getOrNull()

    private fun isFresh(time: LocalDateTime, now: LocalDateTime): Boolean =
        Duration.between(time, now) <= MAX_AGE

    private fun kilometres(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = sin(dLat / 2).pow(2) +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLon / 2).pow(2)
        return 2 * 6371.0 * asin(sqrt(a))
    }
}
