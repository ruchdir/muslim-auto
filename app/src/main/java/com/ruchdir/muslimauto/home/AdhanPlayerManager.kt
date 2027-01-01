package com.ruchdir.muslimauto.home

import android.content.Context
import android.media.MediaPlayer
import android.os.Handler
import android.os.Looper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class AdhanAudioMode(val id: String) {
    OFF("off"),
    SHORT("short"),
    FULL("full");

    companion object {
        fun fromId(raw: String?): AdhanAudioMode =
            entries.firstOrNull { it.id == raw } ?: SHORT
    }
}

data class AdhanPlaybackState(
    val isPlaying: Boolean = false,
    val mode: AdhanAudioMode = AdhanAudioMode.SHORT,
    val prayerLabel: String = ""
)

/**
 * Plays 100% offline bundled Makkah Adhan audio (`assets/adhan_audio/adhan_short.m4a`
 * or `adhan_full.m4a`), automatically pausing/ducking active Qur'an Surah,
 * or external car audio and restoring playback cleanly once the Adhan finishes.
 */
object AdhanPlayerManager {

    private const val FOCUS_OWNER_ID = "adhan_player"
    private val mainHandler = Handler(Looper.getMainLooper())

    private val _state = MutableStateFlow(AdhanPlaybackState())
    val state: StateFlow<AdhanPlaybackState> = _state.asStateFlow()

    private var mediaPlayer: MediaPlayer? = null
    private var pausedSurahForAdhan = false
    private var resumeContextRef: Context? = null

    fun playAdhan(
        context: Context,
        mode: AdhanAudioMode,
        prayerLabel: String = "Adhan",
        autoPauseAndResumeMedia: Boolean = true
    ) {
        if (mode == AdhanAudioMode.OFF) return
        val app = context.applicationContext
        resumeContextRef = app

        // Stop any existing Adhan without restoring yet if re-triggered
        releasePlayerOnly()

        val assetPath = when (mode) {
            AdhanAudioMode.SHORT -> "adhan_audio/adhan_short.m4a"
            AdhanAudioMode.FULL -> "adhan_audio/adhan_full.m4a"
            AdhanAudioMode.OFF -> return
        }

        if (autoPauseAndResumeMedia) {
            // Short clips are not resumed afterwards, but they must not play over the Adhan.
            DuaRepository.stopSpeaking()
            QuranRepository.stopAudio()
            val surahState = QuranSurahRepository.state.value
            if (surahState.playingSurahNumber != null && !surahState.isPaused) {
                pausedSurahForAdhan = true
                QuranSurahRepository.pausePlayback()
            }
        }

        CarAudioFocusManager.acquireFocus(
            context = app,
            ownerId = FOCUS_OWNER_ID,
            transient = true,
            title = "Adhan · $prayerLabel",
            subtitle = "Muslim Auto Prayer Call",
            callbacks = CarAudioFocusManager.FocusCallbacks(
                onStopRequested = { stopAdhan(restorePausedMedia = false) },
                // Another app or a call took focus: don't start the Qur'an again over it.
                onPauseRequested = { stopAdhan(restorePausedMedia = false) },
                onDuckChanged = { ducked ->
                    val vol = if (ducked) 0.35f else 1.0f
                    runCatching { mediaPlayer?.setVolume(vol, vol) }
                }
            )
        )

        runCatching {
            app.assets.openFd(assetPath).use { afd ->
                val mp = MediaPlayer().apply {
                    setAudioAttributes(CarAudioFocusManager.mediaAudioAttributes)
                    setVolume(1.0f, 1.0f)
                    setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
                    setOnCompletionListener {
                        mainHandler.post { stopAdhan(restorePausedMedia = true) }
                    }
                    setOnErrorListener { _, _, _ ->
                        mainHandler.post { stopAdhan(restorePausedMedia = true) }
                        true
                    }
                    prepare()
                    start()
                }
                mediaPlayer = mp
                _state.value = AdhanPlaybackState(
                    isPlaying = true,
                    mode = mode,
                    prayerLabel = prayerLabel
                )
            }
        }.onFailure {
            stopAdhan(restorePausedMedia = true)
        }
    }

    fun togglePreview(context: Context, mode: AdhanAudioMode) {
        if (_state.value.isPlaying) {
            stopAdhan(restorePausedMedia = true)
        } else {
            val effective = if (mode == AdhanAudioMode.OFF) AdhanAudioMode.SHORT else mode
            playAdhan(context, effective, prayerLabel = "Preview", autoPauseAndResumeMedia = true)
        }
    }

    fun stopAdhan(restorePausedMedia: Boolean = true) {
        releasePlayerOnly()
        _state.value = AdhanPlaybackState(isPlaying = false)
        CarAudioFocusManager.releaseFocus(FOCUS_OWNER_ID)

        val shouldResumeSurah = pausedSurahForAdhan
        pausedSurahForAdhan = false

        if (restorePausedMedia) {
            val app = resumeContextRef
            mainHandler.postDelayed({
                if (shouldResumeSurah && app != null) {
                    QuranSurahRepository.resumePlayback(app)
                }
            }, 450L)
        }
    }

    private fun releasePlayerOnly() {
        val old = mediaPlayer
        mediaPlayer = null
        if (old != null) {
            runCatching { if (old.isPlaying) old.stop() }
            runCatching { old.release() }
        }
    }
}
