package com.ruchdir.muslimauto.home

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Verifies that the bundled offline Qur'an dataset loads cleanly regardless of whether AGP/aapt2
 * unpacks quran_verses_th_en.tsv.gz -> quran_verses_th_en.tsv or preserves the .gz asset, ensuring
 * Fullscreen Karaoke opens instantaneously without spinning forever.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class OfflineQuranPackTest {

    @Test
    fun offlinePack_loadsAll114SurahsAndAll6236Verses() {
        val app = ApplicationProvider.getApplicationContext<Application>()

        val fatihah = QuranRepository.getSurahVersesOffline(app, 1)
        assertEquals("Al-Fatihah must have 7 verses", 7, fatihah.size)
        assertEquals("1:1", fatihah.first().verseKey)
        assertTrue("Arabic text must be non-empty", fatihah.first().arabic.isNotBlank())
        assertTrue("Thai translation must be non-empty", fatihah.first().translationTh.isNotBlank())
        assertTrue("Arabic words must be tokenized for karaoke", fatihah.first().words.size >= 4)

        val yasin = QuranRepository.getSurahVersesOffline(app, 36)
        assertEquals("Ya-Sin must have 83 verses", 83, yasin.size)

        var totalVerses = 0
        for (surah in 1..114) {
            val verses = QuranRepository.getSurahVersesOffline(app, surah)
            assertTrue("Surah $surah must not be empty", verses.isNotEmpty())
            totalVerses += verses.size
        }
        assertEquals("Complete Qur'an pack must contain 6,236 verses", 6236, totalVerses)
    }
}
