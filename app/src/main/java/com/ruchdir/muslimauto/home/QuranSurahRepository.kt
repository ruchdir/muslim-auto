package com.ruchdir.muslimauto.home

import kotlinx.coroutines.ensureActive
import android.content.Context
import android.media.MediaPlayer
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.PowerManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import kotlin.random.Random

data class QuranReciter(
    val id: String,
    val qdcReciterId: Int,
    val nameEn: String,
    val nameTh: String,
    val nameAr: String,
    val fallbackSurahBaseUrl: String? = null
)

data class QuranSurahInfo(
    val number: Int,
    val nameSimple: String,
    val nameArabic: String,
    val versesCount: Int,
    val meaningEn: String
) {
    /** Sent down after the Hijrah. */
    val isMadani: Boolean get() = number in MADANI

    private companion object {
        val MADANI = setOf(
            2, 3, 4, 5, 8, 9, 13, 22, 24, 33, 47, 48, 49, 55, 57, 58,
            59, 60, 61, 62, 63, 64, 65, 66, 76, 98, 99, 110
        )
    }
}

enum class HifzLoopMode {
    OFF,
    LOOP_3X,
    LOOP_INFINITE
}

/** A Surah listened to lately, and where it was left. */
data class RecentSurah(val surahNumber: Int, val reciterId: String, val positionMs: Int) {
    val positionLabel: String
        get() = (positionMs / 1000).let { String.format(java.util.Locale.US, "%02d:%02d", it / 60, it % 60) }
}

data class QuranSurahUiState(
    val selectedReciterId: String = DEFAULT_RECITER_ID,
    val reciters: List<QuranReciter> = BUILTIN_RECITERS,
    val surahs: List<QuranSurahInfo> = BUILTIN_SURAHS,
    val downloadedSurahs: Set<Int> = emptySet(),
    val downloadingProgress: Map<Int, Int> = emptyMap(),
    val isDownloadingAll: Boolean = false,
    val playingSurahNumber: Int? = null,
    val playingReciterId: String? = null,
    val isPaused: Boolean = false,
    val positionMs: Int = 0,
    val durationMs: Int = 0,
    val isPlayingOfflineFile: Boolean = false,
    val isAudioPreparing: Boolean = false,
    val hifzLoopMode: HifzLoopMode = HifzLoopMode.OFF,
    val hifzRepeatDone: Int = 0,
    val audioUrlsByReciter: Map<String, Map<Int, String>> = emptyMap(),
    val errorMessage: String? = null,
    /** The last few Surahs listened to, the latest first. */
    val recents: List<RecentSurah> = emptyList()
) {
    val activeReciter: QuranReciter
        get() = reciters.firstOrNull { it.id == selectedReciterId } ?: reciters.first()

    val playingReciter: QuranReciter?
        get() = playingReciterId?.let { id -> reciters.firstOrNull { it.id == id } }

    val isActivelyPlaying: Boolean
        get() = playingSurahNumber != null && !isPaused && !isAudioPreparing

    companion object {
        const val DEFAULT_RECITER_ID = "saad_al_ghamdi"
        const val SURAH_AL_KAHF_NUMBER = 18

        /**
         * Returns true during the Islamic Jumu'ah Surah Al-Kahf window:
         * Thursday evening (>= 18:00) through Friday night (23:59).
         */
        fun isFridayKahfWindow(now: java.time.ZonedDateTime = java.time.ZonedDateTime.now()): Boolean {
            return when (now.dayOfWeek) {
                java.time.DayOfWeek.FRIDAY -> now.hour < 19
                java.time.DayOfWeek.THURSDAY -> now.hour >= 18
                else -> false
            }
        }

        val BUILTIN_RECITERS = listOf(
            QuranReciter(
                id = "saad_al_ghamdi",
                qdcReciterId = 13,
                nameEn = "Saad al-Ghamdi",
                nameTh = "เชค ซะอัด อัล-ฆอมิดี",
                nameAr = "سعد الغامدي",
                fallbackSurahBaseUrl = "https://download.quranicaudio.com/quran/sa3d_al-ghaamidi/complete/"
            ),
            QuranReciter(
                id = "mishary_al_afasy",
                qdcReciterId = 7,
                nameEn = "Mishary Al-Afasy",
                nameTh = "เชค มิชารี อัล-อะฟาซี",
                nameAr = "مشاري العفاسي"
            ),
            QuranReciter(
                id = "abdul_baset",
                qdcReciterId = 2,
                nameEn = "AbdulBaset AbdulSamad",
                nameTh = "เชค อับดุลบาซิต อับดุศศอมัด",
                nameAr = "عبد الباسط عبد الصمد"
            ),
            QuranReciter(
                id = "as_sudais",
                qdcReciterId = 3,
                nameEn = "Abdur-Rahman as-Sudais",
                nameTh = "เชค อับดุรเราะห์มาน อัส-สุดัยส์",
                nameAr = "عبد الرحمن السديس"
            ),
            QuranReciter(
                id = "al_husary",
                qdcReciterId = 6,
                nameEn = "Mahmoud Khalil Al-Husary",
                nameTh = "เชค มะห์มูด คอลีล อัล-ฮุศอรี",
                nameAr = "محمود خليل الحصري"
            ),
            QuranReciter(
                id = "al_minshawi",
                qdcReciterId = 9,
                nameEn = "Mohamed Siddiq al-Minshawi",
                nameTh = "เชค มุฮัมมัด ศิดดีก อัล-มินชาวี",
                nameAr = "محمد صديق المنشاوي"
            )
        )

        val BUILTIN_SURAHS: List<QuranSurahInfo> by lazy {
            RAW_114_SURAHS.lines().mapNotNull { line ->
                val p = line.split('|')
                if (p.size < 5) return@mapNotNull null
                QuranSurahInfo(
                    number = p[0].toInt(),
                    nameSimple = p[1],
                    nameArabic = p[2],
                    versesCount = p[3].toInt(),
                    meaningEn = p[4]
                )
            }
        }
    }
}

object QuranSurahRepository {

    private const val PREFS_NAME = "muslimauto_quran_surahs"
    private const val KEY_RECITER_ID = "selected_reciter_id"
    private const val KEY_RECITER_URLS_PREFIX = "qdc_urls_"
    private const val KEY_LAST_SURAH_NUM = "last_surah_number"
    private const val KEY_LAST_RECITER_ID = "last_surah_reciter_id"
    private const val KEY_LAST_POSITION_MS = "last_surah_position_ms"
    private const val KEY_RECENTS = "recent_surahs"
    private const val MAX_RECENTS = 5
    private const val CONNECT_TIMEOUT_MS = 10000
    private const val READ_TIMEOUT_MS = 30000

    private val _state = MutableStateFlow(QuranSurahUiState())
    val state: StateFlow<QuranSurahUiState> = _state.asStateFlow()

    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var downloadAllJob: Job? = null
    private var progressJob: Job? = null
    private val singleDownloadJobs = mutableMapOf<String, Job>()
    private var mediaPlayer: MediaPlayer? = null
    private var preparedPlayer: MediaPlayer? = null
    private var appContextRef: Context? = null
    private var lastSelectedSurahNumber: Int = 1
    private var savedResumeSurahNumber: Int = 0
    private var savedResumeReciterId: String = ""
    private var savedResumePositionMs: Int = 0
    private var initialized = false

    fun initialize(context: Context) {
        val appContext = context.applicationContext
        appContextRef = appContext
        val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val savedReciter = prefs.getString(KEY_RECITER_ID, QuranSurahUiState.DEFAULT_RECITER_ID)
            ?.takeIf { id -> QuranSurahUiState.BUILTIN_RECITERS.any { it.id == id } }
            ?: QuranSurahUiState.DEFAULT_RECITER_ID

        QuranRepository.seedDefaultFavorite(appContext)
        savedResumeSurahNumber = prefs.getInt(KEY_LAST_SURAH_NUM, 0).coerceIn(0, 114)
        savedResumeReciterId = prefs.getString(KEY_LAST_RECITER_ID, "") ?: ""
        savedResumePositionMs = prefs.getInt(KEY_LAST_POSITION_MS, 0).coerceAtLeast(0)
        if (savedResumeSurahNumber in 1..114) {
            lastSelectedSurahNumber = savedResumeSurahNumber
        }

        val cachedUrls = loadCachedReciterUrls(appContext, savedReciter)
        val existingMap = _state.value.audioUrlsByReciter.toMutableMap()
        if (cachedUrls.isNotEmpty()) {
            existingMap[savedReciter] = cachedUrls
        }

        _state.value = _state.value.copy(
            selectedReciterId = savedReciter,
            downloadedSurahs = scanDownloadedSurahs(appContext, savedReciter),
            audioUrlsByReciter = existingMap,
            recents = loadRecents(appContext)
        )

        if (!initialized || cachedUrls.size < 114) {
            initialized = true
            ioScope.launch {
                ensureReciterAudioCatalog(appContext, savedReciter)
            }
        }
    }

    fun selectReciter(context: Context, reciterId: String) {
        val appContext = context.applicationContext
        appContextRef = appContext
        if (QuranSurahUiState.BUILTIN_RECITERS.none { it.id == reciterId }) return
        downloadAllJob?.cancel()
        appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putString(KEY_RECITER_ID, reciterId)
            .apply()

        val cachedUrls = loadCachedReciterUrls(appContext, reciterId)
        val updatedMap = _state.value.audioUrlsByReciter.toMutableMap()
        if (cachedUrls.isNotEmpty()) {
            updatedMap[reciterId] = cachedUrls
        }

        _state.value = _state.value.copy(
            selectedReciterId = reciterId,
            downloadedSurahs = scanDownloadedSurahs(appContext, reciterId),
            downloadingProgress = emptyMap(),
            isDownloadingAll = false,
            audioUrlsByReciter = updatedMap,
            errorMessage = null
        )

        ioScope.launch {
            ensureReciterAudioCatalog(appContext, reciterId)
        }
    }

    fun cycleReciter(context: Context) {
        val list = _state.value.reciters
        val idx = list.indexOfFirst { it.id == _state.value.selectedReciterId }
        val next = list[(idx + 1) % list.size]
        selectReciter(context, next.id)
    }

    /**
     * Toggles pause/resume if [surahNumber] is already the active surah, otherwise starts playing
     * [surahNumber] (automatically continuing from its saved position if available).
     */
    fun playOrToggleSurah(context: Context, surahNumber: Int, startFromBeginning: Boolean = false) {
        val appContext = context.applicationContext
        appContextRef = appContext
        val currentState = _state.value
        val reciter = currentState.activeReciter

        if (!startFromBeginning &&
            currentState.playingSurahNumber == surahNumber &&
            currentState.playingReciterId == reciter.id
        ) {
            if (currentState.isPaused) {
                resumePlayback(appContext)
            } else {
                pausePlayback()
            }
            return
        }

        val initialSeekMs = if (!startFromBeginning &&
            savedResumeSurahNumber == surahNumber &&
            savedResumeReciterId == reciter.id &&
            savedResumePositionMs > 1_500
        ) {
            savedResumePositionMs
        } else {
            0
        }

        startSurahInternal(appContext, reciter, surahNumber, initialSeekMs)
    }

    fun pausePlayback() {
        val currentState = _state.value
        if (currentState.playingSurahNumber == null) return
        progressJob?.cancel()
        progressJob = null

        // An unprepared player has no position yet; keep the saved one intact.
        val ready = mediaPlayer?.takeIf { it === preparedPlayer }
        val pos = runCatching { ready?.currentPosition }.getOrNull()
            ?.coerceAtLeast(0)
            ?: currentState.positionMs
        runCatching {
            if (ready?.isPlaying == true) {
                ready.pause()
            }
        }
        if (ready != null) {
            persistResumePosition(
                surahNumber = currentState.playingSurahNumber,
                reciterId = currentState.playingReciterId ?: currentState.selectedReciterId,
                positionMs = pos
            )
        }
        _state.value = currentState.copy(
            isPaused = true,
            isAudioPreparing = false,
            positionMs = pos
        )
        CarAudioFocusManager.setPausedState(FOCUS_OWNER_ID, paused = true)
    }

    fun resumePlayback(context: Context) {
        val appContext = context.applicationContext
        appContextRef = appContext
        val currentState = _state.value
        val activeSurah = currentState.playingSurahNumber ?: run {
            val target = lastSelectedSurahNumber.coerceIn(1, 114)
            playOrToggleSurah(appContext, target)
            return
        }
        val activeReciter = currentState.playingReciter ?: currentState.activeReciter

        val mp = mediaPlayer
        if (mp != null) {
            QuranRepository.stopAudio()
            DuaRepository.stopSpeaking()
            val surahName = QuranSurahUiState.BUILTIN_SURAHS.getOrNull(activeSurah - 1)?.nameSimple
                ?: "Surah $activeSurah"
            CarAudioFocusManager.acquireFocus(
                context = appContext,
                ownerId = FOCUS_OWNER_ID,
                transient = false,
                title = "$activeSurah. $surahName",
                subtitle = activeReciter.nameEn,
                callbacks = CarAudioFocusManager.FocusCallbacks(
                    onStopRequested = { pausePlayback() },
                    onPlayRequested = { resumePlayback(appContext) },
                    onPauseRequested = { pausePlayback() },
                    onDuckChanged = { ducked ->
                        val vol = if (ducked) 0.25f else 1.0f
                        runCatching { mediaPlayer?.setVolume(vol, vol) }
                    },
                    onSkipNext = { playNextSurah(appContext) },
                    onSkipPrevious = { playPreviousSurah(appContext) }
                )
            )
            if (mp !== preparedPlayer) {
                // Still buffering: onPrepared starts it once the pause flag is cleared.
                _state.value = currentState.copy(isPaused = false, isAudioPreparing = true)
                return
            }
            val resumed = runCatching {
                mp.start()
                true
            }.getOrDefault(false)
            if (resumed) {
                _state.value = currentState.copy(isPaused = false, isAudioPreparing = false)
                startProgressTicker()
                return
            }
        }

        // Player was released or unavailable; reload cleanly from saved position.
        startSurahInternal(appContext, activeReciter, activeSurah, currentState.positionMs, pendingStartVerse)
    }

    fun togglePauseResume(context: Context) {
        val appContext = context.applicationContext
        val currentState = _state.value
        when {
            currentState.playingSurahNumber != null && currentState.isPaused -> resumePlayback(appContext)
            currentState.playingSurahNumber != null && !currentState.isPaused -> pausePlayback()
            else -> {
                val target = if (!isNetworkValidated(appContext) &&
                    currentState.downloadedSurahs.isNotEmpty() &&
                    lastSelectedSurahNumber !in currentState.downloadedSurahs
                ) {
                    currentState.downloadedSurahs.minOrNull() ?: 1
                } else {
                    lastSelectedSurahNumber
                }
                playOrToggleSurah(appContext, target)
            }
        }
    }

    fun seekTo(targetMs: Int) {
        val mp = mediaPlayer ?: return
        val dur = _state.value.durationMs.coerceAtLeast(0)
        val clamped = if (dur > 0) targetMs.coerceIn(0, dur) else targetMs.coerceAtLeast(0)
        hifzLockedVerseNum = -1
        hifzRepeatCounter = 0
        runCatching { mp.seekTo(clamped.toLong(), MediaPlayer.SEEK_CLOSEST) }
        val cur = _state.value
        _state.value = cur.copy(positionMs = clamped)
        cur.playingSurahNumber?.let { num ->
            persistResumePosition(num, cur.playingReciterId ?: cur.selectedReciterId, clamped)
        }
    }

    /** Numbers each start, so a slow one that has been overtaken does not begin playing. */
    private var startRequest = 0L

    /** The Ayah still to be found in the recording, kept in case the start is paused and resumed. */
    private var pendingStartVerse: Int? = null

    private fun startSurahInternal(
        appContext: Context,
        reciter: QuranReciter,
        surahNumber: Int,
        initialSeekMs: Int,
        startVerse: Int? = null
    ) {
        val request = ++startRequest
        pendingStartVerse = startVerse
        QuranRepository.stopAudio()
        DuaRepository.stopSpeaking()
        releasePlayerOnly()
        lastSelectedSurahNumber = surahNumber

        persistResumePosition(surahNumber, reciter.id, initialSeekMs)

        val offlineFile = localAudioFile(appContext, reciter.id, surahNumber)
        val hasOffline = offlineFile.exists() && offlineFile.length() > 0L

        _state.value = _state.value.copy(
            playingSurahNumber = surahNumber,
            playingReciterId = reciter.id,
            isPaused = false,
            positionMs = initialSeekMs,
            durationMs = 0,
            isPlayingOfflineFile = hasOffline,
            isAudioPreparing = true,
            errorMessage = null
        )

        ioScope.launch {
            val localFile = if (hasOffline) offlineFile else null
            val remoteUrl = if (hasOffline) {
                null
            } else {
                resolveRemoteAudioUrl(appContext, reciter, surahNumber)
            }

            if (localFile == null && remoteUrl.isNullOrBlank()) {
                _state.value = _state.value.copy(
                    playingSurahNumber = null,
                    playingReciterId = null,
                    isPaused = false,
                    positionMs = 0,
                    durationMs = 0,
                    isAudioPreparing = false,
                    errorMessage = "Audio unavailable offline"
                )
                return@launch
            }

            // Without exact timings the Surah starts from its beginning, never part way into an Ayah.
            val seekMs = if (startVerse != null && startVerse > 1) {
                QuranKaraokeSyncRepository.verseStartMs(appContext, reciter, surahNumber, startVerse) ?: 0
            } else {
                initialSeekMs
            }

            withContext(Dispatchers.Main) {
                val latest = _state.value
                if (request != startRequest ||
                    latest.playingSurahNumber != surahNumber || latest.playingReciterId != reciter.id
                ) {
                    return@withContext
                }
                pendingStartVerse = null
                // Loads the timings, so the current Ayah can be shown while this Surah plays.
                if (startVerse != null) {
                    QuranKaraokeSyncRepository.ensureLoaded(appContext, surahNumber, reciter)
                }
                startMediaPlayer(
                    appContext = appContext,
                    localFile = localFile,
                    remoteUrl = remoteUrl,
                    surahNumber = surahNumber,
                    reciter = reciter,
                    initialSeekMs = seekMs
                )
            }
        }
    }

    fun playNextSurah(context: Context) {
        val current = _state.value.playingSurahNumber ?: 0
        val next = if (current >= 114) 1 else current + 1
        playOrToggleSurah(context, next, startFromBeginning = true)
    }

    fun playPreviousSurah(context: Context) {
        val current = _state.value.playingSurahNumber ?: 1
        val prev = if (current <= 1) 114 else current - 1
        playOrToggleSurah(context, prev, startFromBeginning = true)
    }

    fun playRandomSurah(context: Context) {
        val appContext = context.applicationContext
        playOrToggleSurah(appContext, pickRandomSurah(appContext), startFromBeginning = true)
    }

    /** Starts at a random Ayah of a random Surah; recitation carries on into the Surahs after it. */
    /** Recites a Surah starting from one of its Ayahs. */
    fun playFromAyah(context: Context, surah: Int, ayah: Int) {
        val appContext = context.applicationContext
        appContextRef = appContext
        startSurahInternal(appContext, _state.value.activeReciter, surah, 0, ayah)
    }

    fun playRandomAyah(context: Context, random: Random = Random.Default) {
        val appContext = context.applicationContext
        appContextRef = appContext
        val surah = pickRandomSurah(appContext, random)
        val verse = random.nextInt(QuranSurahUiState.BUILTIN_SURAHS[surah - 1].versesCount) + 1
        startSurahInternal(appContext, _state.value.activeReciter, surah, 0, verse)
    }

    /** Another Surah than the one playing; offline, one of those downloaded. */
    private fun pickRandomSurah(appContext: Context, random: Random = Random.Default): Int {
        val currentState = _state.value
        val online = isNetworkValidated(appContext)
        val pool = if (!online && currentState.downloadedSurahs.isNotEmpty()) {
            currentState.downloadedSurahs.toList()
        } else {
            (1..114).toList()
        }
        val candidates = if (pool.size > 1 && currentState.playingSurahNumber != null) {
            pool.filter { it != currentState.playingSurahNumber }
        } else {
            pool
        }
        return candidates.randomOrNull(random) ?: 1
    }

    fun togglePlayPauseHome(context: Context) {
        togglePauseResume(context)
    }

    private fun isNetworkValidated(appContext: Context): Boolean {
        val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return true
        val net = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(net) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    }

    fun stopPlayback() {
        val cur = _state.value
        val pos = runCatching { mediaPlayer?.currentPosition }.getOrNull()?.coerceAtLeast(0) ?: cur.positionMs
        if (cur.playingSurahNumber != null && pos > 1_500) {
            persistResumePosition(cur.playingSurahNumber, cur.playingReciterId ?: cur.selectedReciterId, pos)
        }
        releasePlayerOnly()
        CarAudioFocusManager.releaseFocus(FOCUS_OWNER_ID)
        if (_state.value.playingSurahNumber != null || _state.value.isAudioPreparing || _state.value.isPaused) {
            _state.value = _state.value.copy(
                playingSurahNumber = null,
                playingReciterId = null,
                isPaused = false,
                positionMs = 0,
                durationMs = 0,
                isPlayingOfflineFile = false,
                isAudioPreparing = false
            )
        }
    }

    fun downloadSurah(context: Context, surahNumber: Int) {
        val appContext = context.applicationContext
        val reciter = _state.value.activeReciter
        val key = "${reciter.id}:$surahNumber"
        if (singleDownloadJobs[key]?.isActive == true) return
        val outFile = localAudioFile(appContext, reciter.id, surahNumber)
        if (outFile.exists() && outFile.length() > 0L) {
            refreshDownloadedSet(appContext, reciter.id)
            return
        }

        val job = ioScope.launch {
            updateProgress(surahNumber, 0)
            val ok = downloadSurahInternal(appContext, reciter, surahNumber) { isActive }
            if (!isActive) return@launch
            clearProgress(surahNumber)
            refreshDownloadedSet(appContext, reciter.id)
            if (!ok) {
                _state.value = _state.value.copy(errorMessage = "Download failed for Surah $surahNumber")
            }
        }
        singleDownloadJobs[key] = job
    }

    fun downloadAllSurahs(context: Context) {
        val appContext = context.applicationContext
        if (downloadAllJob?.isActive == true) return
        val reciter = _state.value.activeReciter

        _state.value = _state.value.copy(isDownloadingAll = true, errorMessage = null)
        downloadAllJob = ioScope.launch {
            try {
                ensureReciterAudioCatalog(appContext, reciter.id)
                for (surahNum in 1..114) {
                    if (!isActive || _state.value.selectedReciterId != reciter.id) break
                    val file = localAudioFile(appContext, reciter.id, surahNum)
                    if (file.exists() && file.length() > 0L) continue
                    updateProgress(surahNum, 0)
                    downloadSurahInternal(appContext, reciter, surahNum) { isActive }
                    ensureActive()
                    clearProgress(surahNum)
                    refreshDownloadedSet(appContext, reciter.id)
                }
            } finally {
                // A canceled job may end after a newer one has started; leave that one's state alone.
                if (downloadAllJob === coroutineContext[Job]) {
                    _state.value = _state.value.copy(
                        isDownloadingAll = false,
                        downloadingProgress = emptyMap()
                    )
                }
                refreshDownloadedSet(appContext, _state.value.selectedReciterId)
            }
        }
    }

    fun cancelAllDownloads() {
        downloadAllJob?.cancel()
        downloadAllJob = null
        singleDownloadJobs.values.forEach { it.cancel() }
        singleDownloadJobs.clear()
        _state.value = _state.value.copy(
            isDownloadingAll = false,
            downloadingProgress = emptyMap()
        )
    }

    fun deleteDownloadedSurah(context: Context, surahNumber: Int) {
        val appContext = context.applicationContext
        val reciterId = _state.value.selectedReciterId
        val target = localAudioFile(appContext, reciterId, surahNumber)
        runCatching { target.delete() }
        val partFile = File(target.parentFile, "${target.name}.part")
        runCatching { partFile.delete() }
        refreshDownloadedSet(appContext, reciterId)
    }

    private const val FOCUS_OWNER_ID = "quran_surah_player"

    private fun startMediaPlayer(
        appContext: Context,
        localFile: File?,
        remoteUrl: String?,
        surahNumber: Int,
        reciter: QuranReciter,
        initialSeekMs: Int = 0
    ) {
        releasePlayerOnly()
        val reciterId = reciter.id
        val surahName = QuranSurahUiState.BUILTIN_SURAHS.getOrNull(surahNumber - 1)?.nameSimple
            ?: "Surah $surahNumber"

        CarAudioFocusManager.acquireFocus(
            context = appContext,
            ownerId = FOCUS_OWNER_ID,
            transient = false,
            title = "$surahNumber. $surahName",
            subtitle = reciter.nameEn,
            callbacks = CarAudioFocusManager.FocusCallbacks(
                onPlayRequested = { resumePlayback(appContext) },
                onPauseRequested = { pausePlayback() },
                onStopRequested = { pausePlayback() },
                onDuckChanged = { ducked ->
                    val vol = if (ducked) 0.25f else 1.0f
                    runCatching { mediaPlayer?.setVolume(vol, vol) }
                },
                onSkipNext = { playNextSurah(appContext) },
                onSkipPrevious = { playPreviousSurah(appContext) }
            )
        )

        runCatching {
            val mp = MediaPlayer().apply {
                setAudioAttributes(CarAudioFocusManager.mediaAudioAttributes)
                setVolume(1.0f, 1.0f)
                // Keep streaming and advancing to the next Surah with the screen off.
                setWakeMode(appContext, PowerManager.PARTIAL_WAKE_LOCK)
                if (localFile != null) {
                    FileInputStream(localFile).use { fis ->
                        setDataSource(fis.fd)
                    }
                } else if (!remoteUrl.isNullOrBlank()) {
                    setDataSource(
                        appContext,
                        Uri.parse(remoteUrl),
                        mapOf("User-Agent" to "Muslim Auto/1.0")
                    )
                } else {
                    error("No audio source")
                }
                setOnPreparedListener { player ->
                    if (_state.value.playingSurahNumber == surahNumber &&
                        _state.value.playingReciterId == reciterId
                    ) {
                        val dur = runCatching { player.duration }.getOrDefault(0).coerceAtLeast(0)
                        val seekPos = if (initialSeekMs > 0 && (dur == 0 || initialSeekMs < dur - 2_500)) {
                            runCatching { player.seekTo(initialSeekMs.toLong(), MediaPlayer.SEEK_CLOSEST) }
                            initialSeekMs
                        } else {
                            0
                        }
                        preparedPlayer = player
                        val pausedWhilePreparing = _state.value.isPaused
                        _state.value = _state.value.copy(
                            isAudioPreparing = false,
                            positionMs = seekPos,
                            durationMs = dur
                        )
                        if (!pausedWhilePreparing) {
                            player.start()
                            startProgressTicker()
                        }
                    } else {
                        runCatching { player.release() }
                    }
                }
                setOnCompletionListener {
                    if (_state.value.playingSurahNumber == surahNumber &&
                        _state.value.playingReciterId == reciterId
                    ) {
                        persistResumePosition(surahNumber, reciterId, 0)
                        val nextSurah = if (surahNumber >= 114) 1 else surahNumber + 1
                        playOrToggleSurah(appContext, nextSurah, startFromBeginning = true)
                    }
                }
                setOnErrorListener { _, _, _ ->
                    if (localFile != null) {
                        // Offline file may be corrupted; delete and try streaming if online.
                        runCatching { localFile.delete() }
                        refreshDownloadedSet(appContext, reciterId)
                        ioScope.launch {
                            val fallbackUrl = resolveRemoteAudioUrl(appContext, reciter, surahNumber)
                            withContext(Dispatchers.Main) {
                                if (!fallbackUrl.isNullOrBlank() &&
                                    _state.value.playingSurahNumber == surahNumber &&
                                    _state.value.playingReciterId == reciterId
                                ) {
                                    _state.value = _state.value.copy(isPlayingOfflineFile = false)
                                    startMediaPlayer(appContext, null, fallbackUrl, surahNumber, reciter, initialSeekMs)
                                } else {
                                    stopPlayback()
                                    _state.value = _state.value.copy(errorMessage = "Playback failed")
                                }
                            }
                        }
                    } else {
                        if (_state.value.playingSurahNumber == surahNumber) {
                            stopPlayback()
                            _state.value = _state.value.copy(errorMessage = "Playback failed")
                        } else {
                            releasePlayerOnly()
                        }
                    }
                    true
                }
                prepareAsync()
            }
            mediaPlayer = mp
        }.onFailure {
            stopPlayback()
            _state.value = _state.value.copy(errorMessage = "Unable to play Surah $surahNumber")
        }
    }

    @Volatile
    private var karaokePrecisionActive: Boolean = false

    @Volatile
    private var hifzLockedVerseNum: Int = -1

    @Volatile
    private var hifzRepeatCounter: Int = 0

    fun setKaraokePrecisionMode(active: Boolean) {
        karaokePrecisionActive = active
    }

    fun cycleHifzLoopMode(): HifzLoopMode {
        val next = when (_state.value.hifzLoopMode) {
            HifzLoopMode.OFF -> HifzLoopMode.LOOP_3X
            HifzLoopMode.LOOP_3X -> HifzLoopMode.LOOP_INFINITE
            HifzLoopMode.LOOP_INFINITE -> HifzLoopMode.OFF
        }
        setHifzLoopMode(next)
        return next
    }

    fun setHifzLoopMode(mode: HifzLoopMode) {
        hifzLockedVerseNum = -1
        hifzRepeatCounter = 0
        _state.value = _state.value.copy(hifzLoopMode = mode, hifzRepeatDone = 0)
        val app = appContextRef
        val surahNum = _state.value.playingSurahNumber
        if (mode != HifzLoopMode.OFF && app != null && surahNum != null) {
            val reciter = _state.value.playingReciter ?: _state.value.activeReciter
            QuranKaraokeSyncRepository.ensureLoaded(app, surahNum, reciter)
        }
    }

    private fun startProgressTicker() {
        progressJob?.cancel()
        progressJob = ioScope.launch {
            var lastPersistMs = 0L
            while (isActive) {
                val loopActive = _state.value.hifzLoopMode != HifzLoopMode.OFF
                delay(if (karaokePrecisionActive || loopActive) 100L else 500L)
                val mp = mediaPlayer ?: break
                val st = _state.value
                if (st.isPaused || st.playingSurahNumber == null) break
                var pos = runCatching { mp.currentPosition }.getOrNull()?.coerceAtLeast(0) ?: continue
                val dur = runCatching { mp.duration }.getOrNull()?.coerceAtLeast(0) ?: st.durationMs

                // Hifz Ayah Loop memorization engine
                if (st.hifzLoopMode != HifzLoopMode.OFF) {
                    val kData = QuranKaraokeSyncRepository.data.value
                    if (kData.surahNumber == st.playingSurahNumber && kData.timingsByVerse.isNotEmpty()) {
                        if (hifzLockedVerseNum <= 0 || !kData.timingsByVerse.containsKey(hifzLockedVerseNum)) {
                            val ptr = QuranKaraokeSyncRepository.resolvePointer(kData, pos, dur)
                            if (!ptr.isBismillahIntro) {
                                val vNum = kData.verses.getOrNull(ptr.activeVerseIndex)?.verseNumber ?: -1
                                if (vNum > 0 && kData.timingsByVerse.containsKey(vNum)) {
                                    hifzLockedVerseNum = vNum
                                    hifzRepeatCounter = 0
                                }
                            }
                        }
                        val lockedTiming = kData.timingsByVerse[hifzLockedVerseNum]
                        if (lockedTiming != null && lockedTiming.endMs > lockedTiming.startMs + 400) {
                            if (pos >= lockedTiming.endMs - 130) {
                                when (st.hifzLoopMode) {
                                    HifzLoopMode.LOOP_INFINITE -> {
                                        runCatching { mp.seekTo(lockedTiming.startMs.toLong(), MediaPlayer.SEEK_CLOSEST) }
                                        pos = lockedTiming.startMs
                                    }
                                    HifzLoopMode.LOOP_3X -> {
                                        if (hifzRepeatCounter < 2) {
                                            hifzRepeatCounter += 1
                                            runCatching { mp.seekTo(lockedTiming.startMs.toLong(), MediaPlayer.SEEK_CLOSEST) }
                                            pos = lockedTiming.startMs
                                        } else {
                                            // Completed 3 repetitions -> advance cleanly to next Ayah
                                            hifzLockedVerseNum += 1
                                            hifzRepeatCounter = 0
                                        }
                                    }
                                    HifzLoopMode.OFF -> Unit
                                }
                            }
                        }
                    }
                }

                if (pos != st.positionMs || dur != st.durationMs || hifzRepeatCounter != st.hifzRepeatDone) {
                    _state.value = _state.value.copy(
                        positionMs = pos,
                        durationMs = dur,
                        hifzRepeatDone = hifzRepeatCounter
                    )
                }
                val now = System.currentTimeMillis()
                if (now - lastPersistMs >= 3000L) {
                    lastPersistMs = now
                    persistResumePosition(
                        surahNumber = st.playingSurahNumber,
                        reciterId = st.playingReciterId ?: st.selectedReciterId,
                        positionMs = pos
                    )
                }
            }
        }
    }

    private fun persistResumePosition(surahNumber: Int, reciterId: String, positionMs: Int) {
        savedResumeSurahNumber = surahNumber
        savedResumeReciterId = reciterId
        savedResumePositionMs = positionMs.coerceAtLeast(0)
        appContextRef?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            ?.edit()
            ?.putInt(KEY_LAST_SURAH_NUM, savedResumeSurahNumber)
            ?.putString(KEY_LAST_RECITER_ID, savedResumeReciterId)
            ?.putInt(KEY_LAST_POSITION_MS, savedResumePositionMs)
            ?.apply()
        rememberRecent(RecentSurah(surahNumber, reciterId, savedResumePositionMs))
    }

    private fun rememberRecent(entry: RecentSurah) {
        val context = appContextRef ?: return
        val recents = (listOf(entry) + _state.value.recents.filter { it.surahNumber != entry.surahNumber })
            .take(MAX_RECENTS)
        _state.value = _state.value.copy(recents = recents)
        val saved = recents.joinToString(";") { "${it.surahNumber},${it.reciterId},${it.positionMs}" }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putString(KEY_RECENTS, saved)
            .apply()
    }

    private fun loadRecents(context: Context): List<RecentSurah> =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_RECENTS, "").orEmpty()
            .split(';')
            .mapNotNull { line ->
                val fields = line.split(',')
                val surah = fields.getOrNull(0)?.toIntOrNull()?.takeIf { it in 1..114 }
                val position = fields.getOrNull(2)?.toIntOrNull()
                if (surah == null || position == null) null else RecentSurah(surah, fields[1], position)
            }
            .take(MAX_RECENTS)

    internal fun setRecentsForTest(recents: List<RecentSurah>) {
        _state.value = _state.value.copy(recents = recents)
    }

    /** Carries on a Surah from where it was left, with the reciter it was heard in. */
    fun resumeRecent(context: Context, recent: RecentSurah) {
        val appContext = context.applicationContext
        appContextRef = appContext
        val current = _state.value
        if (current.playingSurahNumber == recent.surahNumber && current.playingReciterId == recent.reciterId) {
            if (current.isPaused) resumePlayback(appContext)
            return
        }
        if (current.selectedReciterId != recent.reciterId) selectReciter(appContext, recent.reciterId)
        val position = recent.positionMs.takeIf { it > 1_500 } ?: 0
        startSurahInternal(appContext, _state.value.activeReciter, recent.surahNumber, position)
    }

    private fun releasePlayerOnly() {
        progressJob?.cancel()
        progressJob = null
        mediaPlayer?.let { mp ->
        }
        runCatching { mediaPlayer?.stop() }
        runCatching { mediaPlayer?.release() }
        mediaPlayer = null
        preparedPlayer = null
    }

    private fun downloadSurahInternal(
        appContext: Context,
        reciter: QuranReciter,
        surahNumber: Int,
        isStillWanted: () -> Boolean
    ): Boolean {
        val urlString = resolveRemoteAudioUrl(appContext, reciter, surahNumber) ?: return false
        val outFile = localAudioFile(appContext, reciter.id, surahNumber)
        outFile.parentFile?.mkdirs()
        // One .part per attempt, so a canceled download still winding down can't share it.
        val partFile = File(outFile.parentFile, "${outFile.name}.${System.nanoTime()}.part")

        return runCatching {
            val conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                instanceFollowRedirects = true
                requestMethod = "GET"
                setRequestProperty("User-Agent", "Muslim Auto/1.0")
            }
            try {
                if (conn.responseCode !in 200..299) return@runCatching false
                val totalBytes = conn.contentLengthLong
                var downloadedBytes = 0L
                var lastPct = -1
                conn.inputStream.use { input ->
                    FileOutputStream(partFile).use { output ->
                        val buffer = ByteArray(16 * 1024)
                        while (true) {
                            if (!isStillWanted()) error("Canceled")
                            val read = input.read(buffer)
                            if (read <= 0) break
                            output.write(buffer, 0, read)
                            downloadedBytes += read
                            if (totalBytes > 0) {
                                val pct = ((downloadedBytes * 100L) / totalBytes).toInt().coerceIn(0, 100)
                                if (pct != lastPct && (pct - lastPct >= 4 || pct == 100)) {
                                    lastPct = pct
                                    updateProgress(surahNumber, pct)
                                }
                            }
                        }
                    }
                }
                if (partFile.exists() && partFile.length() > 0L) {
                    if (outFile.exists()) outFile.delete()
                    val renamed = partFile.renameTo(outFile)
                    if (renamed) {
                        // Keep the Ayah timings too, so a random Ayah also works offline.
                        QuranKaraokeSyncRepository.verseStartMs(appContext, reciter, surahNumber, 1)
                        QuranRepository.prefetchSurahStudyData(surahNumber, appContext)
                    }
                    renamed
                } else {
                    partFile.delete()
                    false
                }
            } finally {
                conn.disconnect()
            }
        }.onFailure {
            runCatching { partFile.delete() }
        }.getOrDefault(false)
    }

    private fun resolveRemoteAudioUrl(
        appContext: Context,
        reciter: QuranReciter,
        surahNumber: Int
    ): String? {
        val currentMap = _state.value.audioUrlsByReciter[reciter.id]
        currentMap?.get(surahNumber)?.let { return it }

        val fetched = fetchQdcAudioUrls(reciter.qdcReciterId)
        if (fetched.isNotEmpty()) {
            saveCachedReciterUrls(appContext, reciter.id, fetched)
            val updated = _state.value.audioUrlsByReciter.toMutableMap()
            updated[reciter.id] = fetched
            _state.value = _state.value.copy(audioUrlsByReciter = updated)
            fetched[surahNumber]?.let { return it }
        }

        val base = reciter.fallbackSurahBaseUrl ?: return null
        return String.format(Locale.US, "${base.trimEnd('/')}/%03d.mp3", surahNumber)
    }

    private fun ensureReciterAudioCatalog(appContext: Context, reciterId: String) {
        val reciter = QuranSurahUiState.BUILTIN_RECITERS.firstOrNull { it.id == reciterId } ?: return
        val existing = _state.value.audioUrlsByReciter[reciterId]
        if (existing != null && existing.size >= 114) return
        val fetched = fetchQdcAudioUrls(reciter.qdcReciterId)
        if (fetched.isNotEmpty()) {
            saveCachedReciterUrls(appContext, reciterId, fetched)
            val updated = _state.value.audioUrlsByReciter.toMutableMap()
            updated[reciterId] = fetched
            _state.value = _state.value.copy(audioUrlsByReciter = updated)
        }
    }

    private fun fetchQdcAudioUrls(qdcReciterId: Int): Map<Int, String> {
        return runCatching {
            val url = "https://api.qurancdn.com/api/qdc/audio/reciters/$qdcReciterId/audio_files"
            val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                requestMethod = "GET"
                setRequestProperty("User-Agent", "Muslim Auto/1.0")
            }
            try {
                if (conn.responseCode !in 200..299) return@runCatching emptyMap()
                val body = conn.inputStream.bufferedReader().use { it.readText() }
                val files = JSONObject(body).optJSONArray("audio_files") ?: return@runCatching emptyMap()
                buildMap {
                    for (i in 0 until files.length()) {
                        val obj = files.optJSONObject(i) ?: continue
                        val chapterId = obj.optInt("chapter_id")
                        val audioUrl = obj.optString("audio_url")
                        if (chapterId in 1..114 && audioUrl.isNotBlank()) {
                            put(chapterId, audioUrl)
                        }
                    }
                }
            } finally {
                conn.disconnect()
            }
        }.getOrDefault(emptyMap())
    }

    private fun localAudioDir(appContext: Context, reciterId: String): File {
        return File(appContext.filesDir, "quran_surah_audio/$reciterId")
    }

    private fun localAudioFile(appContext: Context, reciterId: String, surahNumber: Int): File {
        val name = String.format(Locale.US, "%03d.mp3", surahNumber)
        return File(localAudioDir(appContext, reciterId), name)
    }

    private fun scanDownloadedSurahs(appContext: Context, reciterId: String): Set<Int> {
        val dir = localAudioDir(appContext, reciterId)
        val files = dir.listFiles() ?: return emptySet()
        return files.mapNotNull { file ->
            if (!file.isFile || !file.name.endsWith(".mp3") || file.length() <= 0L) return@mapNotNull null
            file.name.removeSuffix(".mp3").toIntOrNull()?.takeIf { it in 1..114 }
        }.toSet()
    }

    private fun refreshDownloadedSet(appContext: Context, reciterId: String) {
        if (_state.value.selectedReciterId != reciterId) return
        _state.value = _state.value.copy(
            downloadedSurahs = scanDownloadedSurahs(appContext, reciterId)
        )
    }

    private fun updateProgress(surahNumber: Int, pct: Int) {
        val updated = _state.value.downloadingProgress.toMutableMap()
        updated[surahNumber] = pct
        _state.value = _state.value.copy(downloadingProgress = updated)
    }

    private fun clearProgress(surahNumber: Int) {
        val updated = _state.value.downloadingProgress.toMutableMap()
        updated.remove(surahNumber)
        _state.value = _state.value.copy(downloadingProgress = updated)
    }

    private fun saveCachedReciterUrls(
        appContext: Context,
        reciterId: String,
        map: Map<Int, String>
    ) {
        val json = JSONObject()
        map.forEach { (k, v) -> json.put(k.toString(), v) }
        appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putString("$KEY_RECITER_URLS_PREFIX$reciterId", json.toString())
            .apply()
    }

    private fun loadCachedReciterUrls(appContext: Context, reciterId: String): Map<Int, String> {
        val raw = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString("$KEY_RECITER_URLS_PREFIX$reciterId", null) ?: return emptyMap()
        return runCatching {
            val json = JSONObject(raw)
            buildMap {
                json.keys().forEach { key ->
                    val ch = key.toIntOrNull()
                    val url = json.optString(key)
                    if (ch != null && ch in 1..114 && url.isNotBlank()) {
                        put(ch, url)
                    }
                }
            }
        }.getOrDefault(emptyMap())
    }
}

private const val RAW_114_SURAHS = """1|Al-Fatihah|الفاتحة|7|The Opener
2|Al-Baqarah|البقرة|286|The Cow
3|Ali 'Imran|آل عمران|200|Family of Imran
4|An-Nisa|النساء|176|The Women
5|Al-Ma'idah|المائدة|120|The Table Spread
6|Al-An'am|الأنعام|165|The Cattle
7|Al-A'raf|الأعراف|206|The Heights
8|Al-Anfal|الأنفال|75|The Spoils of War
9|At-Tawbah|التوبة|129|The Repentance
10|Yunus|يونس|109|Jonah
11|Hud|هود|123|Hud
12|Yusuf|يوسف|111|Joseph
13|Ar-Ra'd|الرعد|43|The Thunder
14|Ibrahim|ابراهيم|52|Abraham
15|Al-Hijr|الحجر|99|The Rocky Tract
16|An-Nahl|النحل|128|The Bee
17|Al-Isra|الإسراء|111|The Night Journey
18|Al-Kahf|الكهف|110|The Cave
19|Maryam|مريم|98|Mary
20|Taha|طه|135|Ta-Ha
21|Al-Anbya|الأنبياء|112|The Prophets
22|Al-Hajj|الحج|78|The Pilgrimage
23|Al-Mu'minun|المؤمنون|118|The Believers
24|An-Nur|النور|64|The Light
25|Al-Furqan|الفرقان|77|The Criterion
26|Ash-Shu'ara|الشعراء|227|The Poets
27|An-Naml|النمل|93|The Ant
28|Al-Qasas|القصص|88|The Stories
29|Al-'Ankabut|العنكبوت|69|The Spider
30|Ar-Rum|الروم|60|The Romans
31|Luqman|لقمان|34|Luqman
32|As-Sajdah|السجدة|30|The Prostration
33|Al-Ahzab|الأحزاب|73|The Combined Forces
34|Saba|سبإ|54|Sheba
35|Fatir|فاطر|45|Originator
36|Ya-Sin|يس|83|Ya Sin
37|As-Saffat|الصافات|182|Those who set the Ranks
38|Sad|ص|88|The Letter "Saad"
39|Az-Zumar|الزمر|75|The Troops
40|Ghafir|غافر|85|The Forgiver
41|Fussilat|فصلت|54|Explained in Detail
42|Ash-Shuraa|الشورى|53|The Consultation
43|Az-Zukhruf|الزخرف|89|The Ornaments of Gold
44|Ad-Dukhan|الدخان|59|The Smoke
45|Al-Jathiyah|الجاثية|37|The Crouching
46|Al-Ahqaf|الأحقاف|35|The Wind-Curved Sandhills
47|Muhammad|محمد|38|Muhammad
48|Al-Fath|الفتح|29|The Victory
49|Al-Hujurat|الحجرات|18|The Rooms
50|Qaf|ق|45|The Letter "Qaf"
51|Adh-Dhariyat|الذاريات|60|The Winnowing Winds
52|At-Tur|الطور|49|The Mount
53|An-Najm|النجم|62|The Star
54|Al-Qamar|القمر|55|The Moon
55|Ar-Rahman|الرحمن|78|The Beneficent
56|Al-Waqi'ah|الواقعة|96|The Inevitable
57|Al-Hadid|الحديد|29|The Iron
58|Al-Mujadila|المجادلة|22|The Pleading Woman
59|Al-Hashr|الحشر|24|The Exile
60|Al-Mumtahanah|الممتحنة|13|She that is to be examined
61|As-Saf|الصف|14|The Ranks
62|Al-Jumu'ah|الجمعة|11|The Congregation, Friday
63|Al-Munafiqun|المنافقون|11|The Hypocrites
64|At-Taghabun|التغابن|18|The Mutual Disillusion
65|At-Talaq|الطلاق|12|The Divorce
66|At-Tahrim|التحريم|12|The Prohibition
67|Al-Mulk|الملك|30|The Sovereignty
68|Al-Qalam|القلم|52|The Pen
69|Al-Haqqah|الحاقة|52|The Reality
70|Al-Ma'arij|المعارج|44|The Ascending Stairways
71|Nuh|نوح|28|Noah
72|Al-Jinn|الجن|28|The Jinn
73|Al-Muzzammil|المزمل|20|The Enshrouded One
74|Al-Muddaththir|المدثر|56|The Cloaked One
75|Al-Qiyamah|القيامة|40|The Resurrection
76|Al-Insan|الانسان|31|The Man
77|Al-Mursalat|المرسلات|50|The Emissaries
78|An-Naba|النبإ|40|The Tidings
79|An-Nazi'at|النازعات|46|Those who drag forth
80|'Abasa|عبس|42|He Frowned
81|At-Takwir|التكوير|29|The Overthrowing
82|Al-Infitar|الإنفطار|19|The Cleaving
83|Al-Mutaffifin|المطففين|36|The Defrauding
84|Al-Inshiqaq|الإنشقاق|25|The Sundering
85|Al-Buruj|البروج|22|The Mansions of the Stars
86|At-Tariq|الطارق|17|The Nightcommer
87|Al-A'la|الأعلى|19|The Most High
88|Al-Ghashiyah|الغاشية|26|The Overwhelming
89|Al-Fajr|الفجر|30|The Dawn
90|Al-Balad|البلد|20|The City
91|Ash-Shams|الشمس|15|The Sun
92|Al-Layl|الليل|21|The Night
93|Ad-Duhaa|الضحى|11|The Morning Hours
94|Ash-Sharh|الشرح|8|The Relief
95|At-Tin|التين|8|The Fig
96|Al-'Alaq|العلق|19|The Clot
97|Al-Qadr|القدر|5|The Power
98|Al-Bayyinah|البينة|8|The Clear Proof
99|Az-Zalzalah|الزلزلة|8|The Earthquake
100|Al-'Adiyat|العاديات|11|The Courser
101|Al-Qari'ah|القارعة|11|The Calamity
102|At-Takathur|التكاثر|8|The Rivalry in world increase
103|Al-'Asr|العصر|3|The Declining Day
104|Al-Humazah|الهمزة|9|The Traducer
105|Al-Fil|الفيل|5|The Elephant
106|Quraysh|قريش|4|Quraysh
107|Al-Ma'un|الماعون|7|The Small kindnesses
108|Al-Kawthar|الكوثر|3|The Abundance
109|Al-Kafirun|الكافرون|6|The Disbelievers
110|An-Nasr|النصر|3|The Divine Support
111|Al-Masad|المسد|5|The Palm Fiber
112|Al-Ikhlas|الإخلاص|4|The Sincerity
113|Al-Falaq|الفلق|5|The Daybreak
114|An-Nas|الناس|6|Mankind"""
