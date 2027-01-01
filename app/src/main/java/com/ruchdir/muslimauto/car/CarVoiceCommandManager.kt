package com.ruchdir.muslimauto.car

import com.ruchdir.muslimauto.home.AyahQuery
import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioManager
import android.media.ToneGenerator
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.core.content.ContextCompat
import com.ruchdir.muslimauto.home.DuaRepository
import com.ruchdir.muslimauto.home.QuranRepository
import com.ruchdir.muslimauto.home.QuranSurahRepository
import com.ruchdir.muslimauto.home.QuranSurahUiState
import com.ruchdir.muslimauto.state.AppLanguage
import com.ruchdir.muslimauto.state.DashBridgeController
import com.ruchdir.muslimauto.state.DashMode
import com.ruchdir.muslimauto.state.PhoneTab
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.Locale

enum class VoiceUiAction {
    WEB_PLAY,
    WEB_PAUSE,
    COLLAPSE_DOCK,
    EXPAND_DOCK,
    OPEN_KARAOKE,
    CLOSE_KARAOKE,
    OPEN_NEARBY_MOSQUES,
    OPEN_NEARBY_HALAL,
    OPEN_DUA
}

enum class VoicePhase {
    IDLE,
    LISTENING,
    SUCCESS,
    ERROR
}

data class VoiceCommandState(
    val phase: VoicePhase = VoicePhase.IDLE,
    val liveTranscript: String = "",
    val resultFeedback: String = "",
    val rmsLevel: Float = 0f,
    val needsMicPermission: Boolean = false,
    /** Answering the wake word; the microphone opens when this ends. */
    val speaking: Boolean = false
) {
    val isVisible: Boolean
        get() = phase != VoicePhase.IDLE
}

data class VoiceWakeState(
    val enabled: Boolean = false,
    val autoOnCarConnect: Boolean = true,
    val wakeNamesRaw: String = CarVoiceCommandManager.DEFAULT_WAKE_NAMES,
    val isServiceRunning: Boolean = false,
    val isListening: Boolean = false,
    val usingOnDevice: Boolean = false,
    val hasMicPermission: Boolean = false,
    val lastHeardPhrase: String = "",
    val lastError: String = ""
) {
    fun parsedWakeNames(): List<String> {
        val tokens = wakeNamesRaw
            .split(",", "،", "/", "\n")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
        return if (tokens.isNotEmpty()) tokens else listOf("ฮาน", "han")
    }

    fun primaryDisplayName(): String = parsedWakeNames().firstOrNull() ?: "ฮาน"
}

/**
 * Hands-free Thai + English Voice Command Engine using Android's SpeechRecognizer.
 * Supports:
 * - Always-On Custom Wake Word ("สวัสดี ฮาน", "Hello Han", or user-defined names)
 *   in both One-Shot ("สวัสดี ฮาน เปิดซูเราะห์ยาซีน") and Two-Step ("สวัสดี ฮาน" -> chime -> command) modes.
 * - Direct tap-to-speak on Car dock, Collapsed Orb, and Phone header.
 * - YouTube/Web search, 114 Surahs (by number or name), Travel Du'a, Pause/Continue,
 *   App Modes, and Driving Safety toggles across both Car and Phone UIs.
 */
object CarVoiceCommandManager {

    private const val PREFS_NAME = "muslimauto_voice_prefs"
    private const val KEY_WAKE_ENABLED = "wake_enabled"
    private const val KEY_WAKE_AUTO_CAR = "wake_auto_car"
    private const val KEY_WAKE_NAMES = "wake_names"
    const val DEFAULT_WAKE_NAMES = "ฮาน, han"
    private const val THAI_TAG = "th-TH"
    private const val ENGLISH_TAG = "en-US"

    private val mainHandler = Handler(Looper.getMainLooper())
    private val _state = MutableStateFlow(VoiceCommandState())
    val state: StateFlow<VoiceCommandState> = _state.asStateFlow()

    private val _wakeState = MutableStateFlow(VoiceWakeState())
    val wakeState: StateFlow<VoiceWakeState> = _wakeState.asStateFlow()

    private val _uiActions = MutableSharedFlow<VoiceUiAction>(extraBufferCapacity = 8)
    val uiActions: SharedFlow<VoiceUiAction> = _uiActions.asSharedFlow()

    private var speechRecognizer: SpeechRecognizer? = null
    private var wakeRecognizer: SpeechRecognizer? = null
    private var appContextRef: Context? = null
    private var wasSurahPlayingBeforeListen = false
    /** The car keyboard has the microphone. */
    private var dictating = false
    private var wakeLoopActive = false
    private var serviceOwnsLoop = false
    private var onDeviceRecognizerFailed = false
    private var wakeConsecutiveErrors = 0
    private var wakeSessionId = 0L
    private var wakeHandledThisSession = false
    private var pendingPartialWakeText: String? = null
    private var isCarConnectedCached = false
    internal var voiceReply: VoiceReply = TextToSpeechReply(mainHandler)
    /** Changes whenever listening is cancelled or restarted, so a late answer is ignored. */
    private var replyToken = 0L
    /** Some recognizers refuse the request to switch between Thai and English. */
    private var languageSwitchFailed = false

    private val autoDismissRunnable = Runnable {
        _state.value = VoiceCommandState()
        resumeWakeLoopIfNeeded()
    }

    private val wakeRestartRunnable = Runnable {
        if (wakeLoopActive && _state.value.phase == VoicePhase.IDLE) {
            startPassiveWakeCycleLocked()
        }
    }

    private val partialWakeCommitRunnable = Runnable {
        val candidate = pendingPartialWakeText ?: return@Runnable
        pendingPartialWakeText = null
        if (!wakeHandledThisSession && wakeLoopActive && _state.value.phase == VoicePhase.IDLE) {
            val app = appContextRef ?: return@Runnable
            handleWakeUtteranceLocked(app, candidate, fromPartial = true)
        }
    }

    fun init(context: Context) {
        val app = context.applicationContext
        appContextRef = app
        val prefs = app.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val enabled = prefs.getBoolean(KEY_WAKE_ENABLED, false)
        val autoCar = prefs.getBoolean(KEY_WAKE_AUTO_CAR, true)
        val names = prefs.getString(KEY_WAKE_NAMES, DEFAULT_WAKE_NAMES)
            ?.takeIf { it.isNotBlank() }
            ?: DEFAULT_WAKE_NAMES
        val hasMic = hasMicPermission(app)
        val onDevice = isOnDeviceSpeechAvailable(app)

        _wakeState.value = VoiceWakeState(
            enabled = enabled,
            autoOnCarConnect = autoCar,
            wakeNamesRaw = names,
            isServiceRunning = false,
            isListening = false,
            usingOnDevice = onDevice,
            hasMicPermission = hasMic
        )
        syncWakeService(app)
    }

    fun hasMicPermission(context: Context): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun refreshMicPermission(context: Context) {
        val app = context.applicationContext
        appContextRef = app
        val granted = hasMicPermission(app)
        val onDevice = isOnDeviceSpeechAvailable(app)
        _wakeState.update { it.copy(hasMicPermission = granted, usingOnDevice = onDevice) }
        syncWakeService(app)
    }

    fun setWakeWordEnabled(context: Context, enabled: Boolean) {
        val app = context.applicationContext
        appContextRef = app
        app.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_WAKE_ENABLED, enabled)
            .apply()
        _wakeState.update {
            it.copy(
                enabled = enabled,
                hasMicPermission = hasMicPermission(app),
                usingOnDevice = isOnDeviceSpeechAvailable(app)
            )
        }
        syncWakeService(app)
    }

    fun toggleWakeWord(context: Context): Boolean {
        val next = !_wakeState.value.enabled
        setWakeWordEnabled(context, next)
        return next
    }

    fun setWakeAutoOnCarConnect(context: Context, autoOnly: Boolean) {
        val app = context.applicationContext
        appContextRef = app
        app.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_WAKE_AUTO_CAR, autoOnly)
            .apply()
        _wakeState.update { it.copy(autoOnCarConnect = autoOnly) }
        syncWakeService(app)
    }

    fun setWakeNames(context: Context, rawNames: String) {
        val app = context.applicationContext
        appContextRef = app
        val sanitized = rawNames.trim().ifBlank { DEFAULT_WAKE_NAMES }
        app.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_WAKE_NAMES, sanitized)
            .apply()
        _wakeState.update { it.copy(wakeNamesRaw = sanitized) }
        // Refresh notification text if service is running
        if (_wakeState.value.isServiceRunning) {
            VoiceWakeService.start(app)
        }
    }

    fun onCarConnectionChanged(context: Context, connected: Boolean) {
        val app = context.applicationContext
        appContextRef = app
        isCarConnectedCached = connected
        syncWakeService(app)
    }

    fun syncWakeService(context: Context) {
        val app = context.applicationContext
        appContextRef = app
        val cfg = _wakeState.value
        val carConnected = isCarConnectedCached || DashBridgeController.uiState.value.isCarConnected
        val shouldRun = cfg.enabled &&
            hasMicPermission(app) &&
            (!cfg.autoOnCarConnect || carConnected)

        if (shouldRun) {
            if (!cfg.isServiceRunning) {
                // Android may refuse to start a microphone service while the app is in the background.
                if (!VoiceWakeService.start(app)) onWakeServiceUnavailable(app)
            } else {
                resumeWakeLoopIfNeeded()
            }
        } else {
            if (cfg.isServiceRunning || wakeLoopActive) {
                stopPassiveWakeLoop()
                VoiceWakeService.stop(app)
            }
        }
    }

    internal fun onWakeServiceStarted(context: Context) {
        val app = context.applicationContext
        appContextRef = app
        mainHandler.post {
            serviceOwnsLoop = true
            _wakeState.update {
                it.copy(
                    isServiceRunning = true,
                    hasMicPermission = hasMicPermission(app),
                    usingOnDevice = isOnDeviceSpeechAvailable(app)
                )
            }
            wakeLoopActive = true
            wakeConsecutiveErrors = 0
            voiceReply.warmUp(app)
            if (_state.value.phase == VoicePhase.IDLE) {
                schedulePassiveWakeRestart(200L)
            }
        }
    }

    /** While the car is connected the app can still listen on its own, without the service. */
    internal fun onWakeServiceUnavailable(context: Context) {
        appContextRef = context.applicationContext
        mainHandler.post {
            _wakeState.update { it.copy(isServiceRunning = false) }
            val carConnected = isCarConnectedCached || DashBridgeController.uiState.value.isCarConnected
            if (carConnected && _wakeState.value.enabled && !wakeLoopActive) {
                wakeLoopActive = true
                wakeConsecutiveErrors = 0
                voiceReply.warmUp(context.applicationContext)
                schedulePassiveWakeRestart(200L)
            } else if (!carConnected) {
                _wakeState.update {
                    it.copy(isListening = false, lastError = "เมื่อจอดรถแล้ว เปิดแอพ Muslim Auto บนมือถือหนึ่งครั้งเพื่อเริ่มฟัง")
                }
            }
        }
    }

    private fun wakeErrorText(error: Int): String = when (error) {
        SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "ไม่มีอินเทอร์เน็ตสำหรับฟังคำปลุก"
        SpeechRecognizer.ERROR_AUDIO -> "ใช้ไมโครโฟนไม่ได้"
        SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED, SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE ->
            "เครื่องยังไม่มีชุดภาษาไทยแบบออฟไลน์"
        else -> "ฟังคำปลุกไม่สำเร็จ (รหัส $error)"
    }

    internal fun onWakeServiceStopped() {
        mainHandler.post {
            // A service that never started must not stop the loop that replaced it.
            if (!serviceOwnsLoop) {
                _wakeState.update { it.copy(isServiceRunning = false) }
                return@post
            }
            serviceOwnsLoop = false
            wakeLoopActive = false
            mainHandler.removeCallbacks(wakeRestartRunnable)
            mainHandler.removeCallbacks(partialWakeCommitRunnable)
            pendingPartialWakeText = null
            destroyWakeRecognizerLocked()
            voiceReply.shutdown()
            _wakeState.update { it.copy(isServiceRunning = false, isListening = false) }
        }
    }

    private fun stopPassiveWakeLoop() {
        mainHandler.post {
            wakeLoopActive = false
            mainHandler.removeCallbacks(wakeRestartRunnable)
            mainHandler.removeCallbacks(partialWakeCommitRunnable)
            pendingPartialWakeText = null
            destroyWakeRecognizerLocked()
            _wakeState.update { it.copy(isListening = false) }
        }
    }

    private fun pauseWakeLoopForActiveCommandLocked() {
        mainHandler.removeCallbacks(wakeRestartRunnable)
        mainHandler.removeCallbacks(partialWakeCommitRunnable)
        pendingPartialWakeText = null
        destroyWakeRecognizerLocked()
        _wakeState.update { it.copy(isListening = false) }
    }

    private fun resumeWakeLoopIfNeeded() {
        mainHandler.post {
            if (wakeLoopActive && _state.value.phase == VoicePhase.IDLE) {
                schedulePassiveWakeRestart(350L)
            }
        }
    }

    private fun schedulePassiveWakeRestart(delayMs: Long) {
        mainHandler.removeCallbacks(wakeRestartRunnable)
        if (!wakeLoopActive || dictating || _state.value.phase != VoicePhase.IDLE) return
        mainHandler.postDelayed(wakeRestartRunnable, delayMs)
    }

    internal fun isSomethingPlaying(context: Context): Boolean {
        // Also covers the moment a Surah is still buffering and nothing is audible yet.
        val surah = QuranSurahRepository.state.value
        if (surah.playingSurahNumber != null && !surah.isPaused) return true
        val audio = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        return audio?.isMusicActive == true
    }

    private fun isOnDeviceSpeechAvailable(context: Context): Boolean {
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            runCatching { SpeechRecognizer.isOnDeviceRecognitionAvailable(context) }.getOrDefault(false)
    }

    private fun startPassiveWakeCycleLocked() {
        val app = appContextRef ?: return
        if (!wakeLoopActive || dictating || _state.value.phase != VoicePhase.IDLE) return
        if (!hasMicPermission(app)) {
            _wakeState.update { it.copy(hasMicPermission = false, isListening = false) }
            VoiceWakeService.stop(app)
            return
        }

        mainHandler.removeCallbacks(partialWakeCommitRunnable)
        pendingPartialWakeText = null
        destroyWakeRecognizerLocked()

        // The recognizer takes audio focus, which stops whatever is playing. Wait for quiet.
        if (isSomethingPlaying(app)) {
            _wakeState.update {
                it.copy(isListening = false, lastError = "พักฟังคำปลุกระหว่างที่มีเสียงเล่นอยู่")
            }
            schedulePassiveWakeRestart(3000L)
            return
        }

        val useOnDevice = !onDeviceRecognizerFailed && isOnDeviceSpeechAvailable(app)
        val recognizer = runCatching {
            if (useOnDevice && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                SpeechRecognizer.createOnDeviceSpeechRecognizer(app)
            } else {
                SpeechRecognizer.createSpeechRecognizer(app)
            }
        }.getOrNull() ?: runCatching {
            SpeechRecognizer.createSpeechRecognizer(app)
        }.getOrNull()

        if (recognizer == null) {
            _wakeState.update { it.copy(isListening = false) }
            schedulePassiveWakeRestart(3000L)
            return
        }

        val sessionId = ++wakeSessionId
        wakeHandledThisSession = false
        wakeRecognizer = recognizer
        _wakeState.update { it.copy(isListening = true, usingOnDevice = useOnDevice) }

        recognizer.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                _wakeState.update { it.copy(lastError = "") }
            }
            override fun onBeginningOfSpeech() = Unit
            override fun onRmsChanged(rmsdB: Float) = Unit
            override fun onBufferReceived(buffer: ByteArray?) = Unit
            override fun onEndOfSpeech() = Unit
            override fun onEvent(eventType: Int, params: Bundle?) = Unit

            override fun onPartialResults(partialResults: Bundle?) {
                if (sessionId != wakeSessionId || wakeHandledThisSession) return
                val texts = partialResults
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.filter { it.isNotBlank() }
                    .orEmpty()
                val matchedText = texts.firstOrNull { extractWakeCommand(it) != null } ?: return
                val match = extractWakeCommand(matchedText) ?: return
                pendingPartialWakeText = matchedText
                mainHandler.removeCallbacks(partialWakeCommitRunnable)
                // If user already spoke a trailing command, wait briefly for end of sentence;
                // if they only said the wake name, give a little time in case a command follows.
                val commitDelay = if (match.trailingCommand.isNotBlank()) 1050L else 1250L
                mainHandler.postDelayed(partialWakeCommitRunnable, commitDelay)
            }

            override fun onResults(results: Bundle?) {
                if (sessionId != wakeSessionId) return
                mainHandler.removeCallbacks(partialWakeCommitRunnable)
                pendingPartialWakeText = null
                if (wakeHandledThisSession) return

                val candidates = results
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.filter { it.isNotBlank() }
                    .orEmpty()
                wakeConsecutiveErrors = 0

                val matchedCandidate = candidates.firstOrNull { extractWakeCommand(it) != null }
                if (matchedCandidate != null) {
                    handleWakeUtteranceLocked(app, matchedCandidate, fromPartial = false)
                } else {
                    destroyWakeRecognizerLocked()
                    schedulePassiveWakeRestart(350L)
                }
            }

            override fun onError(error: Int) {
                if (sessionId != wakeSessionId || wakeHandledThisSession) return
                mainHandler.removeCallbacks(partialWakeCommitRunnable)
                pendingPartialWakeText = null
                destroyWakeRecognizerLocked()

                if (error == SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS) {
                    _wakeState.update { it.copy(hasMicPermission = false, isListening = false) }
                    VoiceWakeService.stop(app)
                    return
                }

                val quiet = error == SpeechRecognizer.ERROR_NO_MATCH ||
                    error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT ||
                    error == SpeechRecognizer.ERROR_RECOGNIZER_BUSY
                if (!quiet) {
                    _wakeState.update { it.copy(isListening = false, lastError = wakeErrorText(error)) }
                    // Many phones have no offline Thai model: use the normal recognizer, as the mic button does.
                    val noThaiOffline = error == SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED ||
                        error == SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE
                    if (useOnDevice && (noThaiOffline || wakeConsecutiveErrors >= 2)) {
                        onDeviceRecognizerFailed = true
                        wakeConsecutiveErrors = 0
                        schedulePassiveWakeRestart(300L)
                        return
                    }
                }

                val delayMs = when (error) {
                    SpeechRecognizer.ERROR_NO_MATCH,
                    SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> {
                        wakeConsecutiveErrors = 0
                        400L
                    }
                    SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> {
                        wakeConsecutiveErrors++
                        1200L
                    }
                    else -> {
                        wakeConsecutiveErrors++
                        (1200L * wakeConsecutiveErrors.coerceAtMost(4))
                    }
                }
                schedulePassiveWakeRestart(delayMs)
            }
        })

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, THAI_TAG)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, THAI_TAG)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 4)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val phrases = _wakeState.value.parsedWakeNames()
                    .flatMap { name -> listOf("สวัสดี$name", "ดี$name", "ไฮ$name") }
                putStringArrayListExtra(RecognizerIntent.EXTRA_BIASING_STRINGS, ArrayList(phrases))
            }
            putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, useOnDevice)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 1300L)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 1000L)
        }

        runCatching {
            recognizer.startListening(intent)
        }.onFailure {
            destroyWakeRecognizerLocked()
            schedulePassiveWakeRestart(1800L)
        }
    }

    internal fun handleWakeUtteranceLocked(app: Context, spoken: String, fromPartial: Boolean) {
        val match = extractWakeCommand(spoken) ?: return
        wakeHandledThisSession = true
        pauseWakeLoopForActiveCommandLocked()
        _wakeState.update { it.copy(lastHeardPhrase = spoken.trim()) }

        if (match.trailingCommand.isNotBlank()) {
            // One-shot: "สวัสดี ฮาน เปิดซูเราะห์ยาซีน" -> execute right away!
            playWakeChime()
            executeSpokenCommand(app, match.trailingCommand)
        } else {
            answerThenListen(app, thai = isThaiText(spoken))
        }
    }

    /** "สวัสดี ฮาน" on its own: answer aloud, then open the microphone for the command. */
    private fun answerThenListen(app: Context, thai: Boolean) {
        mainHandler.removeCallbacks(autoDismissRunnable)
        val token = ++replyToken
        val reply = if (thai) "พร้อมแล้ว สั่งได้เลย" else "Yes, go ahead."
        // Showing it as listening also keeps the wake loop from starting over the answer.
        _state.value = VoiceCommandState(
            phase = VoicePhase.LISTENING,
            resultFeedback = reply,
            speaking = true
        )
        voiceReply.say(app, reply, Locale.forLanguageTag(if (thai) THAI_TAG else ENGLISH_TAG)) { spoken ->
            if (token != replyToken) return@say
            if (!spoken) playWakeChime()
            beginListening(app, if (thai) THAI_TAG else ENGLISH_TAG, patience = 1, prompt = reply)
        }
    }

    private fun cancelReply() {
        replyToken++
        voiceReply.stop()
    }

    private fun isThaiText(text: String): Boolean = text.any { it in '\u0E00'..'\u0E7F' }

    internal data class WakeMatch(
        val matchedTrigger: String,
        val trailingCommand: String
    )

    private fun extractWakeCommand(rawSpoken: String): WakeMatch? =
        matchWake(rawSpoken, _wakeState.value.parsedWakeNames())

    internal fun matchWake(rawSpoken: String, userNames: List<String>): WakeMatch? {
        val cleaned = rawSpoken.trim()
        if (cleaned.isBlank()) return null
        val lower = cleaned.lowercase(Locale.ROOT)

        // 1. Build expanded name variants (exact custom names + helpful phonetic aliases for default "ฮาน / han")
        val expandedNames = LinkedHashSet<String>()
        for (rawName in userNames) {
            val n = rawName.trim().lowercase(Locale.ROOT)
            if (n.isEmpty()) continue
            expandedNames.add(n)
            if (n == "ฮาน" || n == "han") {
                expandedNames.addAll(
                    listOf(
                        "ฮาน", "หาน", "ห่าน", "ห้าน", "ฮ่าน", "ฮ้าน", "ฮัน", "ฮั่น", "ฮั้น", "ฮาณ", "ฮาล", "ฮัล",
                        "ฮาน์", "ฮาร์น", "ฮานส์", "han", "hahn", "haan", "hun", "hon"
                    )
                )
            }
        }

        val prefixes = listOf(
            "สวัสดีครับ", "สวัสดีค่ะ", "สวัสดี", "หวัดดีครับ", "หวัดดีค่ะ", "หวัดดี",
            "ไฮ่", "ไฮ", "ฮาย", "ฮัลโหล", "ฮัลโล", "เฮลโล",
            "เฮ้", "เฮ่", "เฮ", "โอเค", "นี่", "เรียก", "คุณ",
            "hello", "hey", "hi", "okay", "ok"
        )

        // 2. First check if the user configured a multi-word full wake phrase directly (e.g. "สวัสดี ฮาน")
        for (rawName in userNames) {
            val phrase = rawName.trim().lowercase(Locale.ROOT)
            if (phrase.contains(' ') && phrase.length >= 4) {
                val idx = lower.indexOf(phrase)
                if (idx >= 0) {
                    val after = cleaned.substring((idx + phrase.length).coerceAtMost(cleaned.length))
                        .trimStart(' ', ',', '.', '!', '?', ':', ';', '-')
                        .trim()
                    return WakeMatch(phrase, after)
                }
            }
        }

        // 3. Match "<prefix> <name>" or "<prefix><name>" anywhere in the utterance
        // "ดีฮาน" for short. "ดี" is an everyday word, so only close spellings of the name follow it.
        val shortNames = userNames.map { it.trim().lowercase(Locale.ROOT) }.filter { it.isNotEmpty() }
            .toMutableSet()
        if ("ฮาน" in shortNames || "han" in shortNames) {
            shortNames.addAll(listOf("ฮัน", "ฮ่าน", "ห่าน", "หาน", "han"))
        }
        val greetings = prefixes.map { it to expandedNames } + ("ดี" to shortNames)

        for ((prefix, names) in greetings) {
            for (name in names.sortedByDescending { it.length }) {
                val escapedPrefix = Regex.escape(prefix)
                val escapedName = Regex.escape(name)
                // Thai is written without spaces, so a command may follow the name directly.
                val end = if (name.all { it.code < 128 }) "(?![a-z0-9])" else "(?!อย|นี)"
                val regex = Regex("(?:^|\\s)$escapedPrefix\\s*$escapedName$end")
                val m = regex.find(lower)
                if (m != null) {
                    val endIdx = m.range.last + 1
                    val after = cleaned.substring(endIdx.coerceAtMost(cleaned.length))
                        .trimStart(' ', ',', '.', '!', '?', ':', ';', '-')
                        .trim()
                    return WakeMatch("$prefix $name", after)
                }
            }
        }
        return null
    }

    private fun playWakeChime() {
        runCatching {
            val tone = ToneGenerator(AudioManager.STREAM_NOTIFICATION, 75)
            tone.startTone(ToneGenerator.TONE_PROP_ACK, 150)
            mainHandler.postDelayed({ runCatching { tone.release() } }, 260L)
        }
    }

    /** Opens the microphone for one command, in Thai or English whatever the app language is. */
    fun startListening(context: Context) {
        mainHandler.post { cancelReply() }
        beginListening(context, THAI_TAG, patience = 0, prompt = null)
    }

    /** [patience] is how many more times to wait when nothing was heard. */
    private fun beginListening(context: Context, languageTag: String, patience: Int, prompt: String?) {
        val app = context.applicationContext
        appContextRef = app
        mainHandler.post {
            mainHandler.removeCallbacks(autoDismissRunnable)
            dictating = false
            pauseWakeLoopForActiveCommandLocked()

            if (!hasMicPermission(app)) {
                val isThai = DashBridgeController.uiState.value.language == AppLanguage.TH
                _state.value = VoiceCommandState(
                    phase = VoicePhase.ERROR,
                    resultFeedback = if (isThai) {
                        "เมื่อจอดรถแล้ว อนุญาตไมโครโฟนในแอป Muslim Auto บนมือถือ"
                    } else {
                        "When parked, allow Microphone in Muslim Auto on your phone"
                    },
                    needsMicPermission = true
                )
                scheduleAutoDismiss(3200L)
                return@post
            }

            if (!SpeechRecognizer.isRecognitionAvailable(app)) {
                val isThai = DashBridgeController.uiState.value.language == AppLanguage.TH
                _state.value = VoiceCommandState(
                    phase = VoicePhase.ERROR,
                    resultFeedback = if (isThai) {
                        "ไม่พบบริการรับรู้เสียง (Google Speech) บนเครื่องนี้"
                    } else {
                        "Speech recognition service unavailable on this device"
                    }
                )
                scheduleAutoDismiss(3000L)
                return@post
            }

            // Pause currently playing surah cleanly so mic captures speech accurately
            val surahSt = QuranSurahRepository.state.value
            if (surahSt.isActivelyPlaying) {
                // Stays set while waiting again, when the Surah is already paused.
                wasSurahPlayingBeforeListen = true
                QuranSurahRepository.pausePlayback()
            }
            DuaRepository.stopSpeaking()

            destroyRecognizerLocked()

            val isThai = DashBridgeController.uiState.value.language == AppLanguage.TH
            _state.value = VoiceCommandState(
                phase = VoicePhase.LISTENING,
                liveTranscript = "",
                resultFeedback = prompt ?: if (isThai) {
                    "พูดคำสั่งได้เลย เช่น \"เปิด YouTube\", \"ค้นหา...\", \"เปิดซูเราะห์ยาซีน\", \"เพิ่มเบส\", \"พัก\""
                } else {
                    "Speak a command: \"Open YouTube\", \"Search...\", \"Surah Yasin\", \"Bass boost\", \"Pause\""
                }
            )

            val recognizer = SpeechRecognizer.createSpeechRecognizer(app)
            speechRecognizer = recognizer
            recognizer.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) = Unit
                override fun onBeginningOfSpeech() = Unit

                override fun onRmsChanged(rmsdB: Float) {
                    val norm = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
                    _state.update { it.copy(rmsLevel = norm) }
                }

                override fun onBufferReceived(buffer: ByteArray?) = Unit
                override fun onEndOfSpeech() = Unit

                override fun onPartialResults(partialResults: Bundle?) {
                    val text = partialResults
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                        ?.trim()
                        .orEmpty()
                    if (text.isNotBlank()) {
                        _state.update { it.copy(liveTranscript = text) }
                    }
                }

                override fun onResults(results: Bundle?) {
                    val heard = results
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.map { it.trim() }
                        ?.filter { it.isNotEmpty() }
                        .orEmpty()
                    var spoken = heard.firstOrNull().orEmpty()
                    // Another guess from the recognizer may spell the Surah name correctly.
                    if (SurahNameMatcher.namesASurahRequest(spoken.lowercase(Locale.ROOT)) &&
                        SurahNameMatcher.find(spoken) == null
                    ) {
                        spoken = heard.firstOrNull { SurahNameMatcher.find(it) != null } ?: spoken
                    }
                    destroyRecognizerLocked()
                    if (spoken.isBlank()) {
                        resumeIfInterrupted(app)
                        dismiss()
                    } else {
                        // Strip wake prefix if the user accidentally repeated "สวัสดี ฮาน ..." after pressing mic
                        val stripped = extractWakeCommand(spoken)?.trailingCommand?.takeIf { it.isNotBlank() } ?: spoken
                        executeSpokenCommand(app, stripped)
                    }
                }

                override fun onError(error: Int) {
                    destroyRecognizerLocked()
                    val heardNothing = error == SpeechRecognizer.ERROR_NO_MATCH ||
                        error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT
                    if (heardNothing && patience > 0) {
                        beginListening(app, languageTag, patience - 1, prompt)
                        return
                    }
                    val switchRefused = error == SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED ||
                        error == SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE
                    if (switchRefused && !languageSwitchFailed) {
                        languageSwitchFailed = true
                        beginListening(app, languageTag, patience, prompt)
                        return
                    }
                    resumeIfInterrupted(app)
                    val thai = DashBridgeController.uiState.value.language == AppLanguage.TH
                    val msg = when (error) {
                        SpeechRecognizer.ERROR_NO_MATCH,
                        SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> if (thai) "ไม่ได้ยินคำสั่ง ลองพูดใหม่อีกครั้ง" else "No speech detected, try again"
                        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> if (thai) "ยังไม่ได้รับสิทธิ์ไมโครโฟน" else "Microphone permission required"
                        SpeechRecognizer.ERROR_NETWORK,
                        SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> if (thai) "ต้องเชื่อมต่ออินเทอร์เน็ตเพื่อรับคำสั่งเสียง" else "Network error during voice recognition"
                        else -> if (thai) "รับคำสั่งเสียงไม่สำเร็จ (รหัส $error)" else "Voice recognition error ($error)"
                    }
                    _state.value = VoiceCommandState(
                        phase = VoicePhase.ERROR,
                        resultFeedback = msg
                    )
                    scheduleAutoDismiss(2400L)
                }

                override fun onEvent(eventType: Int, params: Bundle?) = Unit
            })

            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, languageTag)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, languageTag)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
                if (!languageSwitchFailed) allowThaiAndEnglish()
            }
            runCatching {
                recognizer.startListening(intent)
            }.onFailure {
                destroyRecognizerLocked()
                resumeIfInterrupted(app)
                _state.value = VoiceCommandState(
                    phase = VoicePhase.ERROR,
                    resultFeedback = if (isThai) "ไม่สามารถเปิดไมโครโฟนได้" else "Unable to start microphone"
                )
                scheduleAutoDismiss(2400L)
            }
        }
    }

    private fun Intent.allowThaiAndEnglish() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) return
        val languages = arrayListOf(THAI_TAG, ENGLISH_TAG)
        putExtra(RecognizerIntent.EXTRA_ENABLE_LANGUAGE_DETECTION, true)
        putStringArrayListExtra(RecognizerIntent.EXTRA_LANGUAGE_DETECTION_ALLOWED_LANGUAGES, languages)
        putExtra(RecognizerIntent.EXTRA_ENABLE_LANGUAGE_SWITCH, RecognizerIntent.LANGUAGE_SWITCH_BALANCED)
        putStringArrayListExtra(RecognizerIntent.EXTRA_LANGUAGE_SWITCH_ALLOWED_LANGUAGES, languages)
    }

    /** Speech to text for the car keyboard: nothing is treated as a command. */
    internal fun keyboardDictation(context: Context): CarDictation {
        val app = context.applicationContext
        return object : CarDictation {
            override fun start(languageTag: String, listener: CarDictation.Listener) {
                appContextRef = app
                mainHandler.post { startDictationLocked(app, languageTag, listener) }
            }

            override fun stop() {
                mainHandler.post { if (dictating) speechRecognizer?.stopListening() }
            }

            override fun cancel() {
                mainHandler.post { if (dictating) finishDictationLocked(app) }
            }
        }
    }

    private fun startDictationLocked(app: Context, languageTag: String, listener: CarDictation.Listener) {
        cancelReply()
        val thai = DashBridgeController.uiState.value.language == AppLanguage.TH
        mainHandler.removeCallbacks(autoDismissRunnable)
        destroyRecognizerLocked()
        _state.value = VoiceCommandState()
        dictating = true
        pauseWakeLoopForActiveCommandLocked()

        fun fail(message: String) {
            finishDictationLocked(app)
            listener.onError(message)
        }
        val unavailable = if (thai) "เปิดไมโครโฟนไม่ได้" else "Unable to start microphone"

        if (!hasMicPermission(app)) {
            fail(
                if (thai) "เมื่อจอดรถแล้ว อนุญาตไมโครโฟนในแอป Muslim Auto บนมือถือ"
                else "When parked, allow Microphone in Muslim Auto on your phone"
            )
            return
        }

        // Pause the Surah so the microphone hears the speaker, not the recitation.
        if (QuranSurahRepository.state.value.isActivelyPlaying) {
            wasSurahPlayingBeforeListen = true
            QuranSurahRepository.pausePlayback()
        }
        DuaRepository.stopSpeaking()

        val recognizer = runCatching { SpeechRecognizer.createSpeechRecognizer(app) }.getOrNull()
        if (recognizer == null) {
            fail(unavailable)
            return
        }
        speechRecognizer = recognizer
        recognizer.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) = Unit
            override fun onBeginningOfSpeech() = Unit
            override fun onRmsChanged(rmsdB: Float) = Unit
            override fun onBufferReceived(buffer: ByteArray?) = Unit
            override fun onEndOfSpeech() = Unit
            override fun onEvent(eventType: Int, params: Bundle?) = Unit

            override fun onPartialResults(partialResults: Bundle?) {
                val text = firstHeard(partialResults)
                if (text.isNotEmpty()) listener.onPartial(text)
            }

            override fun onResults(results: Bundle?) {
                finishDictationLocked(app)
                listener.onDone(firstHeard(results))
            }

            override fun onError(error: Int) {
                fail(
                    when (error) {
                        SpeechRecognizer.ERROR_NO_MATCH,
                        SpeechRecognizer.ERROR_SPEECH_TIMEOUT ->
                            if (thai) "ไม่ได้ยินเสียงพูด ลองอีกครั้ง" else "No speech detected, try again"
                        SpeechRecognizer.ERROR_NETWORK,
                        SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                            if (thai) "ต้องเชื่อมต่ออินเทอร์เน็ต" else "No internet connection"
                        else -> "$unavailable ($error)"
                    }
                )
            }
        })

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, languageTag)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, languageTag)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
        }
        runCatching { recognizer.startListening(intent) }.onFailure { fail(unavailable) }
    }

    private fun firstHeard(results: Bundle?): String =
        results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
            ?.firstOrNull()
            ?.trim()
            .orEmpty()

    private fun finishDictationLocked(app: Context) {
        dictating = false
        destroyRecognizerLocked()
        resumeIfInterrupted(app)
        resumeWakeLoopIfNeeded()
    }

    fun cancelListening() {
        mainHandler.post {
            cancelReply()
            mainHandler.removeCallbacks(autoDismissRunnable)
            destroyRecognizerLocked()
            appContextRef?.let { resumeIfInterrupted(it) }
            _state.value = VoiceCommandState()
            resumeWakeLoopIfNeeded()
        }
    }

    fun dismiss() {
        mainHandler.post {
            cancelReply()
            mainHandler.removeCallbacks(autoDismissRunnable)
            destroyRecognizerLocked()
            _state.value = VoiceCommandState()
            resumeWakeLoopIfNeeded()
        }
    }

    private fun resumeIfInterrupted(app: Context) {
        if (wasSurahPlayingBeforeListen) {
            wasSurahPlayingBeforeListen = false
            QuranSurahRepository.resumePlayback(app)
        }
    }

    private fun executeSpokenCommand(app: Context, rawText: String) {
        val text = rawText.trim()
        // Answer in the language that was spoken, not the one the app is set to.
        val isThai = isThaiText(text)
        val lower = text.lowercase(Locale.ROOT)
        // The Surah was paused only so the mic could hear; resume it unless the command says otherwise.
        val resumeSurahAfterwards = wasSurahPlayingBeforeListen
        wasSurahPlayingBeforeListen = false
        var keepSurahPaused = false

        val feedback: String = when {
            // Explicit YouTube searches go first so words inside the query ("เบส", "next") don't hijack it.
            isYouTubeSearchRequest(lower) -> {
                keepSurahPaused = true
                val q = extractExplicitYouTubeQuery(text).orEmpty()
                DashBridgeController.requestLoadUrl("https://m.youtube.com/results?search_query=${Uri.encode(q)}")
                if (isThai) "✓ ค้นหา YouTube: $q" else "✓ Searching YouTube: $q"
            }

            // === 1. PAUSE / RESUME / NEXT / PREV ===
            matchesAny(lower, "หยุดทั้งหมด", "ปิดกุรอาน", "ปิดเสียงกุรอาน", "stop all", "stop quran") -> {
                QuranSurahRepository.stopPlayback()
                QuranRepository.stopAudio()
                DuaRepository.stopSpeaking()
                keepSurahPaused = true
                if (isThai) "✓ หยุดเล่นเสียงกุรอาน/ดุอาแล้ว" else "✓ Stopped Qur'an & Du'a playback"
            }

            matchesAny(lower, "พักก่อน", "พักการ", "พักเสียง", "พักเพลง", "หยุดชั่วคราว", "หยุดก่อน", "pause") ||
                isCommandPhrase(lower, "พัก", "หยุด", "หยุดเล่น", "stop") -> {
                keepSurahPaused = true
                when (DashBridgeController.uiState.value.mode) {
                    DashMode.BROWSER -> _uiActions.tryEmit(VoiceUiAction.WEB_PAUSE)
                    else -> Unit
                }
                if (QuranSurahRepository.state.value.playingSurahNumber != null) {
                    QuranSurahRepository.pausePlayback()
                }
                if (isThai) "✓ พักการเล่นแล้ว (พูด \"เล่นต่อ\" เพื่อฟังต่อ)" else "✓ Paused (say \"Resume\" to continue)"
            }

            matchesAny(lower, "เล่นต่อ", "ฟังต่อ", "ต่อเลย", "resume", "continue") || lower == "เล่น" || lower == "play" -> {
                if (QuranSurahRepository.state.value.playingSurahNumber != null &&
                    QuranSurahRepository.state.value.isPaused
                ) {
                    QuranSurahRepository.resumePlayback(app)
                    if (isThai) "✓ เล่นซูเราะห์ต่อแล้ว" else "✓ Resumed Surah playback"
                } else {
                    when (DashBridgeController.uiState.value.mode) {
                        DashMode.BROWSER -> _uiActions.tryEmit(VoiceUiAction.WEB_PLAY)
                        else -> QuranSurahRepository.togglePauseResume(app)
                    }
                    if (isThai) "✓ เล่นต่อแล้ว" else "✓ Resumed playback"
                }
            }

            matchesAny(lower, "ซูเราะห์ถัดไป", "เพลงถัดไป", "บทถัดไป", "next surah", "next song", "next track") ||
                isCommandPhrase(lower, "ถัดไป", "อันถัดไป", "เล่นถัดไป", "next") -> {
                QuranSurahRepository.playNextSurah(app)
                val num = QuranSurahRepository.state.value.playingSurahNumber ?: 1
                if (isThai) "✓ ข้ามไปซูเราะห์ที่ $num" else "✓ Next Surah #$num"
            }

            matchesAny(lower, "ซูเราะห์ก่อนหน้า", "เพลงก่อนหน้า", "บทก่อนหน้า", "previous surah", "previous song", "previous track") ||
                isCommandPhrase(lower, "ก่อนหน้า", "อันก่อนหน้า", "เล่นก่อนหน้า", "ย้อนกลับ", "previous") -> {
                QuranSurahRepository.playPreviousSurah(app)
                val num = QuranSurahRepository.state.value.playingSurahNumber ?: 1
                if (isThai) "✓ กลับไปซูเราะห์ที่ $num" else "✓ Previous Surah #$num"
            }

            // An Ayah asked for by number or name: "เปิดฟาติฮะ อายะที่ 1", "อายะกุรซี".
            matchesAny(lower, "อายะ", "ayah", "ayat", "verse", "กุรซ", "kursi") &&
                AyahQuery.parse(lower)?.ayah != null -> {
                val asked = AyahQuery.parse(lower)!!
                val ayah = asked.ayah!!
                QuranSurahRepository.playFromAyah(app, asked.surah, ayah)
                val name = QuranSurahUiState.BUILTIN_SURAHS[asked.surah - 1].nameSimple
                if (isThai) "✓ เปิด $name อายะฮ์ $ayah" else "✓ Playing $name, Ayah $ayah"
            }

            // === 2. QUR'AN 114 SURAHS ===
            SurahNameMatcher.namesASurahRequest(lower) -> {
                if (matchesAny(lower, "สุ่ม", "random")) {
                    QuranSurahRepository.playRandomSurah(app)
                    val n = QuranSurahRepository.state.value.playingSurahNumber ?: 1
                    val info = QuranSurahUiState.BUILTIN_SURAHS.getOrNull(n - 1)
                    if (isThai) "✓ สุ่มเปิดซูเราะห์ $n · ${info?.nameSimple.orEmpty()}" else "✓ Playing random Surah $n"
                } else {
                    val surahNum = parseSurahNumber(lower)
                    if (surahNum != null) {
                        QuranSurahRepository.playOrToggleSurah(app, surahNum)
                        val info = QuranSurahUiState.BUILTIN_SURAHS.getOrNull(surahNum - 1)
                        if (isThai) "✓ เปิดซูเราะห์ $surahNum · ${info?.nameSimple.orEmpty()}" else "✓ Playing Surah $surahNum · ${info?.nameSimple.orEmpty()}"
                    } else if (SurahNameMatcher.spokenName(lower).let { it.isEmpty() || it.startsWith("ต่อ") || it.startsWith("เดิม") }) {
                        QuranSurahRepository.togglePauseResume(app)
                        if (isThai) "✓ เปิดอัลกุรอาน (ต่อจากเดิม)" else "✓ Playing Qur'an"
                    } else {
                        // A name was said but not understood: do not carry on with the old Surah.
                        keepSurahPaused = true
                        val name = SurahNameMatcher.spokenName(lower)
                        if (isThai) "ไม่พบซูเราะห์ \"$name\" ลองพูดเป็นเลข เช่น \"เปิดซูเราะห์ที่ 36\""
                        else "No Surah called \"$name\". Try a number, e.g. \"Surah 36\""
                    }
                }
            }

            // === 3. DU'A, ADHKAR, ADHAN & NEARBY MOSQUE / HALAL ===
            matchesAny(lower, "หยุด", "ปิด", "stop", "turn off") && matchesAny(lower, "อะซาน", "adhan") -> {
                com.ruchdir.muslimauto.home.AdhanPlayerManager.stopAdhan(restorePausedMedia = true)
                if (isThai) "✓ หยุดเสียงอะซานแล้ว" else "✓ Stopped Adhan"
            }
            matchesAny(lower, "หยุด", "ปิด", "stop", "turn off") && matchesAny(lower, "ดุอา", "อัซการ", "dua", "adhkar") -> {
                DuaRepository.stopSpeaking()
                if (isThai) "✓ หยุดเสียงดุอาแล้ว" else "✓ Stopped Du'a"
            }
            matchesAny(lower, "เปิดเสียงอะซาน", "เสียงอะซาน", "อะซาน", "adhan") -> {
                keepSurahPaused = true
                com.ruchdir.muslimauto.home.AdhanPlayerManager.playAdhan(
                    context = app,
                    mode = com.ruchdir.muslimauto.home.AdhanAudioMode.SHORT,
                    prayerLabel = "Voice"
                )
                if (isThai) "✓ กำลังเปิดเสียงอะซาน" else "✓ Playing Adhan"
            }
            matchesAny(lower, "มัสยิด", "หามัสยิด", "ที่ละหมาด", "mosque", "masjid") -> {
                com.ruchdir.muslimauto.home.NearbyPlacesRepository.selectCategory(
                    com.ruchdir.muslimauto.home.NearbyPlaceCategory.MOSQUE
                )
                _uiActions.tryEmit(VoiceUiAction.OPEN_NEARBY_MOSQUES)
                if (isThai) "✓ ค้นหามัสยิดใกล้ฉัน" else "✓ Finding nearby mosques"
            }
            matchesAny(lower, "ฮาลาล", "ร้านฮาลาล", "อาหารฮาลาล", "halal") -> {
                com.ruchdir.muslimauto.home.NearbyPlacesRepository.selectCategory(
                    com.ruchdir.muslimauto.home.NearbyPlaceCategory.HALAL_FOOD
                )
                _uiActions.tryEmit(VoiceUiAction.OPEN_NEARBY_HALAL)
                if (isThai) "✓ ค้นหาร้านอาหารฮาลาลใกล้ฉัน" else "✓ Finding nearby Halal food"
            }
            parseDuaRequest(lower) != null -> {
                // The Du'a takes the speakers: a Surah paused for the microphone stays paused.
                keepSurahPaused = true
                val id = parseDuaRequest(lower).orEmpty().ifEmpty {
                    DuaRepository.recommendedDuaId(
                        hourOfDay = java.time.LocalTime.now().hour,
                        weatherCode = com.ruchdir.muslimauto.home.AmbientDashboardRepository.state.value.weatherCode
                    )
                }
                val dua = DuaRepository.items.firstOrNull { it.id == id } ?: DuaRepository.items.first()
                DashBridgeController.setMode(DashMode.HOME)
                // Asking again for the Du'a being read must not stop it.
                if (DuaRepository.playingDuaId.value != dua.id) {
                    DuaRepository.toggleSpeak(app, dua, DashBridgeController.uiState.value.language)
                }
                requestedDuaId = dua.id
                _uiActions.tryEmit(VoiceUiAction.OPEN_DUA)
                if (isThai) "✓ กำลังอ่าน${dua.titleTh}" else "✓ Playing ${dua.titleEn}"
            }
            matchesAny(lower, "ซ้ำอายะห์", "โหมดท่องจำ", "ท่องจำ", "hifz", "loop ayah") -> {
                val mode = QuranSurahRepository.cycleHifzLoopMode()
                when (mode) {
                    com.ruchdir.muslimauto.home.HifzLoopMode.OFF ->
                        if (isThai) "✓ ปิดโหมดเล่นซ้ำอายะห์แล้ว" else "✓ Ayah Loop OFF"
                    com.ruchdir.muslimauto.home.HifzLoopMode.LOOP_3X ->
                        if (isThai) "✓ เปิดโหมดท่องจำ เล่นซ้ำอายะห์ละ 3 รอบ" else "✓ Hifz Loop 3× ON"
                    com.ruchdir.muslimauto.home.HifzLoopMode.LOOP_INFINITE ->
                        if (isThai) "✓ เล่นซ้ำอายะห์เดิมต่อเนื่อง" else "✓ Single Ayah Infinite Loop ON"
                }
            }

            // === 4. NIGHT DIMMER & ADBLOCK ===
            matchesAny(lower, "สว่างปกติ", "ปิดลดแสง", "ปิดโหมดกลางคืน", "normal brightness", "dimmer off") -> {
                NightDimmerManager.setMode(NightDimmerMode.OFF)
                if (isThai) "✓ ปรับความสว่างหน้าจอเป็นปกติ" else "✓ Night dimmer OFF"
            }
            matchesAny(lower, "ลดแสง", "ถนอมสายตา", "โหมดกลางคืน", "night dimmer", "dim screen") -> {
                NightDimmerManager.setMode(NightDimmerMode.ALWAYS_ON)
                if (isThai) "✓ เปิดโหมดลดแสงถนอมสายตากลางคืนแล้ว" else "✓ Night dimmer ON"
            }
            matchesAny(lower, "ปิดบล็อกโฆษณา", "disable adblock", "adblock off") -> {
                com.ruchdir.muslimauto.browser.WebAdBlockManager.setAdBlockEnabled(false)
                if (isThai) "✓ ปิดบล็อกโฆษณาชั่วคราว" else "✓ AdBlock OFF"
            }
            matchesAny(lower, "เปิดบล็อกโฆษณา", "บล็อกโฆษณา", "ข้ามโฆษณา", "enable adblock", "adblock on") -> {
                com.ruchdir.muslimauto.browser.WebAdBlockManager.setAdBlockEnabled(true)
                com.ruchdir.muslimauto.browser.WebAdBlockManager.setYoutubeAutoSkipEnabled(true)
                if (isThai) "✓ เปิดบล็อกโฆษณา & ข้ามโฆษณา YouTube อัตโนมัติ" else "✓ AdBlock & YouTube Auto-Skip ON"
            }
            // === 5. DRIVING SAFETY & SIDE MENU ===
            matchesAny(lower, "ปิดล็อกภาพ", "ปลดล็อกภาพ", "ปลดล็อกวิดีโอ", "unlock video") -> {
                DrivingSafetyManager.setVideoLockWhileDriving(false)
                if (isThai) "✓ ปิดโหมดล็อกภาพขณะขับขี่แล้ว" else "✓ Driving video lock OFF"
            }
            matchesAny(lower, "ล็อกภาพ", "โหมดปลอดภัย", "lock video") -> {
                DrivingSafetyManager.setVideoLockWhileDriving(true)
                if (isThai) "✓ เปิดโหมดล็อกภาพขณะขับขี่แล้ว" else "✓ Driving video lock ON"
            }
            matchesAny(lower, "ปิดความเร็ว", "ซ่อนความเร็ว", "hide speed") -> {
                DrivingSafetyManager.setShowSpeedometer(false)
                if (isThai) "✓ ซ่อนป้ายความเร็วแล้ว" else "✓ Speedometer hidden"
            }
            matchesAny(lower, "เปิดความเร็ว", "แสดงความเร็ว", "show speed") -> {
                DrivingSafetyManager.setShowSpeedometer(true)
                if (isThai) "✓ แสดงป้ายความเร็ว GPS แล้ว" else "✓ Speedometer ON"
            }
            matchesAny(lower, "ปิดเต็มจอ", "ซ่อนอายะห์", "ปิดคาราโอเกะ", "exit fullscreen", "close karaoke") -> {
                _uiActions.tryEmit(VoiceUiAction.CLOSE_KARAOKE)
                if (isThai) "✓ ปิดโหมดแสดงอายะห์เต็มจอแล้ว" else "✓ Closed Fullscreen Karaoke"
            }
            matchesAny(lower, "แสดงอายะห์", "คาราโอเกะ", "เปิดเต็มจอ", "show ayah", "karaoke", "fullscreen quran") -> {
                if (QuranSurahRepository.state.value.playingSurahNumber == null) {
                    QuranSurahRepository.togglePauseResume(app)
                }
                DashBridgeController.setMode(DashMode.HOME)
                _uiActions.tryEmit(VoiceUiAction.OPEN_KARAOKE)
                if (isThai) "✓ เปิดแสดงอายะห์เต็มจอ (คาราโอเกะ)" else "✓ Opened Fullscreen Ayah Karaoke"
            }
            matchesAny(lower, "เปิดฟังเสียงตลอด", "เปิดคำปลุก", "enable wake word", "start wake word") -> {
                setWakeWordEnabled(app, true)
                if (isThai) "✓ เปิดโหมดฟังคำปลุกตลอดแล้ว" else "✓ Always-On Wake Word ON"
            }
            matchesAny(lower, "ปิดฟังเสียงตลอด", "ปิดคำปลุก", "disable wake word", "stop wake word") -> {
                setWakeWordEnabled(app, false)
                if (isThai) "✓ ปิดโหมดฟังคำปลุกตลอดแล้ว" else "✓ Always-On Wake Word OFF"
            }
            matchesAny(lower, "ย่อเมนู", "ซ่อนเมนู", "collapse menu") -> {
                _uiActions.tryEmit(VoiceUiAction.COLLAPSE_DOCK)
                if (isThai) "✓ ย่อแถบเมนูแล้ว" else "✓ Collapsed menu"
            }
            matchesAny(lower, "ขยายเมนู", "แสดงเมนู", "expand menu") -> {
                _uiActions.tryEmit(VoiceUiAction.EXPAND_DOCK)
                if (isThai) "✓ ขยายแถบเมนูแล้ว" else "✓ Expanded menu"
            }

            // === 6. APP MODES ===
            matchesAny(lower, "หน้าแรก", "หน้าหลัก", "กลับหน้าแรก", "home") -> {
                DashBridgeController.selectPhoneTab(PhoneTab.HOME)
                if (isThai) "✓ กลับหน้าหลัก Muslim Auto" else "✓ Switched to Car Home"
            }
            // === 7. EXPLICIT YOUTUBE (REQUIRES YOUTUBE KEYWORD) ===
            matchesAny(lower, "ยูทูปมิวสิก", "ยูทูบมิวสิก", "youtube music") -> {
                keepSurahPaused = true
                DashBridgeController.requestLoadUrl("https://music.youtube.com")
                if (isThai) "✓ เปิด YouTube Music" else "✓ Opening YouTube Music"
            }
            extractExplicitYouTubeQuery(text) != null -> {
                val q = extractExplicitYouTubeQuery(text)!!
                val searchUrl = "https://m.youtube.com/results?search_query=${Uri.encode(q)}"
                keepSurahPaused = true
                DashBridgeController.requestLoadUrl(searchUrl)
                if (isThai) "✓ ค้นหา YouTube: $q" else "✓ Searching YouTube: $q"
            }
            hasExplicitYouTubeKeyword(lower) -> {
                keepSurahPaused = true
                DashBridgeController.requestLoadUrl(DashBridgeController.DEFAULT_HOME_URL)
                if (isThai) "✓ เปิด YouTube" else "✓ Opening YouTube"
            }
            else -> {
                // A Surah named without the word "ซูเราะห์".
                val surahNum = surahSaidAlone(text)
                if (surahNum != null) {
                    keepSurahPaused = true
                    QuranSurahRepository.playOrToggleSurah(app, surahNum)
                    val name = QuranSurahUiState.BUILTIN_SURAHS.getOrNull(surahNum - 1)?.nameSimple.orEmpty()
                    if (isThai) "✓ เปิดซูเราะห์ $surahNum · $name" else "✓ Playing Surah $surahNum · $name"
                } else {
                    // Do NOT open YouTube automatically unless the user explicitly says a YouTube keyword!
                    _state.value = VoiceCommandState(
                        phase = VoicePhase.ERROR,
                        liveTranscript = text,
                        resultFeedback = if (isThai) {
                            "ไม่เข้าใจ \"$text\" (ถ้าจะเปิด YouTube ให้พูด \"ยูทูป $text\")"
                        } else {
                            "Not understood: \"$text\" (say \"YouTube $text\" to search YouTube)"
                        }
                    )
                    // Asking to play something else must not restart the old Surah.
                    val askedToPlay = Regex("^(เปิด|ฟัง|อ่าน|เล่น|play|open)").containsMatchIn(lower)
                    if (resumeSurahAfterwards && !askedToPlay) resumePausedSurah(app)
                    scheduleAutoDismiss(2800L)
                    return
                }
            }
        }

        if (resumeSurahAfterwards && !keepSurahPaused) resumePausedSurah(app)

        _state.value = VoiceCommandState(
            phase = VoicePhase.SUCCESS,
            liveTranscript = text,
            resultFeedback = feedback
        )
        scheduleAutoDismiss(2200L)
    }

    private fun resumePausedSurah(app: Context) {
        val surah = QuranSurahRepository.state.value
        if (surah.playingSurahNumber != null && surah.isPaused) {
            QuranSurahRepository.resumePlayback(app)
        }
    }

    /** The Du'a the car screen should show for the last [VoiceUiAction.OPEN_DUA]. */
    internal var requestedDuaId: String = ""
        private set

    /** Words that name each Du'a, checked in this order. */
    private val DUA_TOPICS = listOf(
        "leaving_home" to listOf("ออกจากบ้าน", "ออกบ้าน", "leaving home", "leave home", "leaving the house"),
        "returning_home" to listOf("กลับถึงบ้าน", "กลับบ้าน", "เข้าบ้าน", "returning home", "coming home"),
        "rain_dua" to listOf("ฝน", "rain"),
        "morning_adhkar" to listOf("เช้า", "morning"),
        "evening_adhkar" to listOf("เย็น", "evening"),
        "riding_vehicle" to listOf("ขึ้นรถ", "ขับขี่", "ขับรถ", "เดินทาง", "ยานพาหนะ", "riding", "driving", "travel")
    )

    // "ดูอา" also starts "ดูอากาศ" and "ดูอาหาร", so it counts only where a Du'a request would go on.
    private val DUA_WORD = Regex(
        "ดุอา|ดุอะ|อัซการ|\\b(du'?a|doa|adhkar)\\b|" +
            "ดูอา(?=$|\\s|์|ฺ|ร|ออก|ขึ้น|ขับ|เดินทาง|ฝน|กลับ|เช้า|เย็น)"
    )

    /**
     * The id of the Du'a asked for, an empty string when none is named, or null when this is not a
     * request for a Du'a at all.
     */
    internal fun parseDuaRequest(lower: String): String? {
        // Coming home could be asked for without saying "Du'a".
        val asksForDua = DUA_WORD.containsMatchIn(lower) ||
            matchesAny(lower, "กลับถึงบ้าน", "returning home")
        if (!asksForDua) return null
        return DUA_TOPICS.firstOrNull { (_, words) -> words.any { lower.contains(it) } }?.first.orEmpty()
    }

    internal fun hasExplicitYouTubeKeyword(lower: String): Boolean {
        return matchesAny(lower, "ยูทูป", "ยูทูบ", "youtube") ||
            Regex("(?:^|\\s)yt(?:\\s|$)").containsMatchIn(lower)
    }

    internal fun extractExplicitYouTubeQuery(raw: String): String? {
        val lower = raw.lowercase(Locale.ROOT)
        if (!hasExplicitYouTubeKeyword(lower)) return null

        // Remove explicit YouTube trigger words & common action verbs to get the clean query
        var q = raw
        val stripPatterns = listOf(
            Regex("ค้นหาในยูทู[ปบ]", RegexOption.IGNORE_CASE),
            Regex("ค้นหายูทู[ปบ]", RegexOption.IGNORE_CASE),
            Regex("หายูทู[ปบ]", RegexOption.IGNORE_CASE),
            Regex("เปิดยูทู[ปบ]", RegexOption.IGNORE_CASE),
            Regex("ดูยูทู[ปบ]", RegexOption.IGNORE_CASE),
            Regex("ในยูทู[ปบ]", RegexOption.IGNORE_CASE),
            Regex("บนยูทู[ปบ]", RegexOption.IGNORE_CASE),
            Regex("ยูทู[ปบ]", RegexOption.IGNORE_CASE),
            Regex("\\bsearch\\s+youtube\\s+for\\b", RegexOption.IGNORE_CASE),
            Regex("\\bsearch\\s+youtube\\b", RegexOption.IGNORE_CASE),
            Regex("\\bopen\\s+youtube\\b", RegexOption.IGNORE_CASE),
            Regex("\\bon\\s+youtube\\b", RegexOption.IGNORE_CASE),
            Regex("\\byoutube\\b", RegexOption.IGNORE_CASE),
            Regex("\\byt\\b", RegexOption.IGNORE_CASE)
        )
        for (pattern in stripPatterns) {
            q = pattern.replace(q, " ")
        }
        val leadingVerbs = listOf(
            "ค้นหา", "เปิด", "เล่น", "ฟัง", "ดู",
            "search for", "search", "play", "watch", "open"
        )
        q = q.trim()
        val qLower = q.lowercase(Locale.ROOT)
        for (v in leadingVerbs) {
            if (qLower.startsWith(v)) {
                q = q.substring(v.length).trim()
                break
            }
        }
        return q.takeIf { it.isNotBlank() }
    }

    internal fun parseSurahNumber(lower: String): Int? = SurahNameMatcher.find(lower)

    /** The Surah meant by words like "เปิดยาซีน". A number only counts when it is all that was said. */
    internal fun surahSaidAlone(raw: String): Int? {
        val trimmed = raw.trim().lowercase(Locale.ROOT)
        val rest = listOf("ค้นหา", "เปิด", "เล่น", "ฟัง", "อ่าน", "play", "open")
            .firstNotNullOfOrNull { verb ->
                trimmed.removePrefix(verb).trim().takeIf { trimmed.startsWith(verb) && it.isNotEmpty() }
            } ?: trimmed
        if (rest.any { it.isDigit() } && rest.toIntOrNull() == null) return null
        return parseSurahNumber(rest)
    }

    internal fun matchesAny(text: String, vararg keywords: String): Boolean {
        return keywords.any { keyword ->
            if (!keyword.startsWith("ปิด")) return@any text.contains(keyword)
            // "เปิด" (turn on) is spelled เ + "ปิด" (turn off), so skip hits preceded by เ.
            var index = text.indexOf(keyword)
            while (index > 0 && text[index - 1] == 'เ') index = text.indexOf(keyword, index + 1)
            index >= 0
        }
    }

    /**
     * True when the whole utterance, minus polite particles, is one of [phrases]. Used for short
     * words such as "next" or "พัก" that also occur inside unrelated sentences.
     */
    internal fun isCommandPhrase(text: String, vararg phrases: String): Boolean {
        val bare = text.replace(Regex("ครับ|ค่ะ|คะ|หน่อย|เลย|ด้วย|\\bplease\\b"), "")
            .replace(Regex("\\s+"), " ")
            .trim()
        return bare in phrases
    }

    internal fun isYouTubeSearchRequest(lower: String): Boolean {
        if (!hasExplicitYouTubeKeyword(lower) || extractExplicitYouTubeQuery(lower) == null) return false
        if (matchesAny(lower, "ยูทูปมิวสิก", "ยูทูบมิวสิก", "youtube music")) return false
        return Regex("^(ค้นหา|หา|search|ยูทู[ปบ]|เปิดยูทู[ปบ]|youtube)").containsMatchIn(lower) ||
            matchesAny(lower, "ในยูทู", "บนยูทู", "on youtube")
    }

    private fun scheduleAutoDismiss(delayMs: Long) {
        mainHandler.removeCallbacks(autoDismissRunnable)
        mainHandler.postDelayed(autoDismissRunnable, delayMs)
    }

    private fun destroyRecognizerLocked() {
        runCatching { speechRecognizer?.cancel() }
        runCatching { speechRecognizer?.destroy() }
        speechRecognizer = null
    }

    private fun destroyWakeRecognizerLocked() {
        runCatching { wakeRecognizer?.cancel() }
        runCatching { wakeRecognizer?.destroy() }
        wakeRecognizer = null
    }
}
