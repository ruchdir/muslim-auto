package com.ruchdir.muslimauto.home

import android.content.Context
import android.media.MediaPlayer
import android.net.Uri
import android.os.Handler
import android.os.Looper
import com.ruchdir.muslimauto.state.AppLanguage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.time.LocalDate
import java.util.Locale
import java.util.zip.GZIPInputStream
import kotlin.random.Random

data class DailyQuranAyah(
    val verseKey: String,
    val surahNumber: Int,
    val surahNameEn: String,
    val surahNameAr: String,
    val arabicUthmani: String,
    val translationTh: String,
    val translationEn: String,
    val audioUrl: String?,
    val fetchedDate: String
)

data class QuranWordItem(
    val position: Int,
    val arabic: String,
    val transliteration: String,
    val translation: String
)

data class QuranUiState(
    val isLoading: Boolean = false,
    val isPlayingAudio: Boolean = false,
    val ayah: DailyQuranAyah = FALLBACK_AYAH,
    val bookmarks: List<DailyQuranAyah> = emptyList(),
    val wordsVerseKey: String? = null,
    val words: List<QuranWordItem> = emptyList(),
    val isWordsLoading: Boolean = false,
    val tafsirVerseKey: String? = null,
    val tafsirText: String? = null,
    val isTafsirLoading: Boolean = false,
    val isOfflinePackReady: Boolean = false,
    val errorMessage: String? = null
) {
    fun isBookmarked(verseKey: String = ayah.verseKey): Boolean =
        bookmarks.any { it.verseKey == verseKey }

    companion object {
        val FALLBACK_AYAH = DailyQuranAyah(
            verseKey = "94:6",
            surahNumber = 94,
            surahNameEn = "Ash-Sharh",
            surahNameAr = "الشرح",
            arabicUthmani = "إِنَّ مَعَ ٱلْعُسْرِ يُسْرًا",
            translationTh = "แท้จริงพร้อมกับความยากลำบากนั้นย่อมมีความง่ายดายเสมอ",
            translationEn = "Indeed, with hardship [will be] ease.",
            audioUrl = "https://everyayah.com/data/Ghamadi_40kbps/094006.mp3",
            fetchedDate = ""
        )
    }
}

object QuranRepository {

    private const val PREFS_NAME = "muslimauto_daily_quran"
    private const val KEY_DATE = "date"
    private const val KEY_VERSE_KEY = "verse_key"
    private const val KEY_SURAH_NUM = "surah_num"
    private const val KEY_SURAH_EN = "surah_en"
    private const val KEY_SURAH_AR = "surah_ar"
    private const val KEY_ARABIC = "arabic"
    private const val KEY_TRANS_TH = "trans_th"
    private const val KEY_TRANS_EN = "trans_en"
    private const val KEY_AUDIO_URL = "audio_url"
    private const val KEY_BOOKMARKS = "bookmarks_json"
    private const val KEY_DEFAULT_FAVORITE = "default_favorite_added"

    private const val OFFLINE_ASSET_UNCOMPRESSED = "quran_verses_th_en.tsv"
    private const val OFFLINE_ASSET_FILE = "quran_verses_th_en.tsv.gz"
    private const val QDC_RECITER_SAAD_AL_GHAMDI = 13
    private const val MAX_SURAH = 114
    private const val CONNECT_TIMEOUT_MS = 8000
    private const val READ_TIMEOUT_MS = 12000

    private val SUP_REGEX = Regex("<sup[^>]*>.*?</sup>", RegexOption.IGNORE_CASE)
    private val HTML_TAG_REGEX = Regex("<[^>]+>")

    private val _state = MutableStateFlow(QuranUiState())
    val state: StateFlow<QuranUiState> = _state.asStateFlow()

    private val mainHandler = Handler(Looper.getMainLooper())
    private val audioScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var mediaPlayer: MediaPlayer? = null
    private var segmentMonitorRunnable: Runnable? = null
    private var playbackToken: Long = 0L

    private val chapterMetaCache = mutableMapOf<Int, ChapterMeta>()
    private val tafsirCache = mutableMapOf<String, String>()
    private val wordsCache = mutableMapOf<String, List<QuranWordItem>>()

    @Volatile
    private var bundledVersesMap: Map<String, OfflineVerseRecord>? = null

    @Volatile
    private var bundledVersesList: List<OfflineVerseRecord>? = null
    private val bundleLock = Any()

    private data class ChapterMeta(
        val nameSimple: String,
        val nameArabic: String,
        val versesCount: Int
    )

    private data class OfflineVerseRecord(
        val verseKey: String,
        val arabic: String,
        val translationTh: String,
        val translationEn: String
    )

    private data class ReciterSegmentAudio(
        val surahMp3Url: String,
        val startMs: Int,
        val endMs: Int
    )

    suspend fun ensureDailyAyah(context: Context, forceRandom: Boolean = false) {
        val appContext = context.applicationContext
        val today = LocalDate.now().toString()
        val savedBookmarks = loadBookmarksFromPrefs(appContext)

        withContext(Dispatchers.IO) {
            ensureBundledOfflinePack(appContext)
        }

        if (!forceRandom) {
            val cached = loadFromPrefs(appContext)
            if (cached != null && cached.fetchedDate == today) {
                val cachedTafsir = lookupTafsirOfflineOnly(appContext, cached.verseKey)
                val cachedWords = lookupWordsOfflineOnly(appContext, cached.verseKey)
                _state.value = _state.value.copy(
                    ayah = cached,
                    bookmarks = savedBookmarks,
                    wordsVerseKey = if (cachedWords != null) cached.verseKey else null,
                    words = cachedWords ?: emptyList(),
                    tafsirVerseKey = if (cachedTafsir != null) cached.verseKey else null,
                    tafsirText = cachedTafsir,
                    isOfflinePackReady = !bundledVersesList.isNullOrEmpty(),
                    isLoading = false,
                    errorMessage = null
                )
                return
            }
        }

        _state.value = _state.value.copy(
            isLoading = true,
            bookmarks = savedBookmarks,
            isOfflinePackReady = !bundledVersesList.isNullOrEmpty(),
            errorMessage = null
        )

        val fetched = withContext(Dispatchers.IO) {
            pickRandomOfflineAyah(today) ?: fetchRandomVerse(today)
        }
        applyFetchedAyah(appContext, fetched, savedBookmarks)
    }

    suspend fun loadAdjacentAyah(context: Context, step: Int = 1) {
        val appContext = context.applicationContext
        val today = LocalDate.now().toString()
        val current = _state.value.ayah
        val savedBookmarks = loadBookmarksFromPrefs(appContext)

        _state.value = _state.value.copy(
            isLoading = true,
            bookmarks = savedBookmarks,
            errorMessage = null
        )

        val fetched = withContext(Dispatchers.IO) {
            ensureBundledOfflinePack(appContext)
            val nextKey = resolveAdjacentVerseKey(current.verseKey, step) ?: return@withContext null
            lookupOfflineAyah(nextKey, today) ?: fetchVerseByKey(nextKey, today)
        }
        applyFetchedAyah(appContext, fetched, savedBookmarks)
    }

    fun toggleBookmark(context: Context, ayah: DailyQuranAyah = _state.value.ayah) {
        val appContext = context.applicationContext
        val currentList = loadBookmarksFromPrefs(appContext).toMutableList()
        val existingIdx = currentList.indexOfFirst { it.verseKey == ayah.verseKey }
        if (existingIdx >= 0) {
            currentList.removeAt(existingIdx)
        } else {
            currentList.add(0, ayah)
        }
        saveBookmarksToPrefs(appContext, currentList)
        _state.value = _state.value.copy(bookmarks = currentList)
    }

    /** Ayat al-Kursi starts out among the favourites. Once taken out, it stays out. */
    fun seedDefaultFavorite(context: Context) {
        val app = context.applicationContext
        val prefs = app.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (prefs.getBoolean(KEY_DEFAULT_FAVORITE, false)) return
        val verse = getSurahVersesOffline(app, 2).firstOrNull { it.verseNumber == 255 } ?: return
        prefs.edit().putBoolean(KEY_DEFAULT_FAVORITE, true).apply()
        if (verse.verseKey !in favoriteKeys(app)) {
            toggleFavorite(app, QuranSurahUiState.BUILTIN_SURAHS[1], verse)
        }
    }

    /** The Ayahs marked with a heart, the latest first. */
    fun favorites(context: Context): List<DailyQuranAyah> = loadBookmarksFromPrefs(context.applicationContext)

    /** The saved recitation of one Ayah if the phone has it, otherwise where to stream it from. */
    fun ayahAudioSource(context: Context, verseKey: String): String? =
        localAyahAudioFile(context.applicationContext, verseKey)?.takeIf { it.length() > 0L }?.path
            ?: buildSaadAlGhamdiAyahUrl(verseKey)

    /** The Ayahs marked with a heart, as verse keys. */
    fun favoriteKeys(context: Context): Set<String> =
        loadBookmarksFromPrefs(context.applicationContext).mapTo(HashSet()) { it.verseKey }

    /** Adds an Ayah read in a Surah to the favourites, or takes it out again. */
    fun toggleFavorite(context: Context, surah: QuranSurahInfo, verse: SurahVerseItem) = toggleBookmark(
        context,
        DailyQuranAyah(
            verseKey = verse.verseKey,
            surahNumber = surah.number,
            surahNameEn = surah.nameSimple,
            surahNameAr = surah.nameArabic,
            arabicUthmani = verse.arabic,
            translationTh = verse.translationTh,
            translationEn = verse.translationEn,
            audioUrl = buildSaadAlGhamdiAyahUrl(verse.verseKey),
            fetchedDate = ""
        )
    )

    /** Word-by-word meanings for a whole Surah: from the phone if saved, otherwise fetched once. */
    suspend fun surahWords(context: Context, surah: Int): Map<String, List<QuranWordItem>> =
        withContext(Dispatchers.IO) {
            val app = context.applicationContext
            if (lookupWordsOfflineOnly(app, "$surah:1") == null) fetchAndCacheSurahWords(app, surah)
            wordsCache.keys.toList().filter { it.startsWith("$surah:") }
                .associateWith { wordsCache.getValue(it) }
        }

    fun selectAyah(context: Context, ayah: DailyQuranAyah) {
        val appContext = context.applicationContext
        val today = LocalDate.now().toString()
        val updated = ayah.copy(fetchedDate = today)
        stopAudio()
        saveToPrefs(appContext, updated)
        val savedBookmarks = loadBookmarksFromPrefs(appContext)
        val cachedTafsir = lookupTafsirOfflineOnly(appContext, updated.verseKey)
        val cachedWords = lookupWordsOfflineOnly(appContext, updated.verseKey)
        _state.value = _state.value.copy(
            ayah = updated,
            bookmarks = savedBookmarks,
            wordsVerseKey = if (cachedWords != null) updated.verseKey else null,
            words = cachedWords ?: emptyList(),
            isWordsLoading = false,
            tafsirVerseKey = if (cachedTafsir != null) updated.verseKey else null,
            tafsirText = cachedTafsir,
            isTafsirLoading = false,
            isLoading = false,
            errorMessage = null
        )
    }

    suspend fun ensureTafsir(verseKey: String = _state.value.ayah.verseKey, context: Context? = null) {
        val appContext = context?.applicationContext
        lookupTafsirOfflineOnly(appContext, verseKey)?.let { cached ->
            if (_state.value.ayah.verseKey == verseKey) {
                _state.value = _state.value.copy(
                    tafsirVerseKey = verseKey,
                    tafsirText = cached,
                    isTafsirLoading = false
                )
            }
            return
        }

        val parts = verseKey.split(":")
        val surah = parts.getOrNull(0)?.toIntOrNull()?.takeIf { it in 1..MAX_SURAH } ?: return
        val ayah = parts.getOrNull(1)?.toIntOrNull()?.takeIf { it >= 1 } ?: return

        if (_state.value.ayah.verseKey == verseKey) {
            _state.value = _state.value.copy(
                tafsirVerseKey = verseKey,
                tafsirText = null,
                isTafsirLoading = true
            )
        }

        val fetchedText = withContext(Dispatchers.IO) {
            fetchAndCacheSurahTafsir(appContext, surah)
            tafsirCache[verseKey] ?: run {
                val json = getJson("https://ummahapi.com/api/tafsir/ibn_kathir/surah/$surah/ayah/$ayah")
                    ?: return@run null
                json.optJSONObject("data")
                    ?.optJSONObject("tafsir")
                    ?.optString("text")
                    ?.let { formatTafsirParagraphs(it) }
                    ?.takeIf { it.isNotBlank() }
                    ?.also { tafsirCache[verseKey] = it }
            }
        }

        if (_state.value.ayah.verseKey == verseKey) {
            _state.value = _state.value.copy(
                tafsirVerseKey = verseKey,
                tafsirText = fetchedText,
                isTafsirLoading = false
            )
        }
    }

    suspend fun ensureWords(verseKey: String = _state.value.ayah.verseKey, context: Context? = null) {
        val appContext = context?.applicationContext
        lookupWordsOfflineOnly(appContext, verseKey)?.let { cached ->
            if (_state.value.ayah.verseKey == verseKey) {
                _state.value = _state.value.copy(
                    wordsVerseKey = verseKey,
                    words = cached,
                    isWordsLoading = false
                )
            }
            return
        }

        val parts = verseKey.split(":")
        val surah = parts.getOrNull(0)?.toIntOrNull()?.takeIf { it in 1..MAX_SURAH } ?: return
        val ayah = parts.getOrNull(1)?.toIntOrNull()?.takeIf { it >= 1 } ?: return

        if (_state.value.ayah.verseKey == verseKey) {
            _state.value = _state.value.copy(
                wordsVerseKey = verseKey,
                words = emptyList(),
                isWordsLoading = true
            )
        }

        val fetchedWords = withContext(Dispatchers.IO) {
            fetchAndCacheSurahWords(appContext, surah)
            wordsCache[verseKey] ?: run {
                val json = getJson("https://ummahapi.com/api/quran/words/$surah/$ayah")
                    ?: return@run emptyList()
                val arr = json.optJSONObject("data")?.optJSONArray("words")
                    ?: return@run emptyList()
                parseWordsArray(arr).also { parsed ->
                    if (parsed.isNotEmpty()) wordsCache[verseKey] = parsed
                }
            }
        }

        if (_state.value.ayah.verseKey == verseKey) {
            _state.value = _state.value.copy(
                wordsVerseKey = verseKey,
                words = fetchedWords,
                isWordsLoading = false
            )
        }
    }

    fun prefetchSurahStudyData(surahNumber: Int, appContext: Context) {
        if (surahNumber !in 1..MAX_SURAH) return
        val tafsirFile = File(appContext.filesDir, "quran_tafsir/$surahNumber.json")
        if (!tafsirFile.exists() || tafsirFile.length() == 0L) {
            fetchAndCacheSurahTafsir(appContext, surahNumber)
        }
        val wordsFile = File(appContext.filesDir, "quran_words/$surahNumber.json")
        if (!wordsFile.exists() || wordsFile.length() == 0L) {
            fetchAndCacheSurahWords(appContext, surahNumber)
        }
    }

    private const val FOCUS_OWNER_ID = "quran_daily_ayah"

    fun toggleAudio(context: Context, language: AppLanguage) {
        val appContext = context.applicationContext
        if (_state.value.isPlayingAudio) {
            stopAudio()
            return
        }
        FavoritesPlayer.stop()
        val ayah = _state.value.ayah
        val primaryUrl = buildSaadAlGhamdiAyahUrl(ayah.verseKey)
        val localAyahMp3 = localAyahAudioFile(appContext, ayah.verseKey)

        if (primaryUrl == null && (localAyahMp3 == null || !localAyahMp3.exists())) {
            DuaRepository.toggleSpeak(
                context = appContext,
                dua = DuaItem(
                    id = "quran_${ayah.verseKey}",
                    titleTh = ayah.surahNameEn,
                    titleEn = ayah.surahNameEn,
                    arabicText = ayah.arabicUthmani,
                    transliteration = "",
                    translationTh = ayah.translationTh,
                    translationEn = ayah.translationEn
                ),
                language = language
            )
            return
        }

        stopAudio()
        QuranSurahRepository.stopPlayback()
        DuaRepository.stopSpeaking()
        val token = ++playbackToken
        _state.value = _state.value.copy(isPlayingAudio = true)

        val focusTitle = "${ayah.surahNameEn} ${ayah.verseKey}"
        CarAudioFocusManager.acquireFocus(
            context = appContext,
            ownerId = FOCUS_OWNER_ID,
            transient = true,
            title = focusTitle,
            subtitle = "Muslim Auto Qur'an",
            callbacks = CarAudioFocusManager.FocusCallbacks(
                onStopRequested = { stopAudio() },
                onDuckChanged = { ducked ->
                    val vol = if (ducked) 0.25f else 1.0f
                    runCatching { mediaPlayer?.setVolume(vol, vol) }
                }
            )
        )

        if (localAyahMp3 != null && localAyahMp3.exists() && localAyahMp3.length() > 0L) {
            playSource(
                appContext = appContext,
                localFile = localAyahMp3,
                remoteUrl = null,
                token = token,
                startMs = 0,
                endMs = -1,
                onErrorFallback = {
                    runCatching { localAyahMp3.delete() }
                    if (primaryUrl != null) {
                        playRemoteAyahWithFallback(appContext, ayah, primaryUrl, token, language)
                    } else {
                        stopAudio()
                    }
                }
            )
            return
        }

        // Pre-cache single Ayah MP3 in background for future offline playback.
        if (primaryUrl != null && localAyahMp3 != null) {
            ioScope.launch {
                cacheSingleFile(primaryUrl, localAyahMp3)
            }
        }

        val urlToPlay = primaryUrl ?: return
        playRemoteAyahWithFallback(appContext, ayah, urlToPlay, token, language)
    }

    private fun playRemoteAyahWithFallback(
        appContext: Context,
        ayah: DailyQuranAyah,
        urlToPlay: String,
        token: Long,
        language: AppLanguage
    ) {
        playSource(
            appContext = appContext,
            localFile = null,
            remoteUrl = urlToPlay,
            token = token,
            startMs = 0,
            endMs = -1,
            onErrorFallback = {
                audioScope.launch {
                    val segment = withContext(Dispatchers.IO) {
                        fetchQdcSaadAlGhamdiSegment(ayah.verseKey)
                    }
                    if (token != playbackToken || !_state.value.isPlayingAudio) return@launch
                    if (segment != null) {
                        playSource(
                            appContext = appContext,
                            localFile = null,
                            remoteUrl = segment.surahMp3Url,
                            token = token,
                            startMs = segment.startMs,
                            endMs = segment.endMs,
                            onErrorFallback = {
                                stopAudio()
                                DuaRepository.toggleSpeak(
                                    context = appContext,
                                    dua = DuaItem(
                                        id = "quran_${ayah.verseKey}",
                                        titleTh = ayah.surahNameEn,
                                        titleEn = ayah.surahNameEn,
                                        arabicText = ayah.arabicUthmani,
                                        transliteration = "",
                                        translationTh = ayah.translationTh,
                                        translationEn = ayah.translationEn
                                    ),
                                    language = language
                                )
                            }
                        )
                    } else {
                        stopAudio()
                        DuaRepository.toggleSpeak(
                            context = appContext,
                            dua = DuaItem(
                                id = "quran_${ayah.verseKey}",
                                titleTh = ayah.surahNameEn,
                                titleEn = ayah.surahNameEn,
                                arabicText = ayah.arabicUthmani,
                                transliteration = "",
                                translationTh = ayah.translationTh,
                                translationEn = ayah.translationEn
                            ),
                            language = language
                        )
                    }
                }
            }
        )
    }

    private fun playSource(
        appContext: Context,
        localFile: File?,
        remoteUrl: String?,
        token: Long,
        startMs: Int,
        endMs: Int,
        onErrorFallback: () -> Unit
    ) {
        releasePlayerOnly()
        runCatching {
            val mp = MediaPlayer().apply {
                setAudioAttributes(CarAudioFocusManager.mediaAudioAttributes)
                setVolume(1.0f, 1.0f)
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
                    if (token != playbackToken) {
                        runCatching { player.release() }
                        return@setOnPreparedListener
                    }
                    if (startMs > 0) {
                        player.seekTo(startMs)
                    }
                    player.start()
                    if (endMs > startMs) {
                        startSegmentEndMonitor(token, endMs)
                    }
                }
                setOnCompletionListener {
                    if (token == playbackToken) {
                        stopAudio()
                    }
                }
                setOnErrorListener { _, _, _ ->
                    if (token == playbackToken) {
                        onErrorFallback()
                    }
                    true
                }
                prepareAsync()
            }
            mediaPlayer = mp
        }.onFailure {
            if (token == playbackToken) {
                onErrorFallback()
            }
        }
    }

    private fun startSegmentEndMonitor(token: Long, endMs: Int) {
        segmentMonitorRunnable?.let { mainHandler.removeCallbacks(it) }
        val checkRunnable = object : Runnable {
            override fun run() {
                if (token != playbackToken || !_state.value.isPlayingAudio) return
                val pos = runCatching { mediaPlayer?.currentPosition ?: 0 }.getOrDefault(0)
                if (pos >= endMs) {
                    stopAudio()
                } else {
                    mainHandler.postDelayed(this, 80L)
                }
            }
        }
        segmentMonitorRunnable = checkRunnable
        mainHandler.postDelayed(checkRunnable, 120L)
    }

    private fun releasePlayerOnly() {
        segmentMonitorRunnable?.let { mainHandler.removeCallbacks(it) }
        segmentMonitorRunnable = null
        mediaPlayer?.let { mp ->
        }
        runCatching { mediaPlayer?.stop() }
        runCatching { mediaPlayer?.release() }
        mediaPlayer = null
    }

    fun stopAudio() {
        playbackToken++
        releasePlayerOnly()
        CarAudioFocusManager.releaseFocus(FOCUS_OWNER_ID)
        if (_state.value.isPlayingAudio) {
            _state.value = _state.value.copy(isPlayingAudio = false)
        }
    }

    private fun applyFetchedAyah(
        appContext: Context,
        fetched: DailyQuranAyah?,
        savedBookmarks: List<DailyQuranAyah>
    ) {
        if (fetched != null) {
            saveToPrefs(appContext, fetched)
            stopAudio()
            val cachedTafsir = lookupTafsirOfflineOnly(appContext, fetched.verseKey)
            val cachedWords = lookupWordsOfflineOnly(appContext, fetched.verseKey)
            _state.value = _state.value.copy(
                isLoading = false,
                ayah = fetched,
                bookmarks = savedBookmarks,
                wordsVerseKey = if (cachedWords != null) fetched.verseKey else null,
                words = cachedWords ?: emptyList(),
                isWordsLoading = false,
                tafsirVerseKey = if (cachedTafsir != null) fetched.verseKey else null,
                tafsirText = cachedTafsir,
                isTafsirLoading = false,
                isOfflinePackReady = !bundledVersesList.isNullOrEmpty(),
                errorMessage = null
            )
        } else {
            val cached = loadFromPrefs(appContext) ?: _state.value.ayah
            _state.value = _state.value.copy(
                isLoading = false,
                ayah = cached,
                bookmarks = savedBookmarks,
                isOfflinePackReady = !bundledVersesList.isNullOrEmpty(),
                errorMessage = "Offline"
            )
        }
    }

    fun prewarmOfflinePackAsync(context: Context) {
        val appContext = context.applicationContext
        ioScope.launch {
            ensureBundledOfflinePack(appContext)
        }
    }

    private fun openOfflinePackInputStream(appContext: Context): java.io.InputStream? {
        val candidates = listOf(OFFLINE_ASSET_UNCOMPRESSED, OFFLINE_ASSET_FILE)
        for (assetName in candidates) {
            val raw = runCatching { appContext.assets.open(assetName) }.getOrNull() ?: continue
            val buffered = java.io.BufferedInputStream(raw, 16 * 1024)
            buffered.mark(2)
            val b0 = buffered.read()
            val b1 = buffered.read()
            buffered.reset()
            return if (b0 == 0x1f && b1 == 0x8b) {
                GZIPInputStream(buffered, 16 * 1024)
            } else {
                buffered
            }
        }
        return null
    }

    private fun ensureBundledOfflinePack(appContext: Context) {
        if (bundledVersesMap != null) return
        synchronized(bundleLock) {
            if (bundledVersesMap != null) return
            val map = LinkedHashMap<String, OfflineVerseRecord>(6300)
            val list = ArrayList<OfflineVerseRecord>(6300)
            val bySurah = HashMap<Int, ArrayList<OfflineVerseRecord>>(128)
            runCatching {
                openOfflinePackInputStream(appContext)?.use { stream ->
                    BufferedReader(InputStreamReader(stream, Charsets.UTF_8), 32 * 1024).useLines { lines ->
                        lines.forEach { rawLine ->
                            val line = rawLine.trimEnd('\r')
                            val parts = line.split('\t')
                            if (parts.size >= 4) {
                                val rec = OfflineVerseRecord(
                                    verseKey = parts[0].trim(),
                                    arabic = parts[1].trim(),
                                    translationTh = parts[2].trim(),
                                    translationEn = parts[3].trim()
                                )
                                map[rec.verseKey] = rec
                                list.add(rec)
                                val surahNum = rec.verseKey.substringBefore(":").toIntOrNull()
                                if (surahNum != null) {
                                    bySurah.getOrPut(surahNum) { ArrayList() }.add(rec)
                                }
                            }
                        }
                    }
                }
            }
            if (map.isNotEmpty()) {
                bundledVersesMap = map
                bundledVersesList = list
                bundledRecordsBySurah = bySurah
            }
        }
    }

    @Volatile
    private var bundledRecordsBySurah: Map<Int, List<OfflineVerseRecord>>? = null
    private val surahVersesCache = mutableMapOf<Int, List<SurahVerseItem>>()

    fun getSurahVersesOffline(context: Context, surahNumber: Int): List<SurahVerseItem> {
        val clamped = surahNumber.coerceIn(1, MAX_SURAH)
        synchronized(surahVersesCache) {
            surahVersesCache[clamped]?.let { return it }
        }
        ensureBundledOfflinePack(context.applicationContext)
        val records = bundledRecordsBySurah?.get(clamped).orEmpty()
        val parsed = records.asSequence()
            .mapNotNull { rec ->
                val verseNum = rec.verseKey.substringAfter(":").toIntOrNull() ?: return@mapNotNull null
                val words = splitQuranWords(rec.arabic)
                SurahVerseItem(
                    verseNumber = verseNum,
                    verseKey = rec.verseKey,
                    arabic = rec.arabic,
                    words = words,
                    translationTh = rec.translationTh,
                    translationEn = rec.translationEn
                )
            }
            .sortedBy { it.verseNumber }
            .toList()
        if (parsed.isNotEmpty()) {
            synchronized(surahVersesCache) {
                surahVersesCache[clamped] = parsed
            }
        }
        return parsed
    }

    private fun pickRandomOfflineAyah(today: String): DailyQuranAyah? {
        val list = bundledVersesList?.takeIf { it.isNotEmpty() } ?: return null
        val rec = list[Random.nextInt(list.size)]
        return recordToAyah(rec, today)
    }

    private fun lookupOfflineAyah(verseKey: String, today: String): DailyQuranAyah? {
        val rec = bundledVersesMap?.get(verseKey) ?: return null
        return recordToAyah(rec, today)
    }

    private fun recordToAyah(rec: OfflineVerseRecord, today: String): DailyQuranAyah {
        val surahNum = rec.verseKey.substringBefore(":").toIntOrNull()?.coerceIn(1, MAX_SURAH) ?: 1
        val surahInfo = QuranSurahUiState.BUILTIN_SURAHS.getOrNull(surahNum - 1)
        return DailyQuranAyah(
            verseKey = rec.verseKey,
            surahNumber = surahNum,
            surahNameEn = surahInfo?.nameSimple ?: "Surah $surahNum",
            surahNameAr = surahInfo?.nameArabic.orEmpty(),
            arabicUthmani = rec.arabic,
            translationTh = rec.translationTh.ifBlank { rec.translationEn },
            translationEn = rec.translationEn.ifBlank { rec.translationTh },
            audioUrl = buildSaadAlGhamdiAyahUrl(rec.verseKey),
            fetchedDate = today
        )
    }

    private fun resolveAdjacentVerseKey(currentKey: String, step: Int): String? {
        val parts = currentKey.split(":")
        val surah = parts.getOrNull(0)?.toIntOrNull()?.coerceIn(1, MAX_SURAH) ?: 1
        val ayah = parts.getOrNull(1)?.toIntOrNull()?.coerceAtLeast(1) ?: 1
        val versesCount = QuranSurahUiState.BUILTIN_SURAHS.getOrNull(surah - 1)?.versesCount
            ?: fetchChapterMeta(surah)?.versesCount
            ?: return null

        return if (step >= 0) {
            if (ayah + 1 <= versesCount) {
                "$surah:${ayah + 1}"
            } else {
                val nextSurah = if (surah >= MAX_SURAH) 1 else surah + 1
                "$nextSurah:1"
            }
        } else {
            if (ayah > 1) {
                "$surah:${ayah - 1}"
            } else {
                val prevSurah = if (surah <= 1) MAX_SURAH else surah - 1
                val prevCount = QuranSurahUiState.BUILTIN_SURAHS.getOrNull(prevSurah - 1)?.versesCount
                    ?: fetchChapterMeta(prevSurah)?.versesCount
                    ?: 1
                "$prevSurah:$prevCount"
            }
        }
    }

    private fun lookupTafsirOfflineOnly(appContext: Context?, verseKey: String): String? {
        tafsirCache[verseKey]?.let { return it }
        if (appContext == null) return null
        val surah = verseKey.substringBefore(":").toIntOrNull()?.takeIf { it in 1..MAX_SURAH } ?: return null
        val file = File(appContext.filesDir, "quran_tafsir/$surah.json")
        if (!file.exists() || file.length() == 0L) return null
        runCatching {
            val mapJson = JSONObject(file.readText())
            mapJson.keys().forEach { k ->
                val v = formatTafsirParagraphs(mapJson.optString(k))
                if (v.isNotBlank()) tafsirCache[k] = v
            }
        }
        return tafsirCache[verseKey]
    }

    private fun fetchAndCacheSurahTafsir(appContext: Context?, surah: Int) {
        val json = getJson("https://ummahapi.com/api/tafsir/ibn_kathir/surah/$surah") ?: return
        val verses = json.optJSONObject("data")?.optJSONArray("verses") ?: return
        val toStore = JSONObject()
        for (i in 0 until verses.length()) {
            val obj = verses.optJSONObject(i) ?: continue
            val vk = obj.optString("verse_key").ifBlank { continue }
            val txt = formatTafsirParagraphs(obj.optString("text")).takeIf { it.isNotBlank() } ?: continue
            tafsirCache[vk] = txt
            toStore.put(vk, txt)
        }
        if (appContext != null && toStore.length() > 0) {
            runCatching {
                val dir = File(appContext.filesDir, "quran_tafsir").apply { mkdirs() }
                File(dir, "$surah.json").writeText(toStore.toString())
            }
        }
    }

    private fun lookupWordsOfflineOnly(appContext: Context?, verseKey: String): List<QuranWordItem>? {
        wordsCache[verseKey]?.let { return it }
        if (appContext == null) return null
        val surah = verseKey.substringBefore(":").toIntOrNull()?.takeIf { it in 1..MAX_SURAH } ?: return null
        val file = File(appContext.filesDir, "quran_words/$surah.json")
        if (!file.exists() || file.length() == 0L) return null
        runCatching {
            val mapJson = JSONObject(file.readText())
            mapJson.keys().forEach { k ->
                val arr = mapJson.optJSONArray(k) ?: return@forEach
                val parsed = parseWordsArray(arr)
                if (parsed.isNotEmpty()) wordsCache[k] = parsed
            }
        }
        return wordsCache[verseKey]
    }

    private fun fetchAndCacheSurahWords(appContext: Context?, surah: Int) {
        val json = getJson("https://ummahapi.com/api/quran/words/$surah") ?: return
        val verses = json.optJSONObject("data")?.optJSONArray("verses") ?: return
        val toStore = JSONObject()
        for (i in 0 until verses.length()) {
            val vObj = verses.optJSONObject(i) ?: continue
            val vk = vObj.optString("verse_key").ifBlank { continue }
            val arr = vObj.optJSONArray("words") ?: continue
            val parsed = parseWordsArray(arr)
            if (parsed.isNotEmpty()) {
                wordsCache[vk] = parsed
                toStore.put(vk, arr)
            }
        }
        if (appContext != null && toStore.length() > 0) {
            runCatching {
                val dir = File(appContext.filesDir, "quran_words").apply { mkdirs() }
                File(dir, "$surah.json").writeText(toStore.toString())
            }
        }
    }

    private fun parseWordsArray(arr: JSONArray): List<QuranWordItem> {
        return buildList {
            for (i in 0 until arr.length()) {
                val w = arr.optJSONObject(i) ?: continue
                val type = w.optString("type", "word")
                if (type != "word" && w.optString("translation").isBlank()) continue
                val arabic = w.optString("arabic").ifBlank { continue }
                val translit = w.optJSONObject("transliteration")?.optString("text").orEmpty()
                val trans = w.optString("translation").orEmpty()
                add(
                    QuranWordItem(
                        position = w.optInt("position", i + 1),
                        arabic = arabic,
                        transliteration = translit,
                        translation = trans
                    )
                )
            }
        }
    }

    private fun localAyahAudioFile(appContext: Context, verseKey: String): File? {
        val parts = verseKey.split(":")
        val surah = parts.getOrNull(0)?.toIntOrNull()?.takeIf { it in 1..MAX_SURAH } ?: return null
        val ayah = parts.getOrNull(1)?.toIntOrNull()?.takeIf { it >= 1 } ?: return null
        val fileName = String.format(Locale.US, "%03d%03d.mp3", surah, ayah)
        return File(appContext.filesDir, "quran_ayah_audio/saad_al_ghamdi/$fileName")
    }

    /** Word timings of the same reciter, for following the recitation on screen. Blocks. */
    internal fun recitationWordTimings(context: Context, surahNumber: Int): Map<Int, KaraokeVerseTiming> =
        QuranKaraokeSyncRepository.verseTimings(context, QDC_RECITER_SAAD_AL_GHAMDI, surahNumber)

    /** The recitation of one Ayah as a file, downloaded once. Null when it cannot be had. Blocks. */
    internal fun ayahRecitation(context: Context, verseKey: String): File? {
        val file = localAyahAudioFile(context, verseKey) ?: return null
        if (!file.exists() || file.length() == 0L) {
            buildSaadAlGhamdiAyahUrl(verseKey)?.let { cacheSingleFile(it, file) }
        }
        return file.takeIf { it.exists() && it.length() > 0L }
    }

    private fun cacheSingleFile(urlString: String, outFile: File) {
        if (outFile.exists() && outFile.length() > 0L) return
        outFile.parentFile?.mkdirs()
        val partFile = File(outFile.parentFile, "${outFile.name}.part")
        runCatching {
            val conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                requestMethod = "GET"
                setRequestProperty("User-Agent", "Muslim Auto/1.0")
            }
            try {
                if (conn.responseCode !in 200..299) return@runCatching
                conn.inputStream.use { input ->
                    FileOutputStream(partFile).use { output ->
                        input.copyTo(output)
                    }
                }
                if (partFile.exists() && partFile.length() > 0L) {
                    if (outFile.exists()) outFile.delete()
                    partFile.renameTo(outFile)
                } else {
                    partFile.delete()
                }
            } finally {
                conn.disconnect()
            }
        }.onFailure {
            runCatching { partFile.delete() }
        }
    }

    private fun fetchRandomVerse(today: String): DailyQuranAyah? {
        val json = getJson(
            "https://api.quran.com/api/v4/verses/random?fields=text_uthmani&translations=51,20"
        ) ?: return null
        return parseVerseResponse(json, today)
    }

    private fun fetchVerseByKey(verseKey: String, today: String): DailyQuranAyah? {
        val json = getJson(
            "https://api.quran.com/api/v4/verses/by_key/$verseKey?fields=text_uthmani&translations=51,20"
        ) ?: return null
        return parseVerseResponse(json, today)
    }

    private fun buildSaadAlGhamdiAyahUrl(verseKey: String): String? {
        val parts = verseKey.split(":")
        val surah = parts.getOrNull(0)?.toIntOrNull()?.takeIf { it in 1..MAX_SURAH } ?: return null
        val ayah = parts.getOrNull(1)?.toIntOrNull()?.takeIf { it >= 1 } ?: return null
        return String.format(
            Locale.US,
            "https://everyayah.com/data/Ghamadi_40kbps/%03d%03d.mp3",
            surah,
            ayah
        )
    }

    private fun fetchQdcSaadAlGhamdiSegment(verseKey: String): ReciterSegmentAudio? {
        val surah = verseKey.substringBefore(":").toIntOrNull()?.takeIf { it in 1..MAX_SURAH } ?: return null
        val json = getJson(
            "https://api.qurancdn.com/api/qdc/audio/reciters/$QDC_RECITER_SAAD_AL_GHAMDI/audio_files?chapter=$surah&segments=true"
        ) ?: return null
        val fileObj = json.optJSONArray("audio_files")?.optJSONObject(0) ?: return null
        val surahMp3Url = fileObj.optString("audio_url").takeIf { it.isNotBlank() } ?: return null
        val timings = fileObj.optJSONArray("verse_timings") ?: return null
        for (i in 0 until timings.length()) {
            val item = timings.optJSONObject(i) ?: continue
            if (item.optString("verse_key") == verseKey) {
                val startMs = item.optInt("timestamp_from", 0).coerceAtLeast(0)
                val endMs = item.optInt("timestamp_to", -1)
                return ReciterSegmentAudio(
                    surahMp3Url = surahMp3Url,
                    startMs = startMs,
                    endMs = endMs
                )
            }
        }
        return null
    }

    private fun parseVerseResponse(root: JSONObject, today: String): DailyQuranAyah? {
        val verse = root.optJSONObject("verse") ?: return null
        val verseKey = verse.optString("verse_key").ifBlank { return null }
        val arabic = verse.optString("text_uthmani").ifBlank { return null }
        val surahNum = verseKey.substringBefore(":").toIntOrNull() ?: 1

        var transTh = ""
        var transEn = ""
        val translations = verse.optJSONArray("translations")
        if (translations != null) {
            for (i in 0 until translations.length()) {
                val item = translations.optJSONObject(i) ?: continue
                val resId = item.optInt("resource_id")
                val cleaned = cleanHtml(item.optString("text"))
                when (resId) {
                    51 -> transTh = cleaned
                    20 -> transEn = cleaned
                }
            }
        }

        val fullAudio = buildSaadAlGhamdiAyahUrl(verseKey)

        val surahInfo = QuranSurahUiState.BUILTIN_SURAHS.getOrNull(surahNum - 1)
        val chapterMeta = if (surahInfo == null) fetchChapterMeta(surahNum) else null
        val surahEn = surahInfo?.nameSimple ?: chapterMeta?.nameSimple ?: "Surah $surahNum"
        val surahAr = surahInfo?.nameArabic ?: chapterMeta?.nameArabic.orEmpty()

        return DailyQuranAyah(
            verseKey = verseKey,
            surahNumber = surahNum,
            surahNameEn = surahEn,
            surahNameAr = surahAr,
            arabicUthmani = arabic,
            translationTh = transTh.ifBlank { transEn },
            translationEn = transEn.ifBlank { transTh },
            audioUrl = fullAudio,
            fetchedDate = today
        )
    }

    private fun fetchChapterMeta(surahNum: Int): ChapterMeta? {
        chapterMetaCache[surahNum]?.let { return it }
        val chapterJson = getJson("https://api.quran.com/api/v4/chapters/$surahNum")
            ?.optJSONObject("chapter") ?: return null
        val meta = ChapterMeta(
            nameSimple = chapterJson.optString("name_simple").ifBlank { "Surah $surahNum" },
            nameArabic = chapterJson.optString("name_arabic"),
            versesCount = chapterJson.optInt("verses_count", 1).coerceAtLeast(1)
        )
        chapterMetaCache[surahNum] = meta
        return meta
    }

    private val GLUED_HEADING_REGEX = Regex("([a-z]{3,})([A-Z][a-z]{2,})")
    private val ARABIC_PHRASE_REGEX = Regex("([\\u0600-\\u06FF][\\u0600-\\u06FF\\s\\u064B-\\u065F\\u0670\\u06D6-\\u06ED\\-•«»ۖۗۘۙۚۛۜ]{8,}[\\u0600-\\u06FF\\u064B-\\u065F\\u0670\\u06D6-\\u06ED»])")
    private val HORIZ_SPACES_REGEX = Regex("[ \\t]{2,}")
    private val EXCESS_BLANKS_REGEX = Regex("\\n{3,}")

    private fun formatTafsirParagraphs(raw: String): String {
        val cleaned = raw
            .replace(Regex("(?i)</?(p|div|h[1-6]|li|blockquote)[^>]*>"), "\n\n")
            .replace(Regex("(?i)<br\\s*/?>"), "\n")
            .let { cleanHtml(it) }
        if (cleaned.isBlank()) return ""

        // 1. Restore missing line breaks where HTML headings/blocks were concatenated (e.g. "DestinyAllah")
        var formatted = GLUED_HEADING_REGEX.replace(cleaned, "$1\n\n$2")
            .replace("ﷺ", " ﷺ ")
            .replace(HORIZ_SPACES_REGEX, " ")

        // 2. Isolate Arabic Quranic/Hadith quotations cleanly onto their own readable lines
        formatted = ARABIC_PHRASE_REGEX.replace(formatted) { match ->
            "\n\n${match.value.trim()}\n"
        }

        // 3. Add a clean break after verse translation + "(Surah:Ayah)" before continuing commentary
        formatted = formatted.replace(Regex("(\\([A-Z][^()]{6,}\\)(?:\\s*\\(\\d+:\\d+(?:-\\d+)?\\))?)\\s+([A-Z\"])")) { m ->
            "${m.groupValues[1]}\n\n${m.groupValues[2]}"
        }

        // 4. Break very long pure prose blocks into 2-sentence paragraphs for easier reading
        val finalParagraphs = buildList {
            formatted.split("\n").map { it.trim() }.filter { it.isNotEmpty() }.forEach { block ->
                val isArabic = block.any { it in '\u0600'..'\u06FF' }
                if (isArabic || block.length < 240) {
                    add(block)
                } else {
                    addAll(splitLongProseBlock(block))
                }
            }
        }
        return finalParagraphs.joinToString("\n\n").replace(EXCESS_BLANKS_REGEX, "\n\n").trim()
    }

    private fun splitLongProseBlock(block: String): List<String> {
        val sentences = mutableListOf<String>()
        val sb = StringBuilder()
        var i = 0
        while (i < block.length) {
            val ch = block[i]
            sb.append(ch)
            val isSentenceEnd = (ch == '.' || ch == '?' || ch == '!') &&
                i + 2 < block.length &&
                block[i + 1] == ' ' &&
                block[i + 2].isUpperCase() &&
                !sb.endsWith("i.e.") &&
                !sb.endsWith("e.g.") &&
                !sb.endsWith("vs.") &&
                !sb.endsWith("No.")
            if (isSentenceEnd && sb.length >= 160) {
                sentences.add(sb.toString().trim())
                sb.setLength(0)
                i += 2
                continue
            }
            i++
        }
        val tail = sb.toString().trim()
        if (tail.isNotEmpty()) sentences.add(tail)
        return sentences
    }

    private fun cleanHtml(raw: String): String {
        return raw
            .replace(SUP_REGEX, "")
            .replace(HTML_TAG_REGEX, "")
            .replace("&quot;", "\"")
            .replace("&amp;", "&")
            .replace("&#39;", "'")
            .replace("&rsquo;", "'")
            .replace("&ldquo;", "\"")
            .replace("&rdquo;", "\"")
            .replace("&nbsp;", " ")
            .trim()
    }

    private fun getJson(urlString: String): JSONObject? {
        return runCatching {
            val conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                requestMethod = "GET"
                setRequestProperty("User-Agent", "Muslim Auto/1.0")
            }
            try {
                if (conn.responseCode !in 200..299) return@runCatching null
                val body = conn.inputStream.bufferedReader().use { it.readText() }
                JSONObject(body)
            } finally {
                conn.disconnect()
            }
        }.getOrNull()
    }

    private fun ayahToJson(ayah: DailyQuranAyah): JSONObject {
        return JSONObject().apply {
            put("verse_key", ayah.verseKey)
            put("surah_num", ayah.surahNumber)
            put("surah_en", ayah.surahNameEn)
            put("surah_ar", ayah.surahNameAr)
            put("arabic", ayah.arabicUthmani)
            put("trans_th", ayah.translationTh)
            put("trans_en", ayah.translationEn)
            put("audio_url", ayah.audioUrl ?: "")
            put("date", ayah.fetchedDate)
        }
    }

    private fun jsonToAyah(obj: JSONObject): DailyQuranAyah? {
        val verseKey = obj.optString("verse_key").ifBlank { return null }
        val arabic = obj.optString("arabic").ifBlank { return null }
        return DailyQuranAyah(
            verseKey = verseKey,
            surahNumber = obj.optInt("surah_num", 1),
            surahNameEn = obj.optString("surah_en"),
            surahNameAr = obj.optString("surah_ar"),
            arabicUthmani = arabic,
            translationTh = obj.optString("trans_th"),
            translationEn = obj.optString("trans_en"),
            audioUrl = obj.optString("audio_url").takeIf { it.isNotBlank() },
            fetchedDate = obj.optString("date")
        )
    }

    private fun saveBookmarksToPrefs(context: Context, list: List<DailyQuranAyah>) {
        val arr = JSONArray()
        list.forEach { arr.put(ayahToJson(it)) }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putString(KEY_BOOKMARKS, arr.toString())
            .apply()
    }

    private fun loadBookmarksFromPrefs(context: Context): List<DailyQuranAyah> {
        val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_BOOKMARKS, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    jsonToAyah(obj)?.let { add(it) }
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun saveToPrefs(context: Context, ayah: DailyQuranAyah) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putString(KEY_DATE, ayah.fetchedDate)
            .putString(KEY_VERSE_KEY, ayah.verseKey)
            .putInt(KEY_SURAH_NUM, ayah.surahNumber)
            .putString(KEY_SURAH_EN, ayah.surahNameEn)
            .putString(KEY_SURAH_AR, ayah.surahNameAr)
            .putString(KEY_ARABIC, ayah.arabicUthmani)
            .putString(KEY_TRANS_TH, ayah.translationTh)
            .putString(KEY_TRANS_EN, ayah.translationEn)
            .putString(KEY_AUDIO_URL, ayah.audioUrl)
            .apply()
    }

    private fun loadFromPrefs(context: Context): DailyQuranAyah? {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val arabic = prefs.getString(KEY_ARABIC, null) ?: return null
        val verseKey = prefs.getString(KEY_VERSE_KEY, null) ?: return null
        return DailyQuranAyah(
            verseKey = verseKey,
            surahNumber = prefs.getInt(KEY_SURAH_NUM, 1),
            surahNameEn = prefs.getString(KEY_SURAH_EN, "") ?: "",
            surahNameAr = prefs.getString(KEY_SURAH_AR, "") ?: "",
            arabicUthmani = arabic,
            translationTh = prefs.getString(KEY_TRANS_TH, "") ?: "",
            translationEn = prefs.getString(KEY_TRANS_EN, "") ?: "",
            audioUrl = prefs.getString(KEY_AUDIO_URL, null),
            fetchedDate = prefs.getString(KEY_DATE, "") ?: ""
        )
    }
}
