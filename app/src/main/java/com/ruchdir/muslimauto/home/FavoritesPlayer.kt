package com.ruchdir.muslimauto.home

import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.Job
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CoroutineScope
import android.os.Looper
import android.os.Handler
import android.content.Context
import android.media.MediaPlayer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Which favourite Ayah is being recited, if any. */
data class FavoritesPlayback(
    val verseKey: String? = null,
    val paused: Boolean = false,
    /** The words of the Ayah being recited, and the one the reciter is on, or -1. */
    val words: List<String> = emptyList(),
    val activeWord: Int = -1
) {
    val isPlaying: Boolean get() = verseKey != null && !paused
}

/** Recites the hearted Ayahs one after another, and nothing else. It stops after the last one. */
object FavoritesPlayer {

    private const val FOCUS_OWNER_ID = "favorite_ayahs"

    private val _state = MutableStateFlow(FavoritesPlayback())
    val state: StateFlow<FavoritesPlayback> = _state.asStateFlow()

    private var queue: List<DailyQuranAyah> = emptyList()
    private var index = 0
    private var player: MediaPlayer? = null
    private var prepared = false
    private var appContext: Context? = null
    // Lazy, so that stopping a player that never started needs no Android main thread.
    private val mainHandler by lazy { Handler(Looper.getMainLooper()) }
    private val scope by lazy { CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate) }
    private var following: Job? = null

    /** Plays [list] from [from]. Tapping the Ayah that is being recited pauses or resumes it. */
    fun play(context: Context, list: List<DailyQuranAyah>, from: Int = 0) {
        val app = context.applicationContext
        val ayah = list.getOrNull(from) ?: return
        appContext = app
        if (_state.value.verseKey == ayah.verseKey) {
            queue = list
            index = from
            togglePause()
            return
        }
        // One voice at a time.
        QuranSurahRepository.stopPlayback()
        QuranRepository.stopAudio()
        DuaRepository.stopSpeaking()
        queue = list
        start(app, from)
    }

    fun togglePause() {
        val app = appContext ?: return
        val current = _state.value
        if (current.verseKey == null) return
        if (current.paused) {
            focus(app, queue[index])
            if (prepared) runCatching { player?.start() }
            _state.value = current.copy(paused = false)
        } else {
            runCatching { if (prepared) player?.pause() }
            _state.value = current.copy(paused = true)
            CarAudioFocusManager.setPausedState(FOCUS_OWNER_ID, paused = true)
        }
    }

    fun next() {
        val app = appContext ?: return
        if (_state.value.verseKey == null) return
        if (index < queue.lastIndex) start(app, index + 1) else stop()
    }

    fun previous() {
        val app = appContext ?: return
        if (_state.value.verseKey == null) return
        start(app, (index - 1).coerceAtLeast(0))
    }

    fun stop() {
        if (_state.value.verseKey == null) return
        release()
        _state.value = FavoritesPlayback()
        CarAudioFocusManager.releaseFocus(FOCUS_OWNER_ID)
    }

    private fun start(app: Context, at: Int) {
        release()
        index = at
        val ayah = queue[at]
        val source = QuranRepository.ayahAudioSource(app, ayah.verseKey) ?: return stop()
        val words = QuranRepository.getSurahVersesOffline(app, ayah.surahNumber)
            .firstOrNull { it.verseKey == ayah.verseKey }?.words
            ?: ayah.arabicUthmani.split(' ').filter { it.isNotBlank() }
        _state.value = FavoritesPlayback(ayah.verseKey, words = words)
        focus(app, ayah)
        val created = MediaPlayer()
        player = created
        runCatching {
            created.setAudioAttributes(CarAudioFocusManager.mediaAudioAttributes)
            created.setOnPreparedListener {
                if (player === created) {
                    prepared = true
                    if (!_state.value.paused) created.start()
                    follow(app, ayah, created)
                }
            }
            created.setOnCompletionListener { if (player === created) next() }
            created.setOnErrorListener { _, _, _ ->
                // Without a network an Ayah that was never saved cannot be heard.
                if (player === created) stop()
                true
            }
            created.setDataSource(source)
            created.prepareAsync()
        }.onFailure { stop() }
    }

    /** Moves the highlight from word to word while [playing] recites. */
    private fun follow(app: Context, ayah: DailyQuranAyah, playing: MediaPlayer) {
        following?.cancel()
        following = scope.launch {
            val number = ayah.verseKey.substringAfter(':').toInt()
            val timing = withContext(Dispatchers.IO) {
                runCatching { QuranRepository.recitationWordTimings(app, ayah.surahNumber)[number] }.getOrNull()
            }
            val tick = object : Runnable {
                override fun run() {
                    if (player !== playing) return
                    val duration = runCatching { playing.duration }.getOrDefault(0)
                    if (duration > 0) {
                        val fraction = runCatching { playing.currentPosition }.getOrDefault(0).toFloat() / duration
                        val word = QuranKaraokeSyncRepository.wordAt(_state.value.words, timing, fraction)
                        if (word != _state.value.activeWord) _state.value = _state.value.copy(activeWord = word)
                    }
                    mainHandler.postDelayed(this, 80L)
                }
            }
            tick.run()
        }
    }

    private fun focus(app: Context, ayah: DailyQuranAyah) {
        CarAudioFocusManager.acquireFocus(
            context = app,
            ownerId = FOCUS_OWNER_ID,
            transient = false,
            title = "${ayah.surahNameEn} ${ayah.verseKey}",
            subtitle = "Muslim Auto",
            callbacks = CarAudioFocusManager.FocusCallbacks(
                onPlayRequested = { if (_state.value.paused) togglePause() },
                onPauseRequested = { if (_state.value.isPlaying) togglePause() },
                onStopRequested = { stop() },
                onSkipNext = { next() },
                onSkipPrevious = { previous() }
            )
        )
    }

    private fun release() {
        prepared = false
        following?.cancel()
        following = null
        runCatching { player?.release() }
        player = null
    }
}
