package com.ruchdir.muslimauto.car

import com.ruchdir.muslimauto.home.PrayerKey
import com.ruchdir.muslimauto.home.PrayerTimeEntry
import com.ruchdir.muslimauto.update.AppUpdateChecker
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CarAutomationAndUpdateTest {

    private val samplePrayers = listOf(
        PrayerTimeEntry(PrayerKey.FAJR, "05:00", 5 * 60),
        PrayerTimeEntry(PrayerKey.SUNRISE, "06:15", 6 * 60 + 15),
        PrayerTimeEntry(PrayerKey.DHUHR, "12:20", 12 * 60 + 20),
        PrayerTimeEntry(PrayerKey.ASR, "15:40", 15 * 60 + 40),
        PrayerTimeEntry(PrayerKey.MAGHRIB, "18:05", 18 * 60 + 5),
        PrayerTimeEntry(PrayerKey.ISHA, "19:20", 19 * 60 + 20)
    )

    @Test
    fun `evaluatePrayerAlert fires within lead window for fard prayers`() {
        val alert = CarAutomationManager.evaluatePrayerAlert(
            entries = samplePrayers,
            nowMinutes = 15 * 60 + 35, // 5 min before Asr (15:40)
            leadMinutes = 5,
            alreadyAlertedKeys = emptySet(),
            dateKey = "2026-12-29"
        )
        assertNotNull(alert)
        assertEquals(PrayerKey.ASR, alert!!.prayerKey)
        assertEquals("15:40", alert.timeLabel)
        assertEquals(5, alert.minutesRemaining)
    }

    @Test
    fun `evaluatePrayerAlert skips Sunrise and already alerted prayers`() {
        val sunriseAlert = CarAutomationManager.evaluatePrayerAlert(
            entries = samplePrayers,
            nowMinutes = 6 * 60 + 13, // 2 min before Sunrise
            leadMinutes = 5,
            alreadyAlertedKeys = emptySet(),
            dateKey = "2026-12-29"
        )
        assertNull("Sunrise is not a fard prayer and should not trigger alert", sunriseAlert)

        val duplicateAlert = CarAutomationManager.evaluatePrayerAlert(
            entries = samplePrayers,
            nowMinutes = 15 * 60 + 38,
            leadMinutes = 5,
            alreadyAlertedKeys = setOf("2026-12-29_ASR"),
            dateKey = "2026-12-29"
        )
        assertNull("Already alerted prayer must not fire again on the same day", duplicateAlert)
    }

    @Test
    fun `evaluatePrayerAlert returns null outside lead window`() {
        val tooEarly = CarAutomationManager.evaluatePrayerAlert(
            entries = samplePrayers,
            nowMinutes = 15 * 60 + 20, // 20 min before Asr
            leadMinutes = 5,
            alreadyAlertedKeys = emptySet(),
            dateKey = "2026-12-29"
        )
        assertNull(tooEarly)

        val tooLate = CarAutomationManager.evaluatePrayerAlert(
            entries = samplePrayers,
            nowMinutes = 15 * 60 + 45, // 5 min past Asr
            leadMinutes = 5,
            alreadyAlertedKeys = emptySet(),
            dateKey = "2026-12-29"
        )
        assertNull(tooLate)
    }

    @Test
    fun `DrivingSafetyState isOverSpeedLimit respects toggle, GPS fix, and threshold`() {
        val disabled = DrivingSafetyState(
            speedKmh = 140,
            hasGpsFix = true,
            speedLimitAlertEnabled = false,
            speedLimitKmh = 120
        )
        assertFalse(disabled.isOverSpeedLimit)

        val noFix = DrivingSafetyState(
            speedKmh = 140,
            hasGpsFix = false,
            speedLimitAlertEnabled = true,
            speedLimitKmh = 120
        )
        assertFalse(noFix.isOverSpeedLimit)

        val belowLimit = DrivingSafetyState(
            speedKmh = 119,
            hasGpsFix = true,
            speedLimitAlertEnabled = true,
            speedLimitKmh = 120
        )
        assertFalse(belowLimit.isOverSpeedLimit)

        val overLimit = DrivingSafetyState(
            speedKmh = 125,
            hasGpsFix = true,
            speedLimitAlertEnabled = true,
            speedLimitKmh = 120
        )
        assertTrue(overLimit.isOverSpeedLimit)
    }

    @Test
    fun `AppUpdateChecker compares semantic versions accurately`() {
        assertTrue(AppUpdateChecker.isNewerVersion("v1.0.9", "1.0.8"))
        assertTrue(AppUpdateChecker.isNewerVersion("v1.1.0", "1.0.9"))
        assertTrue(AppUpdateChecker.isNewerVersion("v2.0.0", "1.9.9"))
        assertFalse(AppUpdateChecker.isNewerVersion("v1.0.8", "1.0.8"))
        assertFalse(AppUpdateChecker.isNewerVersion("1.0.8", "v1.0.8"))
        assertFalse(AppUpdateChecker.isNewerVersion("v1.0.7", "1.0.8"))
        assertFalse(AppUpdateChecker.isNewerVersion("", "1.0.8"))
    }

    @Test
    fun `AppUpdateChecker selects arm64 APK on arm64 devices and universal otherwise`() {
        val sampleJson = """
            {
              "tag_name": "v1.0.9",
              "name": "Muslim Auto v1.0.9",
              "body": "Smaller APK & automation",
              "html_url": "https://github.com/ruchdir/muslim-auto/releases/tag/v1.0.9",
              "assets": [
                {
                  "name": "muslimauto-v1.0.9-universal-release.apk",
                  "browser_download_url": "https://example.com/universal.apk",
                  "size": 255000000
                },
                {
                  "name": "muslimauto-v1.0.9-arm64-release.apk",
                  "browser_download_url": "https://example.com/arm64.apk",
                  "size": 74000000
                }
              ]
            }
        """.trimIndent()

        val arm64Pick = AppUpdateChecker.parseReleaseJson(sampleJson, arrayOf("arm64-v8a", "armeabi-v7a"))
        assertNotNull(arm64Pick)
        assertEquals("muslimauto-v1.0.9-arm64-release.apk", arm64Pick!!.apkName)
        assertEquals("https://example.com/arm64.apk", arm64Pick.apkDownloadUrl)

        val x86Pick = AppUpdateChecker.parseReleaseJson(sampleJson, arrayOf("x86_64"))
        assertNotNull(x86Pick)
        assertEquals("muslimauto-v1.0.9-universal-release.apk", x86Pick!!.apkName)
        assertEquals("https://example.com/universal.apk", x86Pick.apkDownloadUrl)
    }
}
