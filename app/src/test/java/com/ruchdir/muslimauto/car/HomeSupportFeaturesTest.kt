package com.ruchdir.muslimauto.car

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.ruchdir.muslimauto.browser.WebAdBlockManager
import com.ruchdir.muslimauto.home.AirQualityLevel
import com.ruchdir.muslimauto.home.AmbientDashboardState
import com.ruchdir.muslimauto.home.HifzLoopMode
import com.ruchdir.muslimauto.home.NearbyPlaceCategory
import com.ruchdir.muslimauto.home.NearbyPlacesRepository
import com.ruchdir.muslimauto.home.PrayerKey
import com.ruchdir.muslimauto.home.PrayerTimeEntry
import com.ruchdir.muslimauto.home.QuranSurahRepository
import com.ruchdir.muslimauto.home.QuranSurahUiState
import com.ruchdir.muslimauto.state.BackupRestoreManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.ZoneId
import java.time.ZonedDateTime

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class HomeSupportFeaturesTest {

    private lateinit var app: Application

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        WebAdBlockManager.init(app)
        NightDimmerManager.init(app)
    }


    @Test
    fun webAdBlockManager_blocksAdNetworks_andPreservesYoutubeVideoStreams() {
        WebAdBlockManager.setAdBlockEnabled(true)

        assertTrue(WebAdBlockManager.shouldBlockUrl("https://googleads.g.doubleclick.net/pagead/ads", isMainFrame = false))
        assertTrue(WebAdBlockManager.shouldBlockUrl("https://pagead2.googlesyndication.com/pagead/js/adsbygoogle.js", isMainFrame = false))
        assertTrue(WebAdBlockManager.shouldBlockUrl("https://cdn.popads.net/pop.js", isMainFrame = false))

        // Must never block main-frame navigation or actual YouTube media streams
        assertFalse(WebAdBlockManager.shouldBlockUrl("https://m.youtube.com/watch?v=dQw4w9WgXcQ", isMainFrame = true))
        assertFalse(WebAdBlockManager.shouldBlockUrl("https://rr3---sn-npoe7n7z.googlevideo.com/videoplayback?id=123", isMainFrame = false))
    }

    @Test
    fun nearbyPlacesRepository_parsesAndSortsOverpassResultsByDistance() {
        val sampleJson = """
            {
              "elements": [
                {
                  "type": "node",
                  "id": 101,
                  "lat": 13.7800,
                  "lon": 100.6900,
                  "tags": { "name:th": "มัสยิดไกลกว่า", "amenity": "place_of_worship" }
                },
                {
                  "type": "way",
                  "id": 102,
                  "center": { "lat": 13.7710, "lon": 100.6850 },
                  "tags": { "name": "มัสยิดใกล้ที่สุด", "addr:street": "ถนนรามคำแหง" }
                }
              ]
            }
        """.trimIndent()

        val places = NearbyPlacesRepository.parseOverpassPlaces(
            jsonString = sampleJson,
            category = NearbyPlaceCategory.MOSQUE,
            originLat = 13.7704,
            originLon = 100.6845
        )
        assertEquals(2, places.size)
        assertEquals("มัสยิดใกล้ที่สุด", places[0].name)
        assertTrue(places[0].distanceKm < places[1].distanceKm)
        assertTrue(places[0].formattedDistance(true).endsWith("ม."))
    }

    @Test
    fun nightDimmer_computesMaghribToFajrAlphaAccurately() {
        val prayers = listOf(
            PrayerTimeEntry(PrayerKey.FAJR, "05:15", 5 * 60 + 15),
            PrayerTimeEntry(PrayerKey.MAGHRIB, "18:05", 18 * 60 + 5)
        )
        val autoState = NightDimmerState(mode = NightDimmerMode.AUTO_MAGHRIB, dimPercent = 35)

        // Noon (12:00) -> 0f
        assertEquals(0f, NightDimmerManager.computeOverlayAlpha(autoState, 12 * 60, prayers), 0.001f)
        // After Maghrib (19:30) -> 0.35f
        assertEquals(0.35f, NightDimmerManager.computeOverlayAlpha(autoState, 19 * 60 + 30, prayers), 0.001f)
        // Before Fajr (04:45) -> 0.35f
        assertEquals(0.35f, NightDimmerManager.computeOverlayAlpha(autoState, 4 * 60 + 45, prayers), 0.001f)
    }

    @Test
    fun fridayKahfWindow_andHifzLoop_andAirQualityPending_workAsExpected() {
        val zone = ZoneId.of("Asia/Bangkok")
        // Thursday 19:00 -> inside Jumu'ah Kahf window
        assertTrue(QuranSurahUiState.isFridayKahfWindow(ZonedDateTime.of(2026, 12, 24, 19, 0, 0, 0, zone)))
        // Friday 13:30 -> inside Jumu'ah Kahf window
        assertTrue(QuranSurahUiState.isFridayKahfWindow(ZonedDateTime.of(2026, 12, 25, 13, 30, 0, 0, zone)))
        // Friday 20:00 -> after Maghrib, outside window
        assertFalse(QuranSurahUiState.isFridayKahfWindow(ZonedDateTime.of(2026, 12, 25, 20, 0, 0, 0, zone)))
        // Tuesday 10:00 -> outside window
        assertFalse(QuranSurahUiState.isFridayKahfWindow(ZonedDateTime.of(2026, 12, 29, 10, 0, 0, 0, zone)))

        QuranSurahRepository.setHifzLoopMode(HifzLoopMode.OFF)
        assertEquals(HifzLoopMode.LOOP_3X, QuranSurahRepository.cycleHifzLoopMode())
        assertEquals(HifzLoopMode.LOOP_INFINITE, QuranSurahRepository.cycleHifzLoopMode())
        assertEquals(HifzLoopMode.OFF, QuranSurahRepository.cycleHifzLoopMode())

        // Empty PM2.5 / AQI before first network fetch must report UNKNOWN ("รอข้อมูล"), never HAZARDOUS!
        val pendingAmbient = AmbientDashboardState(pm25 = null, usAqi = null)
        assertEquals(AirQualityLevel.UNKNOWN, pendingAmbient.airQualityLevel())
    }



    @Test
    fun backupRestoreManager_roundTripsSettingsAndExcludesSecrets() {
        val voicePrefs = app.getSharedPreferences("muslimauto_voice_prefs", Context.MODE_PRIVATE)
        voicePrefs.edit()
            .putString("wake_names", "บอส, boss")
            .putString("gemini_api_key", "AIzaSySuperSecretDoNotExport12345")
            .commit()

        val dimmerPrefs = app.getSharedPreferences("muslimauto_night_dimmer", Context.MODE_PRIVATE)
        dimmerPrefs.edit()
            .putString("dimmer_mode", "auto")
            .putInt("dimmer_percent", 42)
            .commit()

        val json = BackupRestoreManager.exportToJson(app)
        assertFalse("Exported backup must NEVER contain secret API keys", json.contains("AIzaSySuperSecret"))
        assertTrue(json.contains("บอส, boss"))

        // Wipe settings and restore
        dimmerPrefs.edit().clear().commit()
        val restoredCount = BackupRestoreManager.importFromJson(app, json).getOrThrow()
        assertTrue(restoredCount >= 2)
        assertEquals(NightDimmerMode.AUTO_MAGHRIB, NightDimmerManager.state.value.mode)
        assertEquals(42, NightDimmerManager.state.value.dimPercent)
    }

}
