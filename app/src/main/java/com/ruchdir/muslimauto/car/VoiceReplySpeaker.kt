package com.ruchdir.muslimauto.car

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Handler
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import java.util.Locale

/** Says a short answer aloud. The microphone must stay closed until it has finished. */
internal interface VoiceReply {
    fun warmUp(context: Context)

    /** [onFinished] runs once on the main thread; false means nothing could be said. */
    fun say(context: Context, text: String, locale: Locale, onFinished: (spoken: Boolean) -> Unit)

    /** Cuts the answer short without calling back. */
    fun stop()

    fun shutdown()
}

internal class TextToSpeechReply(private val handler: Handler) : VoiceReply {

    private var engine: TextToSpeech? = null
    private var ready = false
    private var waiting: Request? = null
    private var sequence = 0

    private class Request(
        val context: Context,
        val id: String,
        val text: String,
        val locale: Locale,
        val onFinished: (Boolean) -> Unit
    )

    private var focus: Pair<AudioManager, AudioFocusRequest>? = null

    /** An engine that never answers must not leave the driver waiting for the microphone. */
    private val giveUp = Runnable { finish(waiting?.id, spoken = false) }

    // Navigation guidance is heard over the car speakers whatever the car is playing from.
    private val attributes: AudioAttributes by lazy {
        AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE)
            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
            .build()
    }

    override fun warmUp(context: Context) {
        if (engine != null) return
        engine = runCatching {
            TextToSpeech(context.applicationContext) { status ->
                handler.post { onReady(status == TextToSpeech.SUCCESS) }
            }
        }.getOrNull()
    }

    override fun say(context: Context, text: String, locale: Locale, onFinished: (spoken: Boolean) -> Unit) {
        stop()
        waiting = Request(context.applicationContext, "wake-reply-${++sequence}", text, locale, onFinished)
        handler.postDelayed(giveUp, TIMEOUT_MS)
        warmUp(context)
        when {
            engine == null -> finish(waiting?.id, spoken = false)
            ready -> speakWaiting()
        }
    }

    override fun stop() {
        handler.removeCallbacks(giveUp)
        waiting = null
        runCatching { engine?.stop() }
        releaseFocus()
    }

    override fun shutdown() {
        stop()
        runCatching { engine?.shutdown() }
        engine = null
        ready = false
    }

    private fun onReady(success: Boolean) {
        val tts = engine ?: return
        if (!success) {
            finish(waiting?.id, spoken = false)
            shutdown()
            return
        }
        ready = true
        runCatching { tts.setAudioAttributes(attributes) }
        tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) = Unit

            override fun onDone(utteranceId: String?) {
                handler.post { finish(utteranceId, spoken = true) }
            }

            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {
                handler.post { finish(utteranceId, spoken = false) }
            }
        })
        speakWaiting()
    }

    private fun speakWaiting() {
        val request = waiting ?: return
        val tts = engine ?: return
        val language = runCatching { tts.setLanguage(request.locale) }.getOrDefault(TextToSpeech.LANG_NOT_SUPPORTED)
        if (language < TextToSpeech.LANG_AVAILABLE) {
            finish(request.id, spoken = false)
            return
        }
        requestFocus(request.context)
        val queued = tts.speak(request.text, TextToSpeech.QUEUE_FLUSH, null, request.id)
        if (queued != TextToSpeech.SUCCESS) finish(request.id, spoken = false)
    }

    private fun finish(id: String?, spoken: Boolean) {
        val request = waiting?.takeIf { it.id == id } ?: return
        handler.removeCallbacks(giveUp)
        waiting = null
        releaseFocus()
        request.onFinished(spoken)
    }

    private fun requestFocus(context: Context) {
        val audio = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
        val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
            .setAudioAttributes(attributes)
            .build()
        audio.requestAudioFocus(request)
        focus = audio to request
    }

    private fun releaseFocus() {
        focus?.let { (audio, request) -> audio.abandonAudioFocusRequest(request) }
        focus = null
    }

    private companion object {
        const val TIMEOUT_MS = 4_000L
    }
}
