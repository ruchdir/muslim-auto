package com.ruchdir.muslimauto.home

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaMetadata
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.Bundle
import android.os.Handler
import android.os.Looper

/**
 * Coordinates Android [AudioManager] focus and an active framework [MediaSession] for
 * Qur'an and Du'a playback so Android Auto reliably routes Muslim Auto's audio stream to the
 * car head unit's Media channel (pausing Spotify/radio and preventing silent playback).
 */
object CarAudioFocusManager {

    private val mainHandler = Handler(Looper.getMainLooper())

    val mediaAudioAttributes: AudioAttributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_MEDIA)
        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
        .build()

    private var audioManager: AudioManager? = null
    private var mediaSession: MediaSession? = null
    private var activeFocusRequest: AudioFocusRequest? = null
    private var activeOwnerId: String? = null
    private var activeCallbacks: FocusCallbacks? = null

    data class FocusCallbacks(
        val onStopRequested: () -> Unit,
        val onDuckChanged: (ducked: Boolean) -> Unit = {},
        val onPlayRequested: (() -> Unit)? = null,
        val onPauseRequested: (() -> Unit)? = null,
        val onSkipNext: (() -> Unit)? = null,
        val onSkipPrevious: (() -> Unit)? = null
    )

    /** What the car's media controls do while nothing is loaded, and how a list pick is played. */
    interface MediaRequests {
        fun play()
        fun next()
        fun previous()
        fun playFromId(mediaId: String)
        fun playFromSearch(query: String)
    }

    @Volatile
    private var mediaRequests: MediaRequests? = null

    // Web video plays with the browser's own audio focus, so it only borrows the session.
    private var webCallbacks: FocusCallbacks? = null
    private var webLeads = false
    private var ownerPlaying = false

    /** The controls the car's buttons act on: whatever started playing last. */
    @Synchronized
    internal fun currentControls(): FocusCallbacks? = if (webLeads) webCallbacks else activeCallbacks

    @Synchronized
    fun setWebPlayback(context: Context, playing: Boolean, title: String, callbacks: FocusCallbacks) {
        webCallbacks = callbacks
        if (playing) webLeads = true
        if (!webLeads) return
        updateMediaSession(
            appContext = context.applicationContext,
            active = true,
            playing = playing,
            title = title,
            subtitle = "YouTube / Web",
            hasSkipActions = true
        )
    }

    /** The page is gone or stopped: give the buttons back to whatever else is loaded. */
    @Synchronized
    fun clearWebPlayback() {
        val led = webLeads
        webCallbacks = null
        webLeads = false
        if (!led) return
        val owner = activeCallbacks
        updateMediaSession(
            appContext = null,
            active = owner != null,
            playing = owner != null && ownerPlaying,
            title = lastTitle,
            subtitle = lastSubtitle,
            hasSkipActions = owner?.onSkipNext != null || owner?.onSkipPrevious != null
        )
    }

    /** Called by the media browser service on the main thread. */
    fun attachBrowser(context: Context, requests: MediaRequests): MediaSession? {
        mediaRequests = requests
        val session = ensureSession(context.applicationContext) ?: return null
        if (activeOwnerId == null && !webLeads) {
            session.setPlaybackState(idleState())
            session.isActive = true
        }
        return session
    }

    fun detachBrowser() {
        mediaRequests = null
        if (activeOwnerId == null && !webLeads) mediaSession?.isActive = false
    }

    private val browserActions: Long
        get() = if (mediaRequests == null) 0L else
            PlaybackState.ACTION_PLAY_FROM_MEDIA_ID or PlaybackState.ACTION_PLAY_FROM_SEARCH

    private fun idleState(): PlaybackState {
        val skip = if (mediaRequests == null) 0L else
            PlaybackState.ACTION_SKIP_TO_NEXT or PlaybackState.ACTION_SKIP_TO_PREVIOUS
        return PlaybackState.Builder()
            .setActions(PlaybackState.ACTION_PLAY or PlaybackState.ACTION_PLAY_PAUSE or skip or browserActions)
            .setState(PlaybackState.STATE_STOPPED, 0L, 0f)
            .build()
    }

    /** For drawing the cover, when an update comes without a context. */
    private var coverContext: Context? = null

    private fun ensureSession(appContext: Context): MediaSession? {
        coverContext = appContext.applicationContext
        mediaSession?.let { return it }
        mediaSession = runCatching {
            MediaSession(appContext, "MuslimAutoAudioSession").apply {
                setCallback(object : MediaSession.Callback() {
                    override fun onPlay() {
                        currentControls()?.onPlayRequested?.invoke() ?: mediaRequests?.play()
                    }

                    override fun onPause() {
                        val cb = currentControls()
                        (cb?.onPauseRequested ?: cb?.onStopRequested)?.invoke()
                    }

                    override fun onStop() {
                        currentControls()?.onStopRequested?.invoke()
                    }

                    override fun onSkipToNext() {
                        currentControls()?.onSkipNext?.invoke() ?: mediaRequests?.next()
                    }

                    override fun onSkipToPrevious() {
                        currentControls()?.onSkipPrevious?.invoke() ?: mediaRequests?.previous()
                    }

                    override fun onPlayFromMediaId(mediaId: String?, extras: Bundle?) {
                        mediaRequests?.playFromId(mediaId.orEmpty())
                    }

                    override fun onPlayFromSearch(query: String?, extras: Bundle?) {
                        mediaRequests?.playFromSearch(query.orEmpty())
                    }
                }, mainHandler)
            }
        }.getOrNull()
        return mediaSession
    }

    private var lastTitle: String = ""
    private var lastSubtitle: String = ""

    private val audioFocusListener =
        AudioManager.OnAudioFocusChangeListener { onFocusChange(it) }

    /** True while a short sound from elsewhere (call, assistant, alert) holds playback paused. */
    private var resumeOnGain = false

    internal fun onFocusChange(focusChange: Int) {
        val callbacks = synchronized(this) { activeCallbacks } ?: return
        val owner = synchronized(this) { activeOwnerId }
        val pause = callbacks.onPauseRequested ?: callbacks.onStopRequested
        when (focusChange) {
            AudioManager.AUDIOFOCUS_LOSS -> mainHandler.post {
                // Another player took over for good.
                pause.invoke()
                synchronized(this) { resumeOnGain = false }
            }
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> mainHandler.post {
                val wasPlaying = synchronized(this) {
                    activeOwnerId == owner && (ownerPlaying || resumeOnGain)
                }
                pause.invoke()
                // Pausing clears the flag, so it is set afterwards.
                synchronized(this) {
                    if (wasPlaying && activeOwnerId == owner) resumeOnGain = true
                }
            }
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
                mainHandler.post { callbacks.onDuckChanged(true) }
            }
            AudioManager.AUDIOFOCUS_GAIN -> mainHandler.post {
                callbacks.onDuckChanged(false)
                val resume = synchronized(this) { resumeOnGain.also { resumeOnGain = false } }
                if (resume) callbacks.onPlayRequested?.invoke()
            }
        }
    }

    @Synchronized
    fun acquireFocus(
        context: Context,
        ownerId: String,
        transient: Boolean,
        title: String,
        subtitle: String,
        callbacks: FocusCallbacks
    ): Boolean {
        val appContext = context.applicationContext
        val am = audioManager
            ?: (appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager)?.also {
                audioManager = it
            }

        // Release any previous request before requesting a fresh one.
        activeFocusRequest?.let { prev ->
            runCatching { am?.abandonAudioFocusRequest(prev) }
        }
        activeFocusRequest = null

        webLeads = false
        ownerPlaying = true
        resumeOnGain = false
        activeOwnerId = ownerId
        activeCallbacks = callbacks
        lastTitle = title
        lastSubtitle = subtitle

        val gainType = if (transient) {
            AudioManager.AUDIOFOCUS_GAIN_TRANSIENT
        } else {
            AudioManager.AUDIOFOCUS_GAIN
        }

        val request = AudioFocusRequest.Builder(gainType)
            .setAudioAttributes(mediaAudioAttributes)
            .setWillPauseWhenDucked(false)
            .setAcceptsDelayedFocusGain(!transient)
            .setOnAudioFocusChangeListener(audioFocusListener, mainHandler)
            .build()

        val result = runCatching { am?.requestAudioFocus(request) }
            .getOrDefault(AudioManager.AUDIOFOCUS_REQUEST_FAILED)
        if (result == AudioManager.AUDIOFOCUS_REQUEST_GRANTED ||
            result == AudioManager.AUDIOFOCUS_REQUEST_DELAYED
        ) {
            activeFocusRequest = request
        }

        updateMediaSession(
            appContext = appContext,
            active = true,
            playing = true,
            title = title,
            subtitle = subtitle,
            hasSkipActions = callbacks.onSkipNext != null || callbacks.onSkipPrevious != null
        )

        return result != AudioManager.AUDIOFOCUS_REQUEST_FAILED
    }

    /**
     * Keeps the MediaSession active in STATE_PAUSED so car steering wheel Play/Pause and
     * Next/Previous buttons continue working seamlessly while paused.
     */
    @Synchronized
    fun setPausedState(ownerId: String, paused: Boolean) {
        if (activeOwnerId != ownerId) return
        val cb = activeCallbacks ?: return
        ownerPlaying = !paused
        // A pause the user asked for must stay a pause.
        resumeOnGain = false
        if (webLeads) return
        updateMediaSession(
            appContext = null,
            active = true,
            playing = !paused,
            title = lastTitle,
            subtitle = lastSubtitle,
            hasSkipActions = cb.onSkipNext != null || cb.onSkipPrevious != null
        )
    }

    @Synchronized
    fun releaseFocus(ownerId: String) {
        if (activeOwnerId != ownerId) return
        activeOwnerId = null
        activeCallbacks = null
        resumeOnGain = false
        activeFocusRequest?.let { req ->
            runCatching { audioManager?.abandonAudioFocusRequest(req) }
        }
        activeFocusRequest = null
        if (webLeads) return
        updateMediaSession(
            appContext = null,
            active = false,
            playing = false,
            title = "",
            subtitle = "",
            hasSkipActions = false
        )
    }

    private fun updateMediaSession(
        appContext: Context?,
        active: Boolean,
        playing: Boolean,
        title: String,
        subtitle: String,
        hasSkipActions: Boolean
    ) {
        mainHandler.post {
            if (active && appContext != null) ensureSession(appContext)

            val session = mediaSession ?: return@post
            runCatching {
                if (active) {
                    val cover = coverContext?.let { runCatching { MediaCover.forTitle(it, title) }.getOrNull() }
                    session.setMetadata(
                        MediaMetadata.Builder()
                            .apply { cover?.let { putBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART, it) } }
                            .putString(MediaMetadata.METADATA_KEY_TITLE, title.ifBlank { "Muslim Auto" })
                            .putString(MediaMetadata.METADATA_KEY_ARTIST, subtitle.ifBlank { "Muslim Auto" })
                            .build()
                    )
                    var actions = PlaybackState.ACTION_PLAY_PAUSE or
                        PlaybackState.ACTION_PLAY or
                        PlaybackState.ACTION_PAUSE or
                        PlaybackState.ACTION_STOP
                    if (hasSkipActions) {
                        actions = actions or
                            PlaybackState.ACTION_SKIP_TO_NEXT or
                            PlaybackState.ACTION_SKIP_TO_PREVIOUS
                    }
                    session.setPlaybackState(
                        PlaybackState.Builder()
                            .setActions(actions or browserActions)
                            .setState(
                                if (playing) PlaybackState.STATE_PLAYING else PlaybackState.STATE_PAUSED,
                                PlaybackState.PLAYBACK_POSITION_UNKNOWN,
                                if (playing) 1.0f else 0.0f
                            )
                            .build()
                    )
                    session.isActive = true
                } else {
                    session.setPlaybackState(idleState())
                    session.isActive = mediaRequests != null
                }
            }
        }
    }
}
