package com.ruchdir.muslimauto.home

import org.json.JSONObject
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/** The measuring station a PM2.5 figure came from, and when it was measured, in Thai time. */
data class AirStation(
    val nameTh: String,
    val nameEn: String,
    val time: LocalDateTime,
    /** True when the hourly figure could not be had and the 24-hour average stands in for it. */
    val isDayMean: Boolean,
    /** PM2.5 averaged over the last 24 hours. */
    val dayMean: Double? = null,
    val distanceKm: Double? = null,
    /** The Thai index, which is worked out from 24-hour and other averages. */
    val thaiAqi: Int? = null,
    /** Only what this station measures, in [Pollutant.stationUnit]. */
    val gases: Map<Pollutant, Double> = emptyMap()
)

/** What is measured or estimated besides PM2.5. */
enum class Pollutant(
    val feedKey: String,
    val modelKey: String,
    val thName: String,
    val enName: String,
    /** The unit Air4Thai gives it in. The model gives all of them in µg/m³. */
    val stationUnit: String
) {
    PM10("PM10", "pm10", "PM10", "PM10", "µg/m³"),
    O3("O3", "ozone", "โอโซน (O₃)", "Ozone (O₃)", "ppb"),
    CO("CO", "carbon_monoxide", "คาร์บอนมอนอกไซด์ (CO)", "Carbon monoxide (CO)", "ppm"),
    NO2("NO2", "nitrogen_dioxide", "ไนโตรเจนไดออกไซด์ (NO₂)", "Nitrogen dioxide (NO₂)", "ppb"),
    SO2("SO2", "sulphur_dioxide", "ซัลเฟอร์ไดออกไซด์ (SO₂)", "Sulphur dioxide (SO₂)", "ppb")
}

/**
 * The US index for a PM2.5 figure (EPA breakpoints of 2024), which other apps show large. Worked
 * out from the latest hour it is an indication, not the official 24-hour index.
 */
fun usAqiFromPm25(pm25: Double): Int {
    val value = floor(pm25.coerceAtLeast(0.0) * 10 + 1e-6) / 10
    val (low, high, from, to) = US_AQI_STEPS.firstOrNull { value <= it.high } ?: US_AQI_STEPS.last()
    return (from + (to - from) * (value - low) / (high - low)).roundToInt().coerceAtMost(500)
}

private data class AqiStep(val low: Double, val high: Double, val from: Int, val to: Int)

private val US_AQI_STEPS = listOf(
    AqiStep(0.0, 9.0, 0, 50),
    AqiStep(9.1, 35.4, 51, 100),
    AqiStep(35.5, 55.4, 101, 150),
    AqiStep(55.5, 125.4, 151, 200),
    AqiStep(125.5, 225.4, 201, 300),
    AqiStep(225.5, 325.4, 301, 500)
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
        val time: LocalDateTime,
        val distanceKm: Double,
        val thaiAqi: Int?,
        val gases: Map<Pollutant, Double>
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
                time = time,
                distanceKm = distance,
                thaiAqi = last.optJSONObject("AQI")?.optString("aqi")?.toIntOrNull()?.takeIf { it >= 0 },
                gases = Pollutant.entries.mapNotNull { gas ->
                    last.optJSONObject(gas.feedKey)?.optString("value")?.toDoubleOrNull()
                        ?.takeIf { it >= 0 }?.let { gas to it }
                }.toMap()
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
