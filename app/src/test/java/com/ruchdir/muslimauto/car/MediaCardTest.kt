package com.ruchdir.muslimauto.car

import android.graphics.Bitmap
import androidx.test.core.app.ApplicationProvider
import com.ruchdir.muslimauto.home.MediaCover
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.io.FileOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class MediaCardTest {

    @Test
    fun theCardListsRecentFavouriteAndAllSurahs() {
        val service = Robolectric.buildService(MuslimAutoMediaService::class.java).create().get()
        val root = service.children(MuslimAutoMediaService.ROOT_ID)
        assertEquals(3, root.size)
        assertTrue(root.all { it.isBrowsable })
        assertEquals(114, service.children(MuslimAutoMediaService.SURAHS_ID).size)
        // Ayat al-Kursi is a favourite from the start.
        val favorites = service.children(MuslimAutoMediaService.FAVORITES_ID)
        assertTrue(favorites.any { it.description.title.toString().endsWith("2:255") })
    }

    @Test
    fun theCoverNamesTheSurahOfTheTitle() {
        val app = ApplicationProvider.getApplicationContext<android.app.Application>()
        assertEquals(36, MediaCover.surahIn("36. Ya-Sin"))
        assertEquals(2, MediaCover.surahIn("Al-Baqarah 2:255"))
        assertEquals(0, MediaCover.surahIn("Some video"))
        val cover = MediaCover.forTitle(app, "36. Ya-Sin")
        val folder = File("build/reports/car-layout-preview").apply { mkdirs() }
        FileOutputStream(File(folder, "media_cover.png")).use { cover.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}
