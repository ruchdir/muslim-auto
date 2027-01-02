package com.ruchdir.muslimauto.home

import java.time.LocalTime
import android.net.NetworkCapabilities
import android.net.ConnectivityManager
import android.content.Context
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.PlaybackParams
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import com.ruchdir.muslimauto.state.AppLanguage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.io.FileInputStream
import java.util.Locale

data class DuaItem(
    val id: String,
    val titleTh: String,
    val titleEn: String,
    val arabicText: String,
    val transliteration: String,
    val translationTh: String,
    val translationEn: String,
    val hasBundledStudioAudio: Boolean = false,
    /** The group it is searched under: an id of [DuaLibraryRepository]'s categories. */
    val categoryId: String? = null,
    /** The hadith or Ayah it comes from, how many times it is said, and any doubt about it. */
    val reference: String = "",
    val repeat: Int = 1,
    val noteTh: String = "",
    val noteEn: String = ""
)

enum class DuaVoiceGender(val id: String) {
    MALE("male"),
    FEMALE("female");

    companion object {
        fun fromId(raw: String?): DuaVoiceGender =
            entries.firstOrNull { it.id == raw } ?: MALE
    }
}

enum class DuaVoiceEngine(val id: String) {
    STUDIO_NATURAL("studio"),
    SYSTEM_TTS("tts");

    companion object {
        fun fromId(raw: String?): DuaVoiceEngine =
            entries.firstOrNull { it.id == raw } ?: STUDIO_NATURAL
    }
}

data class DuaVoiceConfig(
    val gender: DuaVoiceGender = DuaVoiceGender.MALE,
    val engine: DuaVoiceEngine = DuaVoiceEngine.STUDIO_NATURAL
)

object DuaRepository {

    private const val FOCUS_OWNER_ID = "dua_tts"
    private const val GOOGLE_TTS_PACKAGE = "com.google.android.tts"
    private const val PREFS_NAME = "muslimauto_dua_prefs"
    private const val KEY_VOICE_GENDER = "voice_gender"
    private const val KEY_VOICE_ENGINE = "voice_engine"
    private const val INTER_SEGMENT_PAUSE_MS = 450L

    // Driving Du'as & Morning/Evening Adhkar tailored for daily commutes.
    val items: List<DuaItem> = listOf(
        DuaItem(
            id = "leaving_home",
            categoryId = "home",
            titleTh = "ดุอาอ์ออกจากบ้าน",
            titleEn = "Leaving Home",
            arabicText = "بِسْمِ اللَّهِ تَوَكَّلْتُ عَلَى اللَّهِ، لَا حَوْلَ وَلَا قُوَّةَ إِلَّا بِاللَّهِ",
            transliteration = "Bismillāh, tawakkaltu ‘alallāh, lā ḥawla wa lā quwwata illā billāh",
            translationTh = "ด้วยพระนามของอัลลอฮ์ ข้าพเจ้ามอบหมายต่ออัลลอฮ์ ไม่มีพลังและอำนาจใด ๆ เว้นแต่ด้วยความช่วยเหลือของอัลลอฮ์",
            translationEn = "In the name of Allah, I place my trust in Allah; there is no might and no power except with Allah.",
            hasBundledStudioAudio = true
        ),
        DuaItem(
            id = "riding_vehicle",
            categoryId = "travel",
            titleTh = "ดุอาอ์ขับขี่ / ยานพาหนะ",
            titleEn = "Riding / Driving Vehicle",
            arabicText = "سُبْحَانَ الَّذِي سَخَّرَ لَنَا هَذَا وَمَا كُنَّا لَهُ مُقْرِنِينَ وَإِنَّا إِلَى رَبِّنَا لَمُنْقَلِبُونَ",
            transliteration = "Subḥānalladhī sakh-khara lanā hādhā wa mā kunnā lahū muqrinīn, wa innā ilā rabbinā lamunqalibūn",
            translationTh = "มหาบริสุทธิ์แด่พระองค์ผู้ทรงให้ยานพาหนะนี้ยอมจำนนแก่เรา ทั้งที่เราไม่อาจควบคุมมันได้ด้วยตนเอง และแท้จริงพวกเราจะกลับคืนสู่พระผู้อภิบาลของเราอย่างแน่นอน",
            translationEn = "Glory be to Him who has subjected this to us, for we could never have accomplished it by ourselves, and surely to our Lord we shall return.",
            hasBundledStudioAudio = true
        ),
        DuaItem(
            id = "morning_adhkar",
            categoryId = "morning",
            titleTh = "อัซการยามเช้า",
            titleEn = "Morning Adhkar",
            arabicText = "أَصْبَحْنَا وَأَصْبَحَ الْمُلْكُ لِلَّهِ، وَالْحَمْدُ لِلَّهِ، لَا إِلَٰهَ إِلَّا اللَّهُ وَحْدَهُ لَا شَرِيكَ لَهُ، لَهُ الْمُلْكُ وَلَهُ الْحَمْدُ وَهُوَ عَلَىٰ كُلِّ شَيْءٍ قَدِيرٌ",
            transliteration = "Aṣbaḥnā wa aṣbaḥal-mulku lillāh, wal-ḥamdu lillāh, lā ilāha illallāhu waḥdahū lā sharīka lah, lahul-mulku wa lahul-ḥamdu wa huwa ‘alā kulli shay’in qadīr",
            translationTh = "เราได้เข้าสู่ยามเช้า และอำนาจการปกครองทั้งมวลเป็นของอัลลอฮ์ มวลการสรรเสริญเป็นของอัลลอฮ์ ไม่มีพระเจ้าอื่นใดนอกจากอัลลอฮ์เพียงพระองค์เดียว และพระองค์ทรงมีอานุภาพเหนือทุกสิ่ง",
            translationEn = "We have reached the morning and all sovereignty belongs to Allah. Praise is to Allah; none has the right to be worshipped except Allah alone, and He has power over all things."
        ),
        DuaItem(
            id = "evening_adhkar",
            categoryId = "evening",
            titleTh = "อัซการยามเย็น",
            titleEn = "Evening Adhkar",
            arabicText = "أَمْسَيْنَا وَأَمْسَى الْمُلْكُ لِلَّهِ، وَالْحَمْدُ لِلَّهِ، لَا إِلَٰهَ إِلَّا اللَّهُ وَحْدَهُ لَا شَرِيكَ لَهُ، لَهُ الْمُلْكُ وَلَهُ الْحَمْدُ وَهُوَ عَلَىٰ كُلِّ شَيْءٍ قَدِيرٌ",
            transliteration = "Amsaynā wa amsal-mulku lillāh, wal-ḥamdu lillāh, lā ilāha illallāhu waḥdahū lā sharīka lah, lahul-mulku wa lahul-ḥamdu wa huwa ‘alā kulli shay’in qadīr",
            translationTh = "เราได้เข้าสู่ยามเย็น และอำนาจการปกครองทั้งมวลเป็นของอัลลอฮ์ มวลการสรรเสริญเป็นของอัลลอฮ์ ไม่มีพระเจ้าอื่นใดนอกจากอัลลอฮ์เพียงพระองค์เดียว และพระองค์ทรงมีอานุภาพเหนือทุกสิ่ง",
            translationEn = "We have reached the evening and all sovereignty belongs to Allah. Praise is to Allah; none has the right to be worshipped except Allah alone, and He has power over all things."
        ),
        DuaItem(
            id = "rain_dua",
            categoryId = "weather",
            titleTh = "ดุอาอ์เมื่อฝนตก",
            titleEn = "Rain While Driving",
            arabicText = "اللَّهُمَّ صَيِّبًا نَافِعًا",
            transliteration = "Allāhumma ṣayyiban nāfi‘ā",
            translationTh = "โอ้อัลลอฮ์ ขอทรงโปรดให้เป็นสายฝนที่ยังประโยชน์ด้วยเถิด",
            translationEn = "O Allah, make it a beneficial rain."
        ),
        DuaItem(
            id = "returning_home",
            categoryId = "home",
            titleTh = "ดุอาอ์กลับถึงบ้าน",
            titleEn = "Returning Home",
            arabicText = "آيِبُونَ تَائِبُونَ عَابِدُونَ لِرَبِّنَا حَامِدُونَ",
            transliteration = "Āyibūna tā’ibūna ‘ābidūna li-rabbinā ḥāmidūn",
            translationTh = "เราเป็นผู้เดินทางกลับมา เป็นผู้สำนึกผิด เป็นผู้เคารพภักดี และเป็นผู้สรรเสริญต่อพระผู้อภิบาลของเรา",
            translationEn = "We return, repenting, worshipping, and praising our Lord."
        )
    )

    /**
     * Recommends the most relevant Du'a / Adhkar tab index based on current time of day & weather:
     * - Rain weather codes (51..67, 80..82, 95..99) -> Rain Du'a
     * - Morning commute (05:00..10:59) -> Morning Adhkar
     * - Evening commute (15:30..20:59) -> Evening Adhkar
     * - Otherwise -> Riding / Driving Du'a
     */
    fun recommendedDuaId(hourOfDay: Int, minuteOfHour: Int = 0, weatherCode: Int = 0): String {
        val isRaining = weatherCode in 51..67 || weatherCode in 80..82 || weatherCode in 95..99
        if (isRaining) return "rain_dua"
        val totalMin = hourOfDay * 60 + minuteOfHour
        return when {
            totalMin in (5 * 60)..(10 * 60 + 59) -> "morning_adhkar"
            totalMin in (15 * 60 + 30)..(20 * 60 + 59) -> "evening_adhkar"
            else -> "riding_vehicle"
        }
    }

    private data class SpeechSegment(
        val key: String,
        val text: String,
        val locale: Locale,
        val speechRate: Float,
        val bundledAssetPath: String?
    )

    private val mainHandler = Handler(Looper.getMainLooper())
    private val _playingDuaId = MutableStateFlow<String?>(null)
    val playingDuaId: StateFlow<String?> = _playingDuaId.asStateFlow()

    private val _voiceConfig = MutableStateFlow(DuaVoiceConfig())
    val voiceConfig: StateFlow<DuaVoiceConfig> = _voiceConfig.asStateFlow()

    private var initialized = false
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var triedDefaultFallback = false
    private var pendingSpeak: Triple<Context, DuaItem, AppLanguage>? = null
    private var activeAppContext: Context? = null
    private var activeMediaPlayer: MediaPlayer? = null
    private var playbackToken: Long = 0L

    private var queuedSegments: List<SpeechSegment> = emptyList()
    private var currentSegmentIndex: Int = 0
    private var currentSynthFile: File? = null
    private var currentSynthToken: Long = 0L
    private var activeDirectSpeakUtteranceId: String? = null
    private var networkVoiceFailed = false
    private var usingNetworkVoice = false
    private var pendingAdvanceRunnable: Runnable? = null

    fun init(context: Context) {
        if (initialized) return
        initialized = true
        reloadFromPrefs(context)
    }

    fun reloadFromPrefs(context: Context) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val gender = DuaVoiceGender.fromId(prefs.getString(KEY_VOICE_GENDER, null))
        val engine = DuaVoiceEngine.fromId(prefs.getString(KEY_VOICE_ENGINE, null))
        _voiceConfig.value = DuaVoiceConfig(gender = gender, engine = engine)
    }

    fun setVoiceGender(context: Context, gender: DuaVoiceGender) {
        init(context)
        if (_voiceConfig.value.gender == gender) return
        _voiceConfig.value = _voiceConfig.value.copy(gender = gender)
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_VOICE_GENDER, gender.id)
            .apply()
        if (_playingDuaId.value != null) {
            stopSpeaking()
        }
    }

    fun setVoiceEngine(context: Context, engine: DuaVoiceEngine) {
        init(context)
        if (_voiceConfig.value.engine == engine) return
        _voiceConfig.value = _voiceConfig.value.copy(engine = engine)
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_VOICE_ENGINE, engine.id)
            .apply()
        if (_playingDuaId.value != null) {
            stopSpeaking()
        }
    }

    /** The Du'a the car would read right now, so a preview sounds exactly like the real thing. */
    fun previewSample(): DuaItem {
        val now = LocalTime.now()
        val id = recommendedDuaId(now.hour, now.minute, AmbientDashboardRepository.state.value.weatherCode)
        return items.firstOrNull { it.id == id } ?: items.first()
    }

    fun previewVoice(context: Context, language: AppLanguage) {
        // The button reads "Stop" whenever anything is playing, so it must stop, not switch Du'a.
        if (_playingDuaId.value != null) {
            stopSpeaking()
            return
        }
        toggleSpeak(context, previewSample(), language)
    }

    fun toggleSpeak(context: Context, dua: DuaItem, language: AppLanguage) {
        init(context)
        val appContext = context.applicationContext
        if (_playingDuaId.value == dua.id) {
            stopSpeaking()
            return
        }

        // Pause Qur'an audio so Du'a takes clean exclusive audio focus on Android Auto.
        TafsirRepository.stop()
        QuranRepository.stopAudio()
        QuranSurahRepository.stopPlayback()
        stopSpeakingInternal(releaseFocus = false)

        activeAppContext = appContext
        _playingDuaId.value = dua.id

        val config = _voiceConfig.value
        val studioSegments = if (config.engine == DuaVoiceEngine.STUDIO_NATURAL) {
            buildStudioSegmentsIfAvailable(appContext, dua, language, config.gender)
        } else {
            emptyList()
        }

        if (studioSegments.isNotEmpty()) {
            startPlaybackWithSegments(appContext, dua, language, studioSegments)
            return
        }

        if (tts == null) {
            pendingSpeak = Triple(appContext, dua, language)
            triedDefaultFallback = false
            // Prefer Google Speech Services first for higher-quality neural Thai/Arabic voices
            initTtsEngine(appContext, enginePackage = GOOGLE_TTS_PACKAGE)
        } else if (ttsReady) {
            startTtsSpeakPipeline(appContext, dua, language)
        } else {
            pendingSpeak = Triple(appContext, dua, language)
        }
    }

    fun stopSpeaking() {
        // Everything that takes over the speakers comes through here, the Tafsir reader included.
        TafsirRepository.stop()
        FavoritesPlayer.stop()
        stopSpeakingInternal(releaseFocus = true)
    }

    private fun stopSpeakingInternal(releaseFocus: Boolean) {
        playbackToken++
        pendingSpeak = null
        pendingAdvanceRunnable?.let { mainHandler.removeCallbacks(it) }
        pendingAdvanceRunnable = null
        queuedSegments = emptyList()
        currentSegmentIndex = 0
        currentSynthFile = null
        activeDirectSpeakUtteranceId = null
        networkVoiceFailed = false
        usingNetworkVoice = false
        runCatching { tts?.stop() }
        releaseMediaPlayer()
        _playingDuaId.value = null
        if (releaseFocus) {
            CarAudioFocusManager.releaseFocus(FOCUS_OWNER_ID)
        }
    }

    private fun buildStudioSegmentsIfAvailable(
        appContext: Context,
        dua: DuaItem,
        language: AppLanguage,
        gender: DuaVoiceGender
    ): List<SpeechSegment> {
        val result = mutableListOf<SpeechSegment>()
        val arPath = studioAssetPath(dua.id, "ar", gender)
        if (assetExists(appContext, arPath)) {
            result += SpeechSegment(
                key = "${dua.id}_ar_${gender.id}_studio",
                text = dua.arabicText,
                locale = Locale.forLanguageTag("ar-SA"),
                speechRate = 0.86f,
                bundledAssetPath = arPath
            )
        }
        val langCode = if (language == AppLanguage.TH) "th" else "en"
        val trPath = studioAssetPath(dua.id, langCode, gender)
        if (assetExists(appContext, trPath)) {
            result += SpeechSegment(
                key = "${dua.id}_${langCode}_${gender.id}_studio",
                text = if (language == AppLanguage.TH) dua.translationTh else dua.translationEn,
                locale = if (language == AppLanguage.TH) Locale.forLanguageTag("th-TH") else Locale.US,
                speechRate = 0.95f,
                bundledAssetPath = trPath
            )
        }
        return result
    }

    internal fun studioAssetPath(duaId: String, langCode: String, gender: DuaVoiceGender): String {
        return "dua_audio/${duaId}_${langCode}_${gender.id}.m4a"
    }

    internal fun assetExists(appContext: Context, assetPath: String): Boolean {
        return runCatching {
            appContext.assets.open(assetPath).use { true }
        }.getOrDefault(false)
    }

    private fun initTtsEngine(appContext: Context, enginePackage: String?) {
        runCatching { tts?.shutdown() }
        tts = null
        ttsReady = false

        val listener = TextToSpeech.OnInitListener { status ->
            mainHandler.post {
                if (status == TextToSpeech.SUCCESS && tts != null) {
                    ttsReady = true
                    configureTts(tts)
                    val queued = pendingSpeak
                    pendingSpeak = null
                    if (queued != null) {
                        startTtsSpeakPipeline(queued.first, queued.second, queued.third)
                    }
                } else {
                    runCatching { tts?.shutdown() }
                    tts = null
                    ttsReady = false
                    if (!triedDefaultFallback && enginePackage != null) {
                        triedDefaultFallback = true
                        initTtsEngine(appContext, enginePackage = null)
                    } else {
                        pendingSpeak = null
                        _playingDuaId.value = null
                        CarAudioFocusManager.releaseFocus(FOCUS_OWNER_ID)
                    }
                }
            }
        }

        tts = runCatching {
            if (enginePackage != null) {
                TextToSpeech(appContext, listener, enginePackage)
            } else {
                TextToSpeech(appContext, listener)
            }
        }.getOrNull()

        if (tts == null) {
            if (!triedDefaultFallback && enginePackage != null) {
                triedDefaultFallback = true
                initTtsEngine(appContext, enginePackage = null)
            } else {
                pendingSpeak = null
                _playingDuaId.value = null
                CarAudioFocusManager.releaseFocus(FOCUS_OWNER_ID)
            }
        }
    }

    private fun configureTts(engine: TextToSpeech?) {
        engine ?: return
        engine.setAudioAttributes(CarAudioFocusManager.mediaAudioAttributes)
        engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) = Unit

            override fun onDone(utteranceId: String?) {
                mainHandler.post {
                    handleUtteranceDone(utteranceId)
                }
            }

            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {
                mainHandler.post {
                    handleUtteranceError(utteranceId)
                }
            }

            override fun onError(utteranceId: String?, errorCode: Int) {
                mainHandler.post {
                    handleUtteranceError(utteranceId)
                }
            }
        })
    }

    /** Gives [engine] the Thai voice chosen for reading Du'a. */
    internal fun applyThaiVoice(context: Context, engine: TextToSpeech) {
        init(context)
        applyPreferredTtsVoice(engine, Locale("th", "TH"), _voiceConfig.value.gender, isOnline(context))
    }

    private fun startTtsSpeakPipeline(appContext: Context, dua: DuaItem, language: AppLanguage) {
        val engine = tts ?: run {
            stopSpeaking()
            return
        }
        val gender = _voiceConfig.value.gender
        val segments = buildTtsSegments(engine, dua, language, gender)
        if (segments.isEmpty()) {
            stopSpeaking()
            return
        }
        startPlaybackWithSegments(appContext, dua, language, segments)
    }

    private fun startPlaybackWithSegments(
        appContext: Context,
        dua: DuaItem,
        language: AppLanguage,
        segments: List<SpeechSegment>
    ) {
        val token = ++playbackToken
        _playingDuaId.value = dua.id

        val title = if (language == AppLanguage.TH) dua.titleTh else dua.titleEn
        CarAudioFocusManager.acquireFocus(
            context = appContext,
            ownerId = FOCUS_OWNER_ID,
            transient = true,
            title = title,
            subtitle = "Muslim Auto Du'a",
            callbacks = CarAudioFocusManager.FocusCallbacks(
                onStopRequested = { stopSpeaking() },
                onDuckChanged = { ducked ->
                    val vol = if (ducked) 0.25f else 1.0f
                    runCatching { activeMediaPlayer?.setVolume(vol, vol) }
                }
            )
        )

        queuedSegments = segments
        currentSegmentIndex = 0
        playSegmentAt(appContext, token, 0)
    }

    private fun buildTtsSegments(
        engine: TextToSpeech,
        dua: DuaItem,
        language: AppLanguage,
        gender: DuaVoiceGender
    ): List<SpeechSegment> {
        val result = mutableListOf<SpeechSegment>()

        val arabicLocale = resolveSupportedLocale(
            engine,
            listOf(Locale.forLanguageTag("ar-SA"), Locale.forLanguageTag("ar"))
        )
        if (arabicLocale != null && dua.arabicText.isNotBlank()) {
            result += SpeechSegment(
                key = "${dua.id}_ar_${arabicLocale.toLanguageTag()}_${gender.id}",
                text = dua.arabicText,
                locale = arabicLocale,
                speechRate = 0.84f,
                bundledAssetPath = null
            )
        }

        val preferredTransLocale = if (language == AppLanguage.TH) {
            Locale.forLanguageTag("th-TH")
        } else {
            Locale.US
        }
        val preferredText = if (language == AppLanguage.TH) dua.translationTh else dua.translationEn
        val fallbackEnText = dua.translationEn.ifBlank { dua.transliteration }

        val resolvedTrans = resolveSupportedLocale(engine, listOf(preferredTransLocale))
        if (resolvedTrans != null && preferredText.isNotBlank()) {
            result += SpeechSegment(
                key = "${dua.id}_tr_${resolvedTrans.toLanguageTag()}_${gender.id}",
                text = preferredText,
                locale = resolvedTrans,
                speechRate = 0.94f,
                bundledAssetPath = null
            )
        } else if (fallbackEnText.isNotBlank()) {
            val enLocale = resolveSupportedLocale(engine, listOf(Locale.US, Locale.ENGLISH, Locale.getDefault()))
                ?: Locale.US
            result += SpeechSegment(
                key = "${dua.id}_en_${enLocale.toLanguageTag()}_${gender.id}",
                text = fallbackEnText,
                locale = enLocale,
                speechRate = 0.94f,
                bundledAssetPath = null
            )
        }

        if (result.isEmpty() && dua.transliteration.isNotBlank()) {
            result += SpeechSegment(
                key = "${dua.id}_lit_default_${gender.id}",
                text = dua.transliteration,
                locale = Locale.getDefault(),
                speechRate = 0.92f,
                bundledAssetPath = null
            )
        }
        return result
    }

    private fun resolveSupportedLocale(engine: TextToSpeech, candidates: List<Locale>): Locale? {
        for (locale in candidates) {
            val avail = runCatching { engine.isLanguageAvailable(locale) }.getOrDefault(TextToSpeech.LANG_NOT_SUPPORTED)
            if (avail >= TextToSpeech.LANG_AVAILABLE) {
                return locale
            }
        }
        val wantedLangs = candidates.map { it.language }.toSet()
        val matchingVoice = runCatching {
            engine.voices?.firstOrNull { voice ->
                !voice.isNetworkConnectionRequired && voice.locale.language in wantedLangs
            } ?: engine.voices?.firstOrNull { voice ->
                voice.locale.language in wantedLangs
            }
        }.getOrNull()
        return matchingVoice?.locale
    }

    /**
     * Picks the highest-quality voice on the Android TTS engine matching [locale] and [gender],
     * prioritizing neural/high-quality offline voices and falling back to natural pitch tuning
     * when the installed TTS pack only offers a single voice for that language.
     */
    private fun isOnline(context: Context): Boolean {
        val manager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return false
        return runCatching {
            manager.getNetworkCapabilities(manager.activeNetwork)
                ?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) == true
        }.getOrDefault(false)
    }

    /** Returns true when the chosen voice needs the network. */
    private fun applyPreferredTtsVoice(
        engine: TextToSpeech,
        locale: Locale,
        gender: DuaVoiceGender,
        allowNetwork: Boolean
    ): Boolean {
        val voices = runCatching { engine.voices?.toList().orEmpty() }.getOrDefault(emptyList())
        val langVoices = voices.filter { it.locale.language.equals(locale.language, ignoreCase = true) }

        if (langVoices.isEmpty()) {
            engine.language = locale
            engine.setPitch(1.0f)
            return false
        }

        val scored = langVoices.map { voice ->
            var score = 0
            val name = voice.name.lowercase(Locale.US)
            val features = runCatching { voice.features.orEmpty() }.getOrDefault(emptySet())
            val joined = "$name ${features.joinToString(" ").lowercase(Locale.US)}"

            // Online voices are the most natural ones; offline voices keep the car working without signal.
            if (!voice.isNetworkConnectionRequired) score += 25
            else if (allowNetwork) score += 40
            else score -= 200
            if (TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED in features) score -= 200
            if (voice.quality >= Voice.QUALITY_VERY_HIGH) score += 30
            else if (voice.quality >= Voice.QUALITY_HIGH) score += 20
            else if (voice.quality >= Voice.QUALITY_NORMAL) score += 10

            // Exact country match (e.g. th-TH, ar-SA, en-US)
            if (voice.locale.country.equals(locale.country, ignoreCase = true)) score += 8

            val detectedGender = inferTtsVoiceGender(joined)
            if (detectedGender == gender) score += 60
            else if (detectedGender != null) score -= 40

            voice to score
        }.maxByOrNull { it.second }

        if (scored != null) {
            val bestVoice = scored.first
            runCatching { engine.voice = bestVoice }.onFailure { engine.language = locale }
            // Synthesize at the natural pitch; playback shifts it if it does not fit the gender.
            engine.setPitch(1.0f)
            return bestVoice.isNetworkConnectionRequired
        } else {
            engine.language = locale
            engine.setPitch(1.0f)
            return false
        }
    }

    private fun inferTtsVoiceGender(nameAndFeaturesLower: String): DuaVoiceGender? {
        if ("female" in nameAndFeaturesLower || "woman" in nameAndFeaturesLower) return DuaVoiceGender.FEMALE
        if ("male" in nameAndFeaturesLower || "man" in nameAndFeaturesLower) return DuaVoiceGender.MALE
        // Known Google TTS Neural/Local voice identifiers across Thai, Arabic, and English
        val femaleHints = listOf("th-th-x-mol", "ar-xa-x-arz", "ar-xa-x-are", "en-us-x-sfg", "en-us-x-tpf", "en-us-x-iob")
        val maleHints = listOf("th-th-x-thb", "ar-xa-x-ard", "ar-xa-x-arc", "en-us-x-iom", "en-us-x-tpd", "en-us-x-iol")
        if (femaleHints.any { it in nameAndFeaturesLower }) return DuaVoiceGender.FEMALE
        if (maleHints.any { it in nameAndFeaturesLower }) return DuaVoiceGender.MALE
        return null
    }

    private fun playSegmentAt(appContext: Context, token: Long, index: Int) {
        if (token != playbackToken) return
        val segment = queuedSegments.getOrNull(index) ?: run {
            stopSpeaking()
            return
        }
        currentSegmentIndex = index

        // 1. Bundled Studio Natural audio clip (0ms offline playback, broadcast quality)
        val bundledPath = segment.bundledAssetPath
        if (bundledPath != null) {
            playBundledAssetViaMediaPlayer(appContext, token, index, bundledPath)
            return
        }

        // 2. Cached synthesized WAV from Android TTS. Online voices sound noticeably more natural,
        // so a clip made with one is preferred and can be replayed even without a connection.
        val networkCache = cachedWavFile(appContext, "${segment.key}_net")
        if (networkCache.exists() && networkCache.length() > 64L) {
            playFileViaMediaPlayer(appContext, token, index, networkCache)
            return
        }
        val allowNetwork = !networkVoiceFailed && isOnline(appContext)
        val cacheFile = cachedWavFile(appContext, segment.key)
        if (!allowNetwork && cacheFile.exists() && cacheFile.length() > 64L) {
            playFileViaMediaPlayer(appContext, token, index, cacheFile)
            return
        }

        val engine = tts ?: run {
            stopSpeaking()
            return
        }

        engine.stop()
        usingNetworkVoice = applyPreferredTtsVoice(engine, segment.locale, _voiceConfig.value.gender, allowNetwork)
        engine.setSpeechRate(segment.speechRate)
        val outputFile = if (usingNetworkVoice) networkCache else cacheFile
        if (!usingNetworkVoice && cacheFile.exists() && cacheFile.length() > 64L) {
            playFileViaMediaPlayer(appContext, token, index, cacheFile)
            return
        }

        val uttId = "synth_${token}_$index"
        currentSynthFile = outputFile
        currentSynthToken = token
        activeDirectSpeakUtteranceId = null

        val params = Bundle().apply {
            putInt(TextToSpeech.Engine.KEY_PARAM_STREAM, AudioManager.STREAM_MUSIC)
            putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, 1.0f)
        }
        outputFile.parentFile?.mkdirs()
        runCatching { if (outputFile.exists()) outputFile.delete() }

        // Synthesizing to a local WAV and playing via Muslim Auto's MediaPlayer ensures the
        // audio track belongs to Muslim Auto's UID with USAGE_MEDIA + AudioFocus + MediaSession,
        // which Android Auto routes reliably to the car speakers.
        val synthStatus = runCatching {
            engine.synthesizeToFile(segment.text, params, outputFile, uttId)
        }.getOrDefault(TextToSpeech.ERROR)

        if (synthStatus != TextToSpeech.SUCCESS) {
            currentSynthFile = null
            speakDirectFallback(token, index, segment)
        }
    }

    private fun playBundledAssetViaMediaPlayer(
        appContext: Context,
        token: Long,
        index: Int,
        assetPath: String
    ) {
        if (token != playbackToken) return
        releaseMediaPlayer()

        val playedDirect = runCatching {
            appContext.assets.openFd(assetPath).use { afd ->
                val mp = MediaPlayer().apply {
                    setAudioAttributes(CarAudioFocusManager.mediaAudioAttributes)
                    setVolume(1.0f, 1.0f)
                    setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
                    setOnPreparedListener { player ->
                        if (token != playbackToken) {
                            runCatching { player.release() }
                            return@setOnPreparedListener
                        }
                        player.start()
                    }
                    setOnCompletionListener {
                        if (token == playbackToken) {
                            releaseMediaPlayer()
                            advanceOrFinish(token, index, pauseBeforeNext = true)
                        }
                    }
                    setOnErrorListener { _, _, _ ->
                        if (token == playbackToken) {
                            releaseMediaPlayer()
                            advanceOrFinish(token, index)
                        }
                        true
                    }
                    prepareAsync()
                }
                activeMediaPlayer = mp
            }
            true
        }.getOrDefault(false)

        if (playedDirect) return

        // Fallback if an APK packager compressed the asset: extract once to cacheDir and play
        val extracted = File(File(appContext.cacheDir, "dua_studio"), assetPath.replace('/', '_'))
        val extractedOk = runCatching {
            extracted.parentFile?.mkdirs()
            if (!extracted.exists() || extracted.length() <= 64L) {
                appContext.assets.open(assetPath).use { input ->
                    extracted.outputStream().use { output -> input.copyTo(output) }
                }
            }
            extracted.exists() && extracted.length() > 64L
        }.getOrDefault(false)

        if (extractedOk) {
            playFileViaMediaPlayer(appContext, token, index, extracted)
        } else {
            advanceOrFinish(token, index)
        }
    }

    private fun speakDirectFallback(token: Long, index: Int, segment: SpeechSegment) {
        if (token != playbackToken) return
        val engine = tts ?: run {
            stopSpeaking()
            return
        }
        engine.setAudioAttributes(CarAudioFocusManager.mediaAudioAttributes)
        val context = activeAppContext
        val allowNetwork = !networkVoiceFailed && context != null && isOnline(context)
        usingNetworkVoice = applyPreferredTtsVoice(engine, segment.locale, _voiceConfig.value.gender, allowNetwork)
        engine.setSpeechRate(segment.speechRate)
        engine.setPitch(if (_voiceConfig.value.gender == DuaVoiceGender.MALE) 0.82f else 1.15f)
        val uttId = "direct_${token}_$index"
        activeDirectSpeakUtteranceId = uttId
        val params = Bundle().apply {
            putInt(TextToSpeech.Engine.KEY_PARAM_STREAM, AudioManager.STREAM_MUSIC)
            putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, 1.0f)
        }
        val res = runCatching {
            engine.speak(segment.text, TextToSpeech.QUEUE_FLUSH, params, uttId)
        }.getOrDefault(TextToSpeech.ERROR)
        if (res != TextToSpeech.SUCCESS) {
            advanceOrFinish(token, index)
        }
    }

    private fun handleUtteranceDone(utteranceId: String?) {
        if (utteranceId == null) return
        val appContext = activeAppContext ?: return
        val token = playbackToken

        if (utteranceId == "synth_${currentSynthToken}_$currentSegmentIndex" &&
            currentSynthToken == token
        ) {
            val wav = currentSynthFile
            currentSynthFile = null
            if (wav != null && wav.exists() && wav.length() > 64L) {
                playFileViaMediaPlayer(appContext, token, currentSegmentIndex, wav)
            } else {
                val seg = queuedSegments.getOrNull(currentSegmentIndex)
                if (seg != null) {
                    speakDirectFallback(token, currentSegmentIndex, seg)
                } else {
                    stopSpeaking()
                }
            }
        } else if (utteranceId == activeDirectSpeakUtteranceId) {
            activeDirectSpeakUtteranceId = null
            advanceOrFinish(token, currentSegmentIndex, pauseBeforeNext = true)
        }
    }

    private fun handleUtteranceError(utteranceId: String?) {
        val token = playbackToken
        if (utteranceId == "synth_${currentSynthToken}_$currentSegmentIndex" &&
            currentSynthToken == token
        ) {
            runCatching { currentSynthFile?.delete() }
            currentSynthFile = null
            val seg = queuedSegments.getOrNull(currentSegmentIndex)
            val context = activeAppContext
            if (usingNetworkVoice && context != null) {
                // Weak signal: retry this line with the offline voice.
                networkVoiceFailed = true
                playSegmentAt(context, token, currentSegmentIndex)
            } else if (seg != null) {
                speakDirectFallback(token, currentSegmentIndex, seg)
            } else {
                stopSpeaking()
            }
        } else if (utteranceId == activeDirectSpeakUtteranceId) {
            activeDirectSpeakUtteranceId = null
            advanceOrFinish(token, currentSegmentIndex)
        }
    }

    private fun playFileViaMediaPlayer(appContext: Context, token: Long, index: Int, audioFile: File) {
        if (token != playbackToken) return
        releaseMediaPlayer()
        val pitch = VoicePitch.factorFor(VoicePitch.medianPitchHz(audioFile), _voiceConfig.value.gender)
        runCatching {
            val mp = MediaPlayer().apply {
                setAudioAttributes(CarAudioFocusManager.mediaAudioAttributes)
                setVolume(1.0f, 1.0f)
                FileInputStream(audioFile).use { fis ->
                    setDataSource(fis.fd)
                }
                setOnPreparedListener { player ->
                    if (token != playbackToken) {
                        runCatching { player.release() }
                        return@setOnPreparedListener
                    }
                    if (pitch != 1f) {
                        runCatching { player.playbackParams = PlaybackParams().setPitch(pitch) }
                    }
                    player.start()
                }
                setOnCompletionListener {
                    if (token == playbackToken) {
                        releaseMediaPlayer()
                        advanceOrFinish(token, index, pauseBeforeNext = true)
                    }
                }
                setOnErrorListener { _, _, _ ->
                    if (token == playbackToken) {
                        runCatching { audioFile.delete() }
                        releaseMediaPlayer()
                        val seg = queuedSegments.getOrNull(index)
                        if (seg != null && seg.bundledAssetPath == null) {
                            speakDirectFallback(token, index, seg)
                        } else {
                            advanceOrFinish(token, index)
                        }
                    }
                    true
                }
                prepareAsync()
            }
            activeMediaPlayer = mp
        }.onFailure {
            runCatching { audioFile.delete() }
            releaseMediaPlayer()
            val seg = queuedSegments.getOrNull(index)
            if (seg != null && seg.bundledAssetPath == null) {
                speakDirectFallback(token, index, seg)
            } else {
                advanceOrFinish(token, index)
            }
        }
    }

    private fun advanceOrFinish(token: Long, finishedIndex: Int, pauseBeforeNext: Boolean = false) {
        if (token != playbackToken) return
        val appContext = activeAppContext
        val nextIndex = finishedIndex + 1
        if (appContext != null && nextIndex < queuedSegments.size) {
            if (pauseBeforeNext) {
                val r = Runnable {
                    pendingAdvanceRunnable = null
                    playSegmentAt(appContext, token, nextIndex)
                }
                pendingAdvanceRunnable = r
                mainHandler.postDelayed(r, INTER_SEGMENT_PAUSE_MS)
            } else {
                playSegmentAt(appContext, token, nextIndex)
            }
        } else {
            stopSpeaking()
        }
    }

    private fun releaseMediaPlayer() {
        activeMediaPlayer?.let { mp ->
        }
        runCatching { activeMediaPlayer?.stop() }
        runCatching { activeMediaPlayer?.release() }
        activeMediaPlayer = null
    }

    private fun cachedWavFile(appContext: Context, key: String): File {
        val safeName = key.replace(Regex("[^a-zA-Z0-9._-]"), "_")
        return File(File(appContext.cacheDir, "dua_tts"), "$safeName.wav")
    }
}
