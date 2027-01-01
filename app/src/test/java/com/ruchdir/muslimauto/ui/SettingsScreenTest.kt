package com.ruchdir.muslimauto.ui

import android.app.Application
import android.content.ComponentName
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.test.core.app.ApplicationProvider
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

/** Renders the settings screens to PNGs for visual inspection. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w400dp-h860dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SettingsScreenTest {

    @Test
    fun rendersTheTopicListAndTheNewScreens() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        shadowOf(app.packageManager)
            .addActivityIfNotPresent(ComponentName(app, ComponentActivity::class.java))
        for ((name, page) in listOf(
            "settings_home" to null,
            "settings_car" to SettingsPage.CAR
        )) {
            val controller = Robolectric.buildActivity(ComponentActivity::class.java).setup()
            val activity = controller.get()
            activity.setContent {
                DashBridgeTheme {
                    SettingsFrame(
                        title = "ตั้งค่า",
                        isThai = true,
                        page = page,
                        onOpen = {},
                        onBack = {},
                        onOpenAndroidAutoGuide = {}
                    ) { open ->
                        if (open == SettingsPage.CAR) CarMenuSettings(isThai = true)
                    }
                }
            }
            repeat(5) { shadowOf(Looper.getMainLooper()).idle() }
            val view = activity.window.decorView
            val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
            view.draw(Canvas(bitmap))
            val folder = File("build/reports/car-layout-preview").apply { mkdirs() }
            FileOutputStream(File(folder, "$name.png")).use {
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
            }
            controller.pause().stop().destroy()
        }
    }
}
