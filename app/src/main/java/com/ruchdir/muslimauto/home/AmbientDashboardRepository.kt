package com.ruchdir.muslimauto.home

import java.time.ZoneId
import java.time.Instant
import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import android.os.Build
import android.os.CancellationSignal
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.coroutines.resume
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.tan

enum class PrayerKey(val thLabel: String, val enLabel: String) {
    FAJR("ซุบฮิ", "Fajr"),
    SUNRISE("ชูรูก", "Sunrise"),
    DHUHR("ซุฮริ", "Dhuhr"),
    ASR("อัศริ", "Asr"),
    MAGHRIB("มัฆริบ", "Maghrib"),
    ISHA("อิชาอ์", "Isha")
}

data class PrayerTimeEntry(
    val key: PrayerKey,
    val timeText: String,
    val minutesOfDay: Int
)

enum class AirQualityLevel(val thLabel: String, val enLabel: String, val colorHex: Long) {
    UNKNOWN("รอข้อมูล", "Pending", 0xFF64748B),
    GOOD("อากาศดี", "Good", 0xFF22C55E),
    MODERATE("ปานกลาง", "Moderate", 0xFFEAB308),
    SENSITIVE("เริ่มมีผลต่อสุขภาพ", "Sensitive", 0xFFF97316),
    UNHEALTHY("มีผลต่อสุขภาพ", "Unhealthy", 0xFFEF4444),
    HAZARDOUS("อันตราย", "Hazardous", 0xFFA855F7)
}

enum class LocationSourceKind {
    GPS,
    NETWORK_IP,
    DEFAULT_FALLBACK
}

/** The rest of what the weather reply carries, shown on its own page. */
data class WeatherDetail(
    val dewPointC: Double? = null,
    val windDirectionDeg: Double? = null,
    val gustKmh: Double? = null,
    val rainMm: Double? = null,
    val rainChancePercent: Int? = null,
    val uvMax: Double? = null,
    val pressureHpa: Double? = null,
    val cloudPercent: Int? = null,
    val visibilityM: Double? = null
)

data class AmbientDashboardState(
    val isLoading: Boolean = false,
    val hasLocationPermission: Boolean = false,
    val locationLabel: String = "กรุงเทพมหานคร",
    val locationSubLabel: String = "",
    val latitude: Double = 13.7563,
    val longitude: Double = 100.5018,
    val locationSource: LocationSourceKind = LocationSourceKind.DEFAULT_FALLBACK,
    val temperatureC: Double? = null,
    val feelsLikeC: Double? = null,
    val tempHighC: Double? = null,
    val tempLowC: Double? = null,
    val humidityPercent: Int? = null,
    val windKmh: Double? = null,
    val weatherCode: Int = 0,
    val pm25: Double? = null,
    val pm10: Double? = null,
    val usAqi: Int? = null,
    /** Null when [pm25] is a computer model's estimate rather than a station's measurement. */
    val airStation: AirStation? = null,
    val weatherDetail: WeatherDetail? = null,
    /** The model's estimates, in µg/m³, whether or not a station is near. */
    val modelGases: Map<Pollutant, Double> = emptyMap(),
    val prayerTimes: List<PrayerTimeEntry> = emptyList(),
    val hijriDateLabel: String = "",
    val hijriDateLabelTh: String = "",
    val lastUpdatedMs: Long = 0L,
    val errorMessage: String? = null
) {
    /** The Hijri date in the language on screen; English when no Thai one could be made. */
    fun hijriDate(isThai: Boolean): String =
        if (isThai) hijriDateLabelTh.ifBlank { hijriDateLabel } else hijriDateLabel

    fun airQualityLevel(): AirQualityLevel {
        val dust = pm25
        val aqi = usAqi
        if (dust == null && aqi == null) return AirQualityLevel.UNKNOWN
        return when {
            (dust != null && dust <= 12.0) || (dust == null && aqi != null && aqi <= 50) -> AirQualityLevel.GOOD
            (dust != null && dust <= 35.4) || (dust == null && aqi != null && aqi <= 100) -> AirQualityLevel.MODERATE
            (dust != null && dust <= 55.4) || (dust == null && aqi != null && aqi <= 150) -> AirQualityLevel.SENSITIVE
            (dust != null && dust <= 150.4) || (dust == null && aqi != null && aqi <= 200) -> AirQualityLevel.UNHEALTHY
            else -> AirQualityLevel.HAZARDOUS
        }
    }
}

object AmbientDashboardRepository {

    private const val DEFAULT_LAT = 13.7563
    private const val DEFAULT_LON = 100.5018
    private const val CONNECT_TIMEOUT_MS = 8000
    private const val READ_TIMEOUT_MS = 10000

    private val _state = MutableStateFlow(AmbientDashboardState())
    val state: StateFlow<AmbientDashboardState> = _state.asStateFlow()

    fun hasLocationPermission(context: Context): Boolean {
        val fine = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    private var lastDayRefreshAttemptMs = 0L

    /** Prayer times, Hijri date and daily ayah belong to one day; reload them after midnight. */
    suspend fun refreshIfNewDay(context: Context, isThai: Boolean) {
        val current = _state.value
        if (current.lastUpdatedMs == 0L || current.isLoading) return
        val fetchedDay = Instant.ofEpochMilli(current.lastUpdatedMs).atZone(ZoneId.systemDefault()).toLocalDate()
        if (fetchedDay == LocalDate.now()) return
        val now = System.currentTimeMillis()
        if (now - lastDayRefreshAttemptMs < 5 * 60_000L) return
        lastDayRefreshAttemptMs = now
        refresh(context, isThai)
        QuranRepository.ensureDailyAyah(context)
    }

    suspend fun refresh(context: Context, isThai: Boolean) {
        val appContext = context.applicationContext
        val permissionGranted = hasLocationPermission(appContext)
        _state.value = _state.value.copy(
            isLoading = true,
            hasLocationPermission = permissionGranted,
            errorMessage = null
        )

        val resolved = withContext(Dispatchers.IO) {
            resolveCoordinatesAndName(appContext, permissionGranted, isThai)
        }

        val currentBeforeFetch = _state.value.copy(
            hasLocationPermission = permissionGranted,
            locationLabel = resolved.primaryName,
            locationSubLabel = resolved.secondaryName,
            latitude = resolved.lat,
            longitude = resolved.lon,
            locationSource = resolved.source
        )
        _state.value = currentBeforeFetch

        coroutineScope {
            val weatherDeferred = async(Dispatchers.IO) {
                fetchWeather(resolved.lat, resolved.lon)
            }
            val stationDeferred = async(Dispatchers.IO) {
                fetchStationAir(resolved.lat, resolved.lon)
            }
            val modelDeferred = async(Dispatchers.IO) {
                fetchModelAir(resolved.lat, resolved.lon)
            }
            val prayerDeferred = async(Dispatchers.IO) {
                fetchPrayerTimes(resolved.lat, resolved.lon)
            }

            val weather = weatherDeferred.await()
            val model = modelDeferred.await()
            // A station's measurement where there is one near; the model elsewhere.
            val air = stationDeferred.await() ?: model
            val prayer = prayerDeferred.await()

            val anySuccess = weather != null || air != null || prayer != null
            _state.value = currentBeforeFetch.copy(
                isLoading = false,
                temperatureC = weather?.temperatureC ?: currentBeforeFetch.temperatureC,
                feelsLikeC = weather?.feelsLikeC ?: currentBeforeFetch.feelsLikeC,
                tempHighC = weather?.tempHighC ?: currentBeforeFetch.tempHighC,
                tempLowC = weather?.tempLowC ?: currentBeforeFetch.tempLowC,
                humidityPercent = weather?.humidity ?: currentBeforeFetch.humidityPercent,
                windKmh = weather?.windKmh ?: currentBeforeFetch.windKmh,
                weatherCode = weather?.weatherCode ?: currentBeforeFetch.weatherCode,
                // The figure and where it came from are replaced together, or not at all.
                pm25 = if (air?.pm25 != null) air.pm25 else currentBeforeFetch.pm25,
                pm10 = if (air?.pm25 != null) air.pm10 else currentBeforeFetch.pm10,
                usAqi = if (air?.pm25 != null) air.usAqi else currentBeforeFetch.usAqi,
                airStation = if (air?.pm25 != null) air.station else currentBeforeFetch.airStation,
                weatherDetail = weather?.detail ?: currentBeforeFetch.weatherDetail,
                modelGases = model?.gases?.takeIf { it.isNotEmpty() } ?: currentBeforeFetch.modelGases,
                prayerTimes = prayer?.entries?.takeIf { it.isNotEmpty() } ?: currentBeforeFetch.prayerTimes,
                hijriDateLabel = prayer?.hijriLabel?.takeIf { it.isNotBlank() } ?: currentBeforeFetch.hijriDateLabel,
                hijriDateLabelTh = prayer?.let { it.hijriLabelTh.takeIf { _ -> it.hijriLabel.isNotBlank() } }
                    ?: currentBeforeFetch.hijriDateLabelTh,
                lastUpdatedMs = if (anySuccess) System.currentTimeMillis() else currentBeforeFetch.lastUpdatedMs,
                errorMessage = if (anySuccess) {
                    null
                } else {
                    if (isThai) "ไม่สามารถอัปเดตข้อมูลล่าสุดได้ ตรวจสอบอินเทอร์เน็ต" else "Unable to refresh telemetry. Check network."
                }
            )
        }
    }

    fun weatherConditionLabel(code: Int, isThai: Boolean): String = when (code) {
        0 -> if (isThai) "ท้องฟ้าแจ่มใส" else "Clear Sky"
        1, 2 -> if (isThai) "มีเมฆบางส่วน" else "Partly Cloudy"
        3 -> if (isThai) "มีเมฆมาก" else "Overcast"
        45, 48 -> if (isThai) "มีหมอก" else "Foggy"
        51, 53, 55, 56, 57 -> if (isThai) "ฝนปรอย" else "Drizzle"
        61, 63, 65, 66, 67, 80, 81, 82 -> if (isThai) "ฝนตก" else "Rainy"
        95, 96, 99 -> if (isThai) "พายุฝนฟ้าคะนอง" else "Thunderstorm"
        else -> if (isThai) "สภาพอากาศปกติ" else "Fair Weather"
    }

    fun findNextPrayer(entries: List<PrayerTimeEntry>, now: LocalTime): Pair<PrayerTimeEntry, Int>? {
        if (entries.isEmpty()) return null
        val nowMinutes = now.hour * 60 + now.minute
        val upcomingToday = entries.firstOrNull { it.minutesOfDay > nowMinutes }
        return if (upcomingToday != null) {
            upcomingToday to (upcomingToday.minutesOfDay - nowMinutes)
        } else {
            val firstTomorrow = entries.first()
            firstTomorrow to ((24 * 60 - nowMinutes) + firstTomorrow.minutesOfDay)
        }
    }

    /**
     * Computes initial great-circle Qibla bearing in degrees clockwise from True North [0, 360)
     * toward the Kaaba (21.4225° N, 39.8262° E) for the given coordinates.
     */
    fun computeQiblaBearingDegrees(latitude: Double, longitude: Double): Int {
        val lat1 = Math.toRadians(latitude)
        val lat2 = Math.toRadians(21.4225)
        val dLon = Math.toRadians(39.8262 - longitude)
        val y = sin(dLon)
        val x = cos(lat1) * tan(lat2) - sin(lat1) * cos(dLon)
        val bearing = Math.toDegrees(atan2(y, x))
        return (((bearing % 360.0) + 360.0) % 360.0).roundToInt() % 360
    }

    fun formatQiblaLabel(latitude: Double, longitude: Double, isThai: Boolean): String {
        val deg = computeQiblaBearingDegrees(latitude, longitude)
        val cardinalsEn = arrayOf("N", "NE", "E", "SE", "S", "SW", "W", "NW")
        val cardinalsTh = arrayOf("เหนือ", "ตอ.เฉียงเหนือ", "ตะวันออก", "ตอ.เฉียงใต้", "ใต้", "ตต.เฉียงใต้", "ตะวันตก", "ตต.เฉียงเหนือ")
        val idx = (((deg + 22.5) / 45.0).toInt()) % 8
        return if (isThai) {
            "กิบลัต $deg° ${cardinalsTh[idx]}"
        } else {
            "Qibla $deg° ${cardinalsEn[idx]}"
        }
    }

    private data class ResolvedLocation(
        val lat: Double,
        val lon: Double,
        val primaryName: String,
        val secondaryName: String,
        val source: LocationSourceKind
    )

    private suspend fun resolveCoordinatesAndName(
        context: Context,
        permissionGranted: Boolean,
        isThai: Boolean
    ): ResolvedLocation {
        if (permissionGranted) {
            val loc = getBestDeviceLocation(context)
            if (loc != null) {
                val geocode = reverseGeocode(context, loc.latitude, loc.longitude, isThai)
                return ResolvedLocation(
                    lat = loc.latitude,
                    lon = loc.longitude,
                    primaryName = geocode.first,
                    secondaryName = geocode.second,
                    source = LocationSourceKind.GPS
                )
            }
        }

        val ipGeo = fetchIpLocation()
        if (ipGeo != null) {
            return ipGeo
        }

        return ResolvedLocation(
            lat = DEFAULT_LAT,
            lon = DEFAULT_LON,
            primaryName = if (isThai) "กรุงเทพมหานคร" else "Bangkok",
            secondaryName = if (isThai) "ประเทศไทย · ค่าเริ่มต้น" else "Thailand · Default",
            source = LocationSourceKind.DEFAULT_FALLBACK
        )
    }

    @SuppressLint("MissingPermission")
    private suspend fun getBestDeviceLocation(context: Context): Location? {
        val manager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return null
        val providers = listOf(
            LocationManager.GPS_PROVIDER,
            LocationManager.NETWORK_PROVIDER,
            LocationManager.PASSIVE_PROVIDER
        )
        var bestLast: Location? = null
        for (provider in providers) {
            val enabled = runCatching { manager.isProviderEnabled(provider) }.getOrDefault(false)
            if (!enabled) continue
            val candidate = runCatching { manager.getLastKnownLocation(provider) }.getOrNull() ?: continue
            if (bestLast == null || candidate.time > bestLast.time) {
                bestLast = candidate
            }
        }
        val freshEnough = bestLast != null && (System.currentTimeMillis() - bestLast.time) < 15 * 60 * 1000L
        if (freshEnough) return bestLast

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val activeProvider = when {
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                    runCatching { manager.isProviderEnabled(LocationManager.FUSED_PROVIDER) }.getOrDefault(false) ->
                    LocationManager.FUSED_PROVIDER
                runCatching { manager.isProviderEnabled(LocationManager.NETWORK_PROVIDER) }.getOrDefault(false) ->
                    LocationManager.NETWORK_PROVIDER
                runCatching { manager.isProviderEnabled(LocationManager.GPS_PROVIDER) }.getOrDefault(false) ->
                    LocationManager.GPS_PROVIDER
                else -> null
            }
            if (activeProvider != null) {
                val fresh = withTimeoutOrNull(3500L) {
                    suspendCancellableCoroutine<Location?> { cont ->
                        val signal = CancellationSignal()
                        cont.invokeOnCancellation { signal.cancel() }
                        runCatching {
                            manager.getCurrentLocation(
                                activeProvider,
                                signal,
                                context.mainExecutor
                            ) { location ->
                                if (cont.isActive) cont.resume(location)
                            }
                        }.onFailure {
                            if (cont.isActive) cont.resume(null)
                        }
                    }
                }
                if (fresh != null) return fresh
            }
        }
        return bestLast
    }

    @Suppress("DEPRECATION")
    private fun reverseGeocode(
        context: Context,
        lat: Double,
        lon: Double,
        isThai: Boolean
    ): Pair<String, String> {
        runCatching {
            val geocoder = Geocoder(context, if (isThai) Locale("th", "TH") else Locale.ENGLISH)
            val list = geocoder.getFromLocation(lat, lon, 1)
            val addr = list?.firstOrNull()
            if (addr != null) {
                val area = addr.subLocality ?: addr.locality ?: addr.subAdminArea
                val city = addr.adminArea ?: addr.countryName
                val primary = area ?: city ?: formatCoords(lat, lon)
                val secondary = listOfNotNull(
                    city?.takeIf { it != primary },
                    addr.countryName?.takeIf { it != city && it != primary }
                ).joinToString(" · ")
                return primary to secondary
            }
        }

        val bigData = fetchBigDataReverseGeocode(lat, lon, isThai)
        if (bigData != null) return bigData
        return formatCoords(lat, lon) to ""
    }

    private fun fetchBigDataReverseGeocode(
        lat: Double,
        lon: Double,
        isThai: Boolean
    ): Pair<String, String>? {
        val lang = if (isThai) "th" else "en"
        val url =
            "https://api.bigdatacloud.net/data/reverse-geocode-client?latitude=$lat&longitude=$lon&localityLanguage=$lang"
        val json = getJson(url) ?: return null
        val locality = json.optString("locality").ifBlank { json.optString("city") }
        val principal = json.optString("principalSubdivision")
        val primary = locality.ifBlank { principal }
        if (primary.isBlank()) return null
        val secondary = principal.takeIf { it.isNotBlank() && it != primary }.orEmpty()
        return primary to secondary
    }

    private fun fetchIpLocation(): ResolvedLocation? {
        val json = getJson("https://ipwho.is/") ?: return null
        if (!json.optBoolean("success", true)) return null
        val lat = json.optDouble("latitude", Double.NaN)
        val lon = json.optDouble("longitude", Double.NaN)
        if (lat.isNaN() || lon.isNaN()) return null
        val city = json.optString("city").ifBlank { json.optString("region") }
        val country = json.optString("country")
        return ResolvedLocation(
            lat = lat,
            lon = lon,
            primaryName = city.ifBlank { formatCoords(lat, lon) },
            secondaryName = country,
            source = LocationSourceKind.NETWORK_IP
        )
    }

    private data class WeatherSnapshot(
        val temperatureC: Double,
        val feelsLikeC: Double,
        val tempHighC: Double?,
        val tempLowC: Double?,
        val humidity: Int,
        val windKmh: Double,
        val weatherCode: Int,
        val detail: WeatherDetail
    )

    private fun fetchWeather(lat: Double, lon: Double): WeatherSnapshot? {
        val url =
            "https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lon&current=temperature_2m,apparent_temperature,relative_humidity_2m,weather_code,wind_speed_10m," +
                "wind_direction_10m,wind_gusts_10m,precipitation,pressure_msl,cloud_cover,dew_point_2m,visibility" +
                "&daily=temperature_2m_max,temperature_2m_min,uv_index_max,precipitation_probability_max&timezone=auto&forecast_days=1"
        val json = getJson(url) ?: return null
        val current = json.optJSONObject("current") ?: return null
        val daily = json.optJSONObject("daily")
        val maxArr = daily?.optJSONArray("temperature_2m_max")
        val minArr = daily?.optJSONArray("temperature_2m_min")
        val temp = current.optDouble("temperature_2m", Double.NaN)
        if (temp.isNaN()) return null
        return WeatherSnapshot(
            temperatureC = temp,
            feelsLikeC = current.optDouble("apparent_temperature", temp),
            tempHighC = maxArr?.optDouble(0)?.takeIf { !it.isNaN() },
            tempLowC = minArr?.optDouble(0)?.takeIf { !it.isNaN() },
            humidity = current.optDouble("relative_humidity_2m", 0.0).roundToInt(),
            windKmh = current.optDouble("wind_speed_10m", 0.0),
            weatherCode = current.optInt("weather_code", 0),
            detail = WeatherDetail(
                dewPointC = current.number("dew_point_2m"),
                windDirectionDeg = current.number("wind_direction_10m"),
                gustKmh = current.number("wind_gusts_10m"),
                rainMm = current.number("precipitation"),
                rainChancePercent = daily.firstNumber("precipitation_probability_max")?.roundToInt(),
                uvMax = daily.firstNumber("uv_index_max"),
                pressureHpa = current.number("pressure_msl"),
                cloudPercent = current.number("cloud_cover")?.roundToInt(),
                visibilityM = current.number("visibility")
            )
        )
    }

    private fun JSONObject.number(key: String): Double? =
        optDouble(key, Double.NaN).takeIf { !it.isNaN() }

    private fun JSONObject?.firstNumber(key: String): Double? =
        this?.optJSONArray(key)?.optDouble(0)?.takeIf { !it.isNaN() }

    private data class AirSnapshot(
        val pm25: Double?,
        val pm10: Double?,
        val usAqi: Int?,
        val station: AirStation? = null,
        val gases: Map<Pollutant, Double> = emptyMap()
    )

    private fun fetchStationAir(lat: Double, lon: Double): AirSnapshot? {
        if (!Air4Thai.covers(lat, lon)) return null
        val now = LocalDateTime.now(Air4Thai.ZONE)
        val station = getJson(Air4Thai.FEED_URL)?.let { Air4Thai.nearest(it, lat, lon, now) } ?: return null
        val hour = getJson(Air4Thai.historyUrl(station.id, now.toLocalDate()))
            ?.let { Air4Thai.latestHour(it, now) }
        return AirSnapshot(
            pm25 = hour?.first ?: station.dayMean,
            pm10 = null,
            usAqi = null,
            station = AirStation(
                nameTh = station.nameTh,
                nameEn = station.nameEn,
                time = hour?.second ?: station.time,
                isDayMean = hour == null,
                dayMean = station.dayMean,
                distanceKm = station.distanceKm,
                thaiAqi = station.thaiAqi,
                gases = station.gases
            )
        )
    }

    private fun fetchModelAir(lat: Double, lon: Double): AirSnapshot? {
        val url =
            "https://air-quality-api.open-meteo.com/v1/air-quality?latitude=$lat&longitude=$lon&current=pm2_5,pm10,us_aqi,ozone,carbon_monoxide,nitrogen_dioxide,sulphur_dioxide&timezone=auto"
        val json = getJson(url) ?: return null
        val current = json.optJSONObject("current") ?: return null
        val pm25 = current.optDouble("pm2_5", Double.NaN).takeIf { !it.isNaN() }
        val pm10 = current.optDouble("pm10", Double.NaN).takeIf { !it.isNaN() }
        val aqi = if (current.has("us_aqi")) current.optInt("us_aqi") else null
        val gases = Pollutant.entries.mapNotNull { gas -> current.number(gas.modelKey)?.let { gas to it } }.toMap()
        return AirSnapshot(pm25 = pm25, pm10 = pm10, usAqi = aqi, gases = gases)
    }

    private data class PrayerSnapshot(
        val entries: List<PrayerTimeEntry>,
        val hijriLabel: String,
        val hijriLabelTh: String
    )

    private fun fetchPrayerTimes(lat: Double, lon: Double): PrayerSnapshot? {
        val dateStr = LocalDate.now().format(DateTimeFormatter.ofPattern("dd-MM-yyyy", Locale.US))
        val url =
            "https://api.aladhan.com/v1/timings/$dateStr?latitude=$lat&longitude=$lon&method=11"
        val json = getJson(url) ?: return null
        val data = json.optJSONObject("data") ?: return null
        val timings = data.optJSONObject("timings") ?: return null

        val mapping = listOf(
            PrayerKey.FAJR to "Fajr",
            PrayerKey.SUNRISE to "Sunrise",
            PrayerKey.DHUHR to "Dhuhr",
            PrayerKey.ASR to "Asr",
            PrayerKey.MAGHRIB to "Maghrib",
            PrayerKey.ISHA to "Isha"
        )
        val entries = mapping.mapNotNull { (key, field) ->
            val raw = timings.optString(field).substringBefore(" ").trim()
            val parts = raw.split(":")
            if (parts.size != 2) return@mapNotNull null
            val h = parts[0].toIntOrNull() ?: return@mapNotNull null
            val m = parts[1].toIntOrNull() ?: return@mapNotNull null
            PrayerTimeEntry(
                key = key,
                timeText = String.format(Locale.US, "%02d:%02d", h, m),
                minutesOfDay = h * 60 + m
            )
        }

        val hijriObj = data.optJSONObject("date")?.optJSONObject("hijri")
        val hijriDay = hijriObj?.optString("day").orEmpty()
        val hijriMonth = hijriObj?.optJSONObject("month")?.optString("en").orEmpty()
        val hijriYear = hijriObj?.optString("year").orEmpty()
        val hijriLabel = listOf(hijriDay, hijriMonth, hijriYear)
            .filter { it.isNotBlank() }
            .joinToString(" ")
        val monthNumber = hijriObj?.optJSONObject("month")?.optInt("number") ?: 0

        return PrayerSnapshot(
            entries = entries,
            hijriLabel = hijriLabel,
            hijriLabelTh = thaiHijriLabel(hijriDay, monthNumber, hijriYear)
        )
    }

    private val THAI_HIJRI_MONTHS = listOf(
        "มุฮัรรอม", "เศาะฟัร", "เราะบีอุลเอาวัล", "เราะบีอุษษานี", "ญุมาดัลอูลา", "ญุมาดัษษานียะฮ์",
        "เราะญับ", "ชะอ์บาน", "เราะมะฎอน", "เชาวาล", "ซุลเกาะอ์ดะฮ์", "ซุลฮิจญะฮ์"
    )

    /** "23 เราะญับ 1448"; empty when the month is not one of the twelve. [day] may come as "03". */
    internal fun thaiHijriLabel(day: String, month: Int, year: String): String {
        val name = THAI_HIJRI_MONTHS.getOrNull(month - 1) ?: return ""
        val number = day.toIntOrNull() ?: return ""
        return listOf(number.toString(), name, year).filter { it.isNotBlank() }.joinToString(" ")
    }

    private fun getJson(urlString: String): JSONObject? {
        return runCatching {
            val conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                requestMethod = "GET"
                setRequestProperty("User-Agent", "Muslim Auto/1.0")
            }
            try {
                if (conn.responseCode !in 200..299) return@runCatching null
                val body = conn.inputStream.bufferedReader().use { it.readText() }
                JSONObject(body)
            } finally {
                conn.disconnect()
            }
        }.getOrNull()
    }

    private fun formatCoords(lat: Double, lon: Double): String {
        return String.format(Locale.US, "%.2f°, %.2f°", lat, lon)
    }
}
