package com.ruchdir.muslimauto.home

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.car.app.CarContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/** Said instead of the raw error, which is in English and means nothing to a driver. */
fun nearbySearchFailed(isThai: Boolean): String =
    if (isThai) "ค้นหาไม่สำเร็จ ตรวจอินเทอร์เน็ตแล้วลองใหม่" else "Search failed. Check the internet, then try again"

enum class NearbyPlaceCategory(val id: String) {
    MOSQUE("mosque"),
    HALAL_FOOD("halal")
}

data class NearbyPlaceItem(
    val id: String,
    val name: String,
    val subtitle: String,
    val category: NearbyPlaceCategory,
    val latitude: Double,
    val longitude: Double,
    val distanceKm: Double
) {
    fun formattedDistance(isThai: Boolean): String {
        return if (distanceKm < 1.0) {
            val meters = (distanceKm * 1000.0).toInt().coerceAtLeast(50)
            if (isThai) "$meters ม." else "${meters} m"
        } else {
            val km = String.format(Locale.US, "%.1f", distanceKm)
            if (isThai) "$km กม." else "$km km"
        }
    }
}

data class NearbyPlacesUiState(
    val activeCategory: NearbyPlaceCategory = NearbyPlaceCategory.MOSQUE,
    val isLoading: Boolean = false,
    val mosques: List<NearbyPlaceItem> = emptyList(),
    val halalPlaces: List<NearbyPlaceItem> = emptyList(),
    val errorMessage: String? = null
) {
    fun items(category: NearbyPlaceCategory): List<NearbyPlaceItem> = when (category) {
        NearbyPlaceCategory.MOSQUE -> mosques
        NearbyPlaceCategory.HALAL_FOOD -> halalPlaces
    }

    val activeItems: List<NearbyPlaceItem>
        get() = items(activeCategory)
}

/**
 * Nearby mosques, and halal food from the OpenStreetMap Overpass API
 * with 1-tap turn-by-turn navigation handoff to Google Maps on both Android Auto and Phone.
 */
object NearbyPlacesRepository {

    private val OVERPASS_ENDPOINTS = listOf(
        "https://overpass-api.de/api/interpreter",
        "https://overpass.kumi.systems/api/interpreter"
    )

    /** Where each list was last searched from, so one tab moving on does not freshen another. */
    private val origins = java.util.concurrent.ConcurrentHashMap<NearbyPlaceCategory, Pair<Double, Double>>()

    private val _state = MutableStateFlow(NearbyPlacesUiState())
    val state: StateFlow<NearbyPlacesUiState> = _state.asStateFlow()

    fun selectCategory(category: NearbyPlaceCategory) {
        _state.update { it.copy(activeCategory = category, errorMessage = null) }
    }

    suspend fun searchNearby(
        category: NearbyPlaceCategory = _state.value.activeCategory,
        latitude: Double = AmbientDashboardRepository.state.value.latitude,
        longitude: Double = AmbientDashboardRepository.state.value.longitude,
        radiusMeters: Int = 15_000,
        forceRefresh: Boolean = false
    ): List<NearbyPlaceItem> = withContext(Dispatchers.IO) {
        _state.update { it.copy(activeCategory = category) }

        val existing = _state.value.items(category)
        val movedKm = origins[category]?.let { haversineKm(it.first, it.second, latitude, longitude) }
        if (!forceRefresh && existing.isNotEmpty() && movedKm != null && movedKm < 1.0) {
            return@withContext existing
        }

        _state.update { it.copy(isLoading = true, errorMessage = null) }

        val query = buildOverpassQuery(category, latitude, longitude, radiusMeters)
        var rawJson: String? = null
        var lastErr: String? = null

        for (endpoint in OVERPASS_ENDPOINTS) {
            val attempt = runCatching {
                val postData = "data=" + URLEncoder.encode(query, "UTF-8")
                val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    doOutput = true
                    connectTimeout = 8_000
                    readTimeout = 12_000
                    setRequestProperty("Content-Type", "application/x-www-form-urlencoded; charset=UTF-8")
                    setRequestProperty("User-Agent", "Muslim Auto/1.0")
                }
                try {
                    conn.outputStream.use { it.write(postData.toByteArray(Charsets.UTF_8)) }
                    if (conn.responseCode in 200..299) {
                        conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                    } else {
                        error("HTTP ${conn.responseCode}")
                    }
                } finally {
                    conn.disconnect()
                }
            }
            if (attempt.isSuccess && !attempt.getOrNull().isNullOrBlank()) {
                rawJson = attempt.getOrNull()
                break
            } else {
                lastErr = attempt.exceptionOrNull()?.message
            }
        }

        if (rawJson.isNullOrBlank()) {
            _state.update {
                it.copy(
                    isLoading = false,
                    errorMessage = lastErr ?: "Network unavailable"
                )
            }
            return@withContext emptyList()
        }

        val parsed = parseOverpassPlaces(rawJson, category, latitude, longitude)
        origins[category] = latitude to longitude
        _state.update {
            val done = it.copy(isLoading = false, errorMessage = null)
            when (category) {
                NearbyPlaceCategory.MOSQUE -> done.copy(mosques = parsed)
                NearbyPlaceCategory.HALAL_FOOD -> done.copy(halalPlaces = parsed)
            }
        }
        parsed
    }

    internal fun buildOverpassQuery(
        category: NearbyPlaceCategory,
        lat: Double,
        lon: Double,
        radiusMeters: Int
    ): String {
        val latStr = String.format(Locale.US, "%.5f", lat)
        val lonStr = String.format(Locale.US, "%.5f", lon)
        return when (category) {
            NearbyPlaceCategory.MOSQUE -> """
                [out:json][timeout:10];
                (
                  nwr["amenity"="place_of_worship"]["religion"="muslim"](around:$radiusMeters,$latStr,$lonStr);
                  nwr["building"="mosque"](around:$radiusMeters,$latStr,$lonStr);
                );
                out center 300;
            """.trimIndent()

            NearbyPlaceCategory.HALAL_FOOD -> """
                [out:json][timeout:10];
                (
                  nwr["diet:halal"="yes"](around:$radiusMeters,$latStr,$lonStr);
                  nwr["amenity"~"restaurant|cafe|fast_food"]["name"~"ฮาลาล|มุสลิม|Halal|Muslim",i](around:$radiusMeters,$latStr,$lonStr);
                );
                out center 300;
            """.trimIndent()

        }
    }

    internal fun parseOverpassPlaces(
        jsonString: String,
        category: NearbyPlaceCategory,
        originLat: Double,
        originLon: Double
    ): List<NearbyPlaceItem> {
        return runCatching {
            val root = JSONObject(jsonString)
            val elements = root.optJSONArray("elements") ?: return@runCatching emptyList()
            val results = mutableListOf<NearbyPlaceItem>()
            val seenKeys = HashSet<String>()

            for (i in 0 until elements.length()) {
                val el = elements.optJSONObject(i) ?: continue
                val center = el.optJSONObject("center")
                val pLat = when {
                    el.has("lat") -> el.optDouble("lat", Double.NaN)
                    center != null -> center.optDouble("lat", Double.NaN)
                    else -> Double.NaN
                }
                val pLon = when {
                    el.has("lon") -> el.optDouble("lon", Double.NaN)
                    center != null -> center.optDouble("lon", Double.NaN)
                    else -> Double.NaN
                }
                if (pLat.isNaN() || pLon.isNaN()) continue

                val tags = el.optJSONObject("tags")
                val rawName = tags?.optString("name:th")?.takeIf { it.isNotBlank() }
                    ?: tags?.optString("name")?.takeIf { it.isNotBlank() }
                    ?: tags?.optString("name:en")?.takeIf { it.isNotBlank() }
                    ?: when (category) {
                        NearbyPlaceCategory.MOSQUE -> "มัสยิด (Mosque)"
                        NearbyPlaceCategory.HALAL_FOOD -> "ร้านอาหารฮาลาล (Halal)"
                    }

                val dedupKey = "${rawName.lowercase(Locale.ROOT)}_${(pLat * 500).toInt()}_${(pLon * 500).toInt()}"
                if (!seenKeys.add(dedupKey)) continue

                val street = tags?.optString("addr:street").orEmpty()
                val district = tags?.optString("addr:subdistrict").orEmpty()
                    .ifBlank { tags?.optString("addr:district").orEmpty() }
                val cuisine = tags?.optString("cuisine").orEmpty().replace('_', ' ')
                val details = listOf(street, district, cuisine)
                val subtitle = details
                    .filter { it.isNotBlank() }
                    .joinToString(" · ")
                    .ifBlank {
                        when (category) {
                            NearbyPlaceCategory.MOSQUE -> "สถานที่ละหมาด"
                            NearbyPlaceCategory.HALAL_FOOD -> "อาหารฮาลาล"
                        }
                    }

                val distKm = haversineKm(originLat, originLon, pLat, pLon)
                results.add(
                    NearbyPlaceItem(
                        id = "${el.optString("type", "n")}_${el.optLong("id", i.toLong())}",
                        name = rawName,
                        subtitle = subtitle,
                        category = category,
                        latitude = pLat,
                        longitude = pLon,
                        distanceKm = distKm
                    )
                )
            }
            results.sortedBy { it.distanceKm }.take(40)
        }.getOrDefault(emptyList())
    }

    internal fun haversineKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val r = 6371.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = sin(dLat / 2).pow(2.0) +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLon / 2).pow(2.0)
        return 2.0 * r * atan2(sqrt(a), sqrt(1.0 - a))
    }

    /**
     * Hands off 1-tap turn-by-turn navigation directly to Android Auto's active navigation app
     * (Google Maps / Waze) via [CarContext.ACTION_NAVIGATE].
     */
    fun navigateOnCar(carContext: CarContext, place: NearbyPlaceItem) {
        val uri = Uri.parse(
            String.format(
                Locale.US,
                "geo:%.6f,%.6f?q=%.6f,%.6f(%s)",
                place.latitude,
                place.longitude,
                place.latitude,
                place.longitude,
                Uri.encode(place.name)
            )
        )
        val navIntent = Intent(CarContext.ACTION_NAVIGATE, uri)
        runCatching {
            carContext.startCarApp(navIntent)
        }.onFailure {
            launchPhoneNavigation(carContext, place)
        }
    }

    /**
     * Instant zero-wait Android Auto Google Maps search ("มัสยิดใกล้ฉัน" / "ร้านอาหารฮาลาล")
     * that works even before Overpass results load.
     */
    fun navigateQuickSearchOnCar(
        carContext: CarContext,
        category: NearbyPlaceCategory,
        isThai: Boolean
    ) {
        val q = when (category) {
            NearbyPlaceCategory.MOSQUE -> if (isThai) "มัสยิด" else "Mosque"
            NearbyPlaceCategory.HALAL_FOOD -> if (isThai) "ร้านอาหารฮาลาล" else "Halal restaurant"
        }
        val amb = AmbientDashboardRepository.state.value
        val uri = Uri.parse(
            String.format(Locale.US, "geo:%.5f,%.5f?q=%s", amb.latitude, amb.longitude, Uri.encode(q))
        )
        runCatching {
            carContext.startCarApp(Intent(CarContext.ACTION_NAVIGATE, uri))
        }.onFailure {
            launchPhoneQuickSearch(carContext, category, isThai)
        }
    }

    fun launchPhoneNavigation(context: Context, place: NearbyPlaceItem, walking: Boolean = false) {
        val mode = if (walking) "w" else "d"
        val gmapUri = Uri.parse(
            String.format(Locale.US, "google.navigation:q=%.6f,%.6f&mode=%s", place.latitude, place.longitude, mode)
        )
        val gmapIntent = Intent(Intent.ACTION_VIEW, gmapUri).apply {
            setPackage("com.google.android.apps.maps")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (runCatching { context.startActivity(gmapIntent) }.isSuccess) return

        val fallbackUri = Uri.parse(
            String.format(
                Locale.US,
                "https://www.google.com/maps/dir/?api=1&destination=%.6f,%.6f&travelmode=%s",
                place.latitude,
                place.longitude,
                if (walking) "walking" else "driving"
            )
        )
        runCatching {
            context.startActivity(
                Intent(Intent.ACTION_VIEW, fallbackUri).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            )
        }
    }

    fun launchPhoneQuickSearch(context: Context, category: NearbyPlaceCategory, isThai: Boolean) {
        val q = when (category) {
            NearbyPlaceCategory.MOSQUE -> if (isThai) "มัสยิดใกล้ฉัน" else "Mosque near me"
            NearbyPlaceCategory.HALAL_FOOD -> if (isThai) "ร้านอาหารฮาลาลใกล้ฉัน" else "Halal restaurant near me"
        }
        val uri = Uri.parse("geo:0,0?q=${Uri.encode(q)}")
        val intent = Intent(Intent.ACTION_VIEW, uri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (runCatching { context.startActivity(intent) }.isFailure) {
            val webUri = Uri.parse("https://www.google.com/maps/search/?api=1&query=${Uri.encode(q)}")
            runCatching {
                context.startActivity(
                    Intent(Intent.ACTION_VIEW, webUri).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                )
            }
        }
    }
}
