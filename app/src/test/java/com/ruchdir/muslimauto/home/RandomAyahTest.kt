package com.ruchdir.muslimauto.home

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class RandomAyahTest {

    private val app = ApplicationProvider.getApplicationContext<Application>()

    @Test
    fun aRandomAyahStartsASurahEveryTimeItIsAskedFor() {
        QuranSurahRepository.stopPlayback()
        val random = Random(7)
        var last: Int? = null
        repeat(20) {
            QuranSurahRepository.playRandomAyah(app, random)
            val playing = QuranSurahRepository.state.value.playingSurahNumber
            assertTrue("no Surah was started", playing != null && playing in 1..114)
            assertTrue("the same Surah came up twice in a row", playing != last)
            last = playing
        }
        QuranSurahRepository.stopPlayback()
    }

    @Test
    fun anAyahIsFoundFromTheSavedTimings() {
        val reciter = QuranSurahUiState.BUILTIN_RECITERS.first()
        val timings = File(app.filesDir, "quran_karaoke_timings").apply { mkdirs() }
        File(timings, "r${reciter.qdcReciterId}_s112.json").writeText(
            """[{"verse_key":"112:1","timestamp_from":4000,"timestamp_to":7000},
                {"verse_key":"112:3","timestamp_from":11000,"timestamp_to":14000}]"""
        )

        assertEquals(11000, QuranKaraokeSyncRepository.verseStartMs(app, reciter, 112, 3))
    }
}
