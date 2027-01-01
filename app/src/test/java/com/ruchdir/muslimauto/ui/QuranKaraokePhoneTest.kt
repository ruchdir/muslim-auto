package com.ruchdir.muslimauto.ui

import android.app.Application
import android.content.ComponentName
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.test.core.app.ApplicationProvider
import com.ruchdir.muslimauto.home.QuranKaraokeSyncRepository
import com.ruchdir.muslimauto.home.QuranSurahUiState
import com.ruchdir.muslimauto.ui.theme.DashBridgeTheme
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.io.FileOutputStream
import java.time.Duration
import kotlin.math.abs

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w400dp-h860dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class QuranKaraokePhoneTest {

    /**
     * One test for both openings: Compose keeps its frame clock from one Robolectric test to the
     * next, so a second test in the same process draws nothing.
     */
    @Test
    fun openingPartWayThroughASurahShowsTheAyahBeingRecited() {
        // The first opening, where the verses arrive after the page is already up.
        assertRecitedWordShown(surah = 18, loadedFirst = false, name = "phone_karaoke_first_open")
        // Opening again, with the verses already loaded.
        assertRecitedWordShown(surah = 36, loadedFirst = true, name = "phone_karaoke")
    }

    private fun assertRecitedWordShown(surah: Int, loadedFirst: Boolean, name: String) {
        val app = ApplicationProvider.getApplicationContext<Application>()
        shadowOf(app.packageManager)
            .addActivityIfNotPresent(ComponentName(app, ComponentActivity::class.java))
        // Paused, so that no later change of Ayah can scroll the list for us.
        val state = QuranSurahUiState(
            playingSurahNumber = surah,
            positionMs = 400_000,
            durationMs = 900_000,
            isPaused = true
        )
        fun settle() = repeat(20) {
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(50))
            Thread.sleep(20)
        }
        if (loadedFirst) {
            QuranKaraokeSyncRepository.ensureLoaded(app, surah, state.activeReciter)
            var waited = 0
            while (QuranKaraokeSyncRepository.data.value.verses.isEmpty() && waited++ < 200) Thread.sleep(20)
        }

        // Saved word meanings, so the word-by-word layout is drawn without a network.
        val saved = org.json.JSONObject()
        com.ruchdir.muslimauto.home.QuranRepository.getSurahVersesOffline(app, surah).forEach { verse ->
            val words = org.json.JSONArray()
            verse.words.forEach { words.put(org.json.JSONObject().put("arabic", it).put("translation", "meaning")) }
            saved.put(verse.verseKey, words)
        }
        File(app.filesDir, "quran_words").apply { mkdirs() }.resolve("$surah.json").writeText(saved.toString())

        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        activity.setContent {
            DashBridgeTheme {
                ActivityOverlayRoot {
                    QuranSurahKaraokeDialog(surahState = state, isThai = true, onDismiss = {})
                }
            }
        }
        repeat(3) { settle() }

        val view = activity.window.decorView
        val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bitmap))
        val folder = File("build/reports/car-layout-preview").apply { mkdirs() }
        FileOutputStream(File(folder, "$name.png")).use {
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
        }
        val pixels = IntArray(bitmap.width * bitmap.height)
        bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
        // Only the word being recited is drawn in gold.
        val gold = pixels.count {
            abs(Color.red(it) - Color.red(GOLD)) < 24 &&
                abs(Color.green(it) - Color.green(GOLD)) < 24 &&
                abs(Color.blue(it) - Color.blue(GOLD)) < 24
        }
        assertTrue("$name: the recited word is not on screen ($gold gold pixels)", gold > 50)
    }

    private companion object {
        const val GOLD = 0xFFF2C94C.toInt()
    }
}
