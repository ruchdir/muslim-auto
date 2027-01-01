package com.ruchdir.muslimauto.home

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.sin

class VoicePitchTest {

    /** A voice-like tone: a fundamental with two weaker harmonics, as a 16-bit mono WAV. */
    private fun wav(hz: Double, sampleRate: Int = 22050, seconds: Double = 1.5): ByteArray {
        val frames = (sampleRate * seconds).toInt()
        val buffer = ByteBuffer.allocate(44 + frames * 2).order(ByteOrder.LITTLE_ENDIAN)
        buffer.put("RIFF".toByteArray()).putInt(36 + frames * 2).put("WAVE".toByteArray())
        buffer.put("fmt ".toByteArray()).putInt(16).putShort(1).putShort(1)
        buffer.putInt(sampleRate).putInt(sampleRate * 2).putShort(2).putShort(16)
        buffer.put("data".toByteArray()).putInt(frames * 2)
        for (i in 0 until frames) {
            val t = 2 * PI * hz * i / sampleRate
            val value = 6000 * sin(t) + 3000 * sin(2 * t) + 1500 * sin(3 * t)
            buffer.putShort(value.toInt().toShort())
        }
        return buffer.array()
    }

    @Test
    fun measuresThePitchOfLowAndHighVoices() {
        assertEquals(115f, VoicePitch.medianPitchHz(wav(115.0))!!, 3f)
        assertEquals(215f, VoicePitch.medianPitchHz(wav(215.0))!!, 5f)
        assertNull(VoicePitch.medianPitchHz(ByteArray(10)))
    }

    @Test
    fun oneVoiceBecomesClearlyDifferentForEachGender() {
        val male = VoicePitch.factorFor(215f, DuaVoiceGender.MALE)
        val female = VoicePitch.factorFor(215f, DuaVoiceGender.FEMALE)
        assertEquals(1f, female, 0f)
        assertTrue(male < 0.75f)
        assertTrue(VoicePitch.factorFor(115f, DuaVoiceGender.FEMALE) > 1.4f)
        assertEquals(1f, VoicePitch.factorFor(115f, DuaVoiceGender.MALE), 0f)
        assertEquals(1f, VoicePitch.factorFor(null, DuaVoiceGender.MALE), 0f)
    }
}
