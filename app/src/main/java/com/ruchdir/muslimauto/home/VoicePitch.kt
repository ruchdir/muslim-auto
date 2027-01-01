package com.ruchdir.muslimauto.home

import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.sqrt

/**
 * Makes the male and female choices audibly different even when the phone's text-to-speech has only
 * one voice for a language: the pitch of the synthesized clip is measured and, if it does not fit
 * the chosen gender, shifted during playback.
 */
object VoicePitch {
    private const val MALE_TARGET_HZ = 120f
    private const val MALE_HIGHEST_HZ = 145f
    private const val FEMALE_TARGET_HZ = 205f
    private const val FEMALE_LOWEST_HZ = 170f

    /** Playback pitch multiplier for a voice measured at [measuredHz]; 1 keeps the voice as it is. */
    fun factorFor(measuredHz: Float?, gender: DuaVoiceGender): Float {
        if (measuredHz == null || measuredHz <= 0f) return 1f
        return when {
            gender == DuaVoiceGender.MALE && measuredHz > MALE_HIGHEST_HZ ->
                (MALE_TARGET_HZ / measuredHz).coerceAtLeast(0.68f)
            gender == DuaVoiceGender.FEMALE && measuredHz < FEMALE_LOWEST_HZ ->
                (FEMALE_TARGET_HZ / measuredHz).coerceAtMost(1.45f)
            else -> 1f
        }
    }

    /** Median speaking pitch of a 16-bit PCM WAV file, or null when it cannot be measured. */
    fun medianPitchHz(file: File): Float? = runCatching { medianPitchHz(file.readBytes()) }.getOrNull()

    fun medianPitchHz(wav: ByteArray): Float? {
        if (wav.size < 44 || String(wav, 0, 4) != "RIFF" || String(wav, 8, 4) != "WAVE") return null
        val buffer = ByteBuffer.wrap(wav).order(ByteOrder.LITTLE_ENDIAN)
        var position = 12
        var channels = 0
        var sampleRate = 0
        var bits = 0
        var dataStart = -1
        var dataLength = 0
        while (position + 8 <= wav.size) {
            val id = String(wav, position, 4)
            val length = buffer.getInt(position + 4)
            if (id == "fmt " && position + 24 <= wav.size) {
                channels = buffer.getShort(position + 10).toInt()
                sampleRate = buffer.getInt(position + 12)
                bits = buffer.getShort(position + 22).toInt()
            } else if (id == "data") {
                dataStart = position + 8
                // Some engines leave the length unset while streaming the file.
                dataLength = if (length <= 0 || length > wav.size - dataStart) wav.size - dataStart else length
                break
            }
            if (length < 0) return null
            position += 8 + length + (length and 1)
        }
        if (dataStart < 0 || bits != 16 || channels < 1 || sampleRate < 8000) return null

        val frames = dataLength / (2 * channels)
        val samples = FloatArray(frames) { buffer.getShort(dataStart + it * 2 * channels).toFloat() }
        val window = sampleRate / 20
        val shortestLag = sampleRate / 400
        val longestLag = sampleRate / 65
        val pitches = ArrayList<Float>()
        val frame = FloatArray(window)
        var start = 0
        // Spread at most 80 windows over the clip, so long Du'a are measured just as quickly.
        val step = maxOf(window / 2, (frames - window) / 80)
        while (start + window <= frames) {
            var mean = 0f
            for (i in 0 until window) mean += samples[start + i]
            mean /= window
            var energy = 0f
            for (i in 0 until window) {
                frame[i] = samples[start + i] - mean
                energy += frame[i] * frame[i]
            }
            if (sqrt(energy / window) > 600f) {
                val scores = FloatArray(longestLag + 1)
                var best = 0f
                for (lag in shortestLag..minOf(longestLag, window - 1)) {
                    var sum = 0f
                    var a = 0f
                    var b = 0f
                    for (i in 0 until window - lag) {
                        sum += frame[i] * frame[i + lag]
                        a += frame[i] * frame[i]
                        b += frame[i + lag] * frame[i + lag]
                    }
                    val score = if (a > 0f && b > 0f) sum / sqrt(a * b) else 0f
                    scores[lag] = score
                    if (score > best) best = score
                }
                if (best > 0.6f) {
                    // The shortest strong repeat is the pitch; longer lags are its multiples.
                    var lag = shortestLag
                    while (lag < longestLag && scores[lag] < best * 0.9f) lag++
                    while (lag < longestLag && scores[lag + 1] > scores[lag]) lag++
                    pitches.add(sampleRate.toFloat() / lag)
                }
            }
            start += step
        }
        if (pitches.size < 3) return null
        pitches.sort()
        return pitches[pitches.size / 2]
    }
}
