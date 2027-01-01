package com.ruchdir.muslimauto.ui

import android.app.Application
import android.content.ComponentName
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.test.core.app.ApplicationProvider
import com.ruchdir.muslimauto.home.QuranSurahUiState
import com.ruchdir.muslimauto.ui.theme.DashBridgeTheme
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

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w400dp-h860dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class QuranReaderTafsirTest {

    @Test
    fun aSurahCanBeReadWithItsTafsirWithoutPlayingIt() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        shadowOf(app.packageManager)
            .addActivityIfNotPresent(ComponentName(app, ComponentActivity::class.java))
        // The meaning off, so that the commentary after the last Ayah is on the first screen.
        ReaderView(translation = false, tafsir = true).save(app)
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        activity.setContent {
            DashBridgeTheme {
                ActivityOverlayRoot {
                    QuranSurahKaraokeDialog(
                        surahState = QuranSurahUiState(),
                        isThai = true,
                        browseSurah = 112,
                        onDismiss = {}
                    )
                }
            }
        }
        repeat(60) {
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(50))
            Thread.sleep(20)
        }
        val view = activity.window.decorView
        val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bitmap))
        val folder = File("build/reports/car-layout-preview").apply { mkdirs() }
        FileOutputStream(File(folder, "phone_reader_tafsir.png")).use {
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
        }
    }
}
