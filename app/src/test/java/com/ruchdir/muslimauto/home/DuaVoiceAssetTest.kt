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
 * Verifies that all bundled studio Male/Female Du'a voice assets (Arabic, Thai, English)
 * are packaged in APK assets and that DuaRepository voice preferences persist cleanly.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class DuaVoiceAssetTest {

    @Test
    fun bundledStudioDuaClips_existForAllStudioDuasAndAdhanClips() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val langs = listOf("ar", "th", "en")

        val studioDuas = DuaRepository.items.filter { it.hasBundledStudioAudio }
        assertTrue("Expected at least 2 studio Du'as", studioDuas.size >= 2)
        assertTrue("Expected Morning/Evening Adhkar expansion (>= 6 items)", DuaRepository.items.size >= 6)

        for (dua in studioDuas) {
            for (gender in DuaVoiceGender.entries) {
                for (lang in langs) {
                    val path = DuaRepository.studioAssetPath(dua.id, lang, gender)
                    assertTrue("Missing bundled studio clip: $path", DuaRepository.assetExists(app, path))
                    val size = app.assets.open(path).use { it.readBytes().size }
                    assertTrue("Bundled studio clip too small ($size bytes): $path", size > 4096)
                }
            }
        }

        for (adhanFile in listOf("adhan_audio/adhan_short.m4a", "adhan_audio/adhan_full.m4a")) {
            assertTrue("Missing bundled offline Adhan: $adhanFile", DuaRepository.assetExists(app, adhanFile))
            val size = app.assets.open(adhanFile).use { it.readBytes().size }
            assertTrue("Bundled Adhan too small ($size bytes): $adhanFile", size > 20_000)
        }

        assertEquals("morning_adhkar", DuaRepository.recommendedDuaId(hourOfDay = 7))
        assertEquals("evening_adhkar", DuaRepository.recommendedDuaId(hourOfDay = 17))
        assertEquals("rain_dua", DuaRepository.recommendedDuaId(hourOfDay = 12, weatherCode = 61))
    }

    @Test
    fun duaVoiceConfig_persistsGenderAndEngineSelections() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        DuaRepository.setVoiceGender(app, DuaVoiceGender.FEMALE)
        DuaRepository.setVoiceEngine(app, DuaVoiceEngine.SYSTEM_TTS)

        assertEquals(DuaVoiceGender.FEMALE, DuaRepository.voiceConfig.value.gender)
        assertEquals(DuaVoiceEngine.SYSTEM_TTS, DuaRepository.voiceConfig.value.engine)

        DuaRepository.setVoiceGender(app, DuaVoiceGender.MALE)
        DuaRepository.setVoiceEngine(app, DuaVoiceEngine.STUDIO_NATURAL)

        assertEquals(DuaVoiceGender.MALE, DuaRepository.voiceConfig.value.gender)
        assertEquals(DuaVoiceEngine.STUDIO_NATURAL, DuaRepository.voiceConfig.value.engine)
    }
}
