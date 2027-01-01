package com.ruchdir.muslimauto.home

import android.content.Context
import android.media.MediaPlayer
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.FileInputStream

/** What is read for each passage, in this order. */
enum class TafsirPart { ARABIC, TRANSLATION, TAFSIR }

/** Ayahs [from]..[to] that share one commentary. */
data class TafsirPassage(val from: Int, val to: Int, val text: String)

data class TafsirSurah(val number: Int, val name: String, val passages: List<TafsirPassage>)

/**
 * One piece read in one go: a recited Ayah, or a sentence or two of Thai. Pieces that belong
 * together (one Ayah with its meaning, one passage of commentary) share a [unit].
 */
data class TafsirStep(
    val part: TafsirPart,
    val unit: Int,
    val from: Int,
    val to: Int,
    val text: String,
    val words: List<String> = emptyList()
)

data class TafsirUiState(
    val surahs: List<TafsirSurah> = emptyList(),
    val surahIndex: Int = 0,
    val parts: Set<TafsirPart> = TafsirPart.entries.toSet(),
    val steps: List<TafsirStep> = emptyList(),
    val stepIndex: Int = 0,
    val playing: Boolean = false,
    /** The word being recited, or -1. */
    val activeWord: Int = -1,
    val translator: String = "",
    val message: String? = null,
    /** How the download for listening offline is going, or how it ended. */
    val offline: String? = null
) {
    val surah: TafsirSurah? get() = surahs.getOrNull(surahIndex)
    val step: TafsirStep? get() = steps.getOrNull(stepIndex)

    /** Says once where the text comes from and who translated it. */
    val source: String
        get() = sourceLine(translator)

    /** "อายะฮ์ 6", or "ตัฟซีร อายะฮ์ 1–16". */
    val position: String
        get() {
            val step = step ?: return ""
            val range = ayahRange(step.from, step.to)
            return if (step.part == TafsirPart.TAFSIR) "ตัฟซีร $range" else range
        }
}

private fun sourceLine(translator: String): String =
    "ต้นฉบับ: ตัฟซีรอิบนุกะษีร ภาษาอาหรับ · แปลด้วย $translator · ยังไม่ตรวจสอบ"

private fun ayahRange(from: Int, to: Int): String = if (from == to) "อายะฮ์ $from" else "อายะฮ์ $from–$to"

/**
 * Reads Juz 30 aloud: each Ayah recited and then its Thai meaning, and once the Surah is through,
 * Tafsir Ibn Kathir. The Thai is spoken by the phone from the bundled text, so a corrected
 * translation is heard as soon as the app has it. The pages say that it is unreviewed.
 */
object TafsirRepository {

    private const val ASSET = "tafsir_th/juz30.json"
    private const val PREFS = "tafsir"
    private const val FOCUS_OWNER_ID = "tafsir"
    private const val MAX_CHUNK = 260
    // Short enough for one screen of the car at a readable size.
    private const val TAFSIR_CHUNK = 160

    private val _state = MutableStateFlow(TafsirUiState())
    val state: StateFlow<TafsirUiState> = _state.asStateFlow()

    // Lazy, so that stopping a player that never started needs no Android main thread.
    private val mainHandler by lazy { Handler(Looper.getMainLooper()) }
    private val scope by lazy { CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate) }
    private var appContext: Context? = null
    private var player: MediaPlayer? = null
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var pendingSpeech: (() -> Unit)? = null
    private var loading: Job? = null
    /** True while the player holds a recorded commentary. */
    private var recording = false
    /** Numbers each step played, so a finished or stopped one cannot move the queue on. */
    private var token = 0
    private var highlight: Runnable? = null
    /** Where a recording was paused: the step and the millisecond. */
    private var recordedAt: Pair<Int, Int>? = null

    fun initialize(context: Context) {
        val app = context.applicationContext
        appContext = app
        TafsirAudioStore.refreshInBackground(app)
        if (_state.value.surahs.isNotEmpty()) return
        TafsirAudioStore.initialize(app)
        val data = bundled(app)
        val saved = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val parts = saved.getStringSet("parts", null)
            ?.mapNotNull { name -> TafsirPart.entries.firstOrNull { it.name == name } }
            ?.toSet().orEmpty().ifEmpty { TafsirPart.entries.toSet() }
        _state.value = TafsirUiState(surahs = data.surahs, parts = parts, translator = data.translator)
        show(saved.getInt("surah", 0), saved.getInt("unit", 0))
    }

    private class Bundled(val surahs: List<TafsirSurah>, val translator: String)

    private var bundledCache: Bundled? = null

    /** Reads the shipped text before it is asked for; safe off the main thread. */
    fun preload(context: Context) {
        bundled(context.applicationContext)
    }

    /** The text shipped with the app, read once. */
    @Synchronized
    private fun bundled(context: Context): Bundled = bundledCache ?: run {
        val asset = JSONObject(context.assets.open(ASSET).bufferedReader().use { it.readText() })
        val surahs = asset.getJSONArray("surahs")
        Bundled(
            (0 until surahs.length()).map { i ->
                val surah = surahs.getJSONObject(i)
                val passages = surah.getJSONArray("passages")
                TafsirSurah(
                    surah.getInt("number"),
                    surah.getString("name"),
                    (0 until passages.length()).map { j ->
                        val passage = passages.getJSONObject(j)
                        TafsirPassage(passage.getInt("from"), passage.getInt("to"), passage.getString("text"))
                    }
                )
            },
            asset.getString("translator")
        ).also { bundledCache = it }
    }

    internal fun load(context: Context): List<TafsirSurah> = bundled(context).surahs

    /** The Thai commentary covering one Ayah, for the reading page, or null outside Juz 30. */
    data class ThaiCommentary(val title: String, val body: String)

    fun thaiCommentary(context: Context, verseKey: String): ThaiCommentary? {
        val (surahNumber, ayah) = verseKey.split(':').mapNotNull { it.toIntOrNull() }
            .takeIf { it.size == 2 } ?: return null
        val data = runCatching { bundled(context.applicationContext) }.getOrNull() ?: return null
        val passage = data.surahs.firstOrNull { it.number == surahNumber }
            ?.passages?.firstOrNull { ayah in it.from..it.to } ?: return null
        // The same one line about the source as the Tafsir page.
        return ThaiCommentary(
            "ตัฟซีร อิบนุกะษีร ${ayahRange(passage.from, passage.to)}",
            "${sourceLine(data.translator)}\n\n${shown(passage.text)}"
        )
    }

    /** Makes a Thai text comfortable to hear: no Arabic script, marks or symbols the voice spells out. */
    internal fun spoken(text: String): String = text
        .replace("ﷺ", " ศ็อลลัลลอฮุอะลัยฮิวะสัลลัม ")
        .replace(Regex("[\\u0600-\\u06FF\\u0750-\\u077F\\uFB50-\\uFDFF\\uFE70-\\uFEFF]+"), " ")
        .replace("\u0E3A", "")
        .replace(Regex("[﴿﴾*\"“”#\\[\\]]"), "")
        .replace(Regex("[ \\t]+"), " ")
        .trim()

    /** The text as put on screen: the ornate Qur'an brackets are missing from the Thai font. */
    internal fun shown(text: String): String = text.replace('﴿', '«').replace('﴾', '»')

    /** Cuts a long text at paragraph ends and spaces into pieces the voice engine accepts. */
    internal fun chunks(text: String, limit: Int = MAX_CHUNK): List<String> {
        val result = mutableListOf<String>()
        for (paragraph in text.split('\n').map { it.trim() }.filter { it.isNotEmpty() }) {
            val piece = StringBuilder()
            for (word in paragraph.split(' ')) {
                if (piece.isNotEmpty() && piece.length + word.length + 1 > limit) {
                    result.add(piece.toString())
                    piece.setLength(0)
                }
                if (piece.isNotEmpty()) piece.append(' ')
                piece.append(word)
            }
            var rest = piece.toString()
            while (rest.length > limit * 2) {
                result.add(rest.take(limit))
                rest = rest.drop(limit)
            }
            if (rest.isNotEmpty()) result.add(rest)
        }
        return result
    }

    internal fun steps(
        surah: TafsirSurah,
        parts: Set<TafsirPart>,
        verses: Map<Int, SurahVerseItem>
    ): List<TafsirStep> = buildList {
        var unit = 0
        // The whole Surah, Ayah by Ayah, each followed by its meaning.
        for (ayah in 1..surah.passages.last().to) {
            val verse = verses[ayah]
            val words = verse?.words.orEmpty()
            val before = size
            if (TafsirPart.ARABIC in parts) {
                add(TafsirStep(TafsirPart.ARABIC, unit, ayah, ayah, "${surah.number}:$ayah", words))
            }
            if (TafsirPart.TRANSLATION in parts) {
                chunks(verse?.translationTh.orEmpty()).forEach {
                    add(TafsirStep(TafsirPart.TRANSLATION, unit, ayah, ayah, it, words))
                }
            }
            if (size > before) unit++
        }
        // Then the commentary, passage by passage.
        if (TafsirPart.TAFSIR in parts) {
            for (passage in surah.passages) {
                chunks(passage.text, TAFSIR_CHUNK).filter { spoken(it).isNotEmpty() }.forEach {
                    add(TafsirStep(TafsirPart.TAFSIR, unit, passage.from, passage.to, it))
                }
                unit++
            }
        }
    }

    /** Puts a Surah on the page, ready to play from the start of [unit]. */
    private fun show(surahIndex: Int, unit: Int) {
        val app = appContext ?: return
        val current = _state.value
        if (current.surahs.isEmpty()) return
        val s = surahIndex.coerceIn(0, current.surahs.lastIndex)
        val surah = current.surahs[s]
        val verses = QuranRepository.getSurahVersesOffline(app, surah.number).associateBy { it.verseNumber }
        val steps = steps(surah, current.parts, verses)
        _state.value = current.copy(
            surahIndex = s,
            steps = steps,
            stepIndex = steps.indexOfFirst { it.unit >= unit }.coerceAtLeast(0),
            activeWord = -1,
            message = null
        )
        save(app)
    }

    private fun save(app: Context) {
        app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putInt("surah", _state.value.surahIndex)
            .putInt("unit", _state.value.step?.unit ?: 0)
            .apply()
    }

    /** True if there is commentary for this Surah. */
    fun hasSurah(context: Context, number: Int): Boolean {
        if (_state.value.surahs.isEmpty()) initialize(context)
        return _state.value.surahs.any { it.number == number }
    }

    /**
     * Shows a Surah of the Qur'an list, from its start or at the commentary on [ayah]. It does not
     * start reading. The recitation is paused, so that the two are never heard together.
     */
    fun openSurah(context: Context, number: Int, ayah: Int? = null) {
        initialize(context)
        val index = _state.value.surahs.indexOfFirst { it.number == number }
        if (index < 0) return
        val surahs = QuranSurahRepository.state.value
        if (surahs.playingSurahNumber != null && !surahs.isPaused) {
            QuranSurahRepository.togglePauseResume(context.applicationContext)
        }
        halt()
        recordedAt = null
        // Asking for an Ayah's commentary turns the commentary back on.
        if (ayah != null && TafsirPart.TAFSIR !in _state.value.parts) {
            _state.value = _state.value.copy(parts = _state.value.parts + TafsirPart.TAFSIR)
        }
        show(index, 0)
        if (ayah != null) {
            val steps = _state.value.steps
            val at = steps.indexOfFirst { it.part == TafsirPart.TAFSIR && ayah in it.from..it.to }
            if (at >= 0) {
                _state.value = _state.value.copy(stepIndex = at)
                appContext?.let(::save)
            }
        }
    }

    /** Moves to a Surah or a place in it; playback carries on there if it was playing. */
    fun open(surahIndex: Int, unit: Int = 0) {
        val wasPlaying = _state.value.playing
        halt()
        recordedAt = null
        show(surahIndex, unit)
        if (wasPlaying) playStep()
    }

    /** The next Ayah or passage, running on into the next Surah. False at the end of the Juz. */
    fun next(): Boolean {
        val current = _state.value
        val unit = current.step?.unit ?: return false
        when {
            current.steps.any { it.unit > unit } -> open(current.surahIndex, unit + 1)
            current.surahIndex < current.surahs.lastIndex -> open(current.surahIndex + 1)
            else -> return false
        }
        return true
    }

    fun previous() {
        val current = _state.value
        val unit = current.step?.unit ?: return
        val earlier = current.steps.lastOrNull { it.unit < unit }?.unit
        when {
            earlier != null -> open(current.surahIndex, earlier)
            current.surahIndex > 0 -> open(current.surahIndex - 1)
        }
    }

    /** Turns a part on or off. One part always stays on. */
    fun togglePart(context: Context, part: TafsirPart) {
        initialize(context)
        val current = _state.value
        val parts = if (part in current.parts) current.parts - part else current.parts + part
        if (parts.isEmpty()) return
        val wasPlaying = current.playing
        val place = current.step
        halt()
        _state.value = _state.value.copy(parts = parts)
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putStringSet("parts", parts.map { it.name }.toSet()).apply()
        // Stay at the same place, whatever the numbering of the pieces becomes.
        show(current.surahIndex, 0)
        val index = _state.value.steps.indexOfFirst { step ->
            place != null && step.to >= place.from &&
                (place.part != TafsirPart.TAFSIR || step.part == TafsirPart.TAFSIR)
        }
        if (index > 0) _state.value = _state.value.copy(stepIndex = index)
        if (wasPlaying) playStep()
    }

    fun togglePlay(context: Context) {
        initialize(context)
        if (_state.value.playing) pause() else play(context)
    }

    private fun play(context: Context) {
        val app = context.applicationContext
        val surah = _state.value.surah ?: return
        QuranRepository.stopAudio()
        QuranSurahRepository.stopPlayback()
        DuaRepository.stopSpeaking()
        CarAudioFocusManager.acquireFocus(
            context = app,
            ownerId = FOCUS_OWNER_ID,
            transient = false,
            title = "ตัฟซีร ${surah.name}",
            subtitle = "Muslim Auto",
            callbacks = CarAudioFocusManager.FocusCallbacks(
                onPlayRequested = { play(app) },
                onPauseRequested = { pause() },
                onStopRequested = { pause() },
                onSkipNext = { next() },
                onSkipPrevious = { previous() }
            )
        )
        _state.value = _state.value.copy(playing = true, message = null)
        // Fetch the recording while the Ayahs are recited, so that it is ready when its turn comes.
        if (TafsirPart.TAFSIR in _state.value.parts && TafsirAudioStore.state.value.has(surah.number)) {
            scope.launch { TafsirAudioStore.file(app, surah.number) }
        }
        playStep()
    }

    /** Stops the sound and keeps the place; playing again starts the same piece over. */
    fun pause() {
        if (!_state.value.playing) return
        val step = _state.value.step
        if (step?.part == TafsirPart.TAFSIR && recording) {
            recordedAt = player?.let { _state.value.stepIndex to runCatching { it.currentPosition }.getOrDefault(0) }
        }
        halt()
        _state.value = _state.value.copy(playing = false)
        CarAudioFocusManager.setPausedState(FOCUS_OWNER_ID, paused = true)
    }

    fun stop() {
        halt()
        if (_state.value.playing) _state.value = _state.value.copy(playing = false)
        CarAudioFocusManager.releaseFocus(FOCUS_OWNER_ID)
    }

    private fun halt() {
        token++
        loading?.cancel()
        pendingSpeech = null
        highlight?.let { mainHandler.removeCallbacks(it) }
        highlight = null
        runCatching { tts?.stop() }
        runCatching { player?.release() }
        player = null
        recording = false
    }

    private fun playStep() {
        if (!_state.value.playing) return
        val step = _state.value.step
        if (step == null) {
            advance()
            return
        }
        val mine = ++token
        val surah = _state.value.surah ?: return
        when {
            step.part == TafsirPart.ARABIC -> recite(step, mine)
            step.part == TafsirPart.TAFSIR && TafsirAudioStore.state.value.has(surah.number) ->
                playRecording(step, surah.number, mine)
            else -> speak(step, mine)
        }
    }

    /**
     * Plays the recorded commentary of the whole Surah. The text on screen follows it by its share
     * of the letters, as the recording carries no timings.
     */
    private fun playRecording(step: TafsirStep, surah: Int, mine: Int) {
        val app = appContext ?: return
        runCatching { player?.release() }
        player = null
        loading = scope.launch {
            if (surah !in TafsirAudioStore.state.value.downloaded) {
                _state.value = _state.value.copy(message = "กำลังโหลดเสียงตัฟซีร…")
            }
            val source = TafsirAudioStore.file(app, surah)
            if (mine != token) return@launch
            // Without the file the phone's own voice reads on.
            val fallBack = {
                recording = false
                _state.value = _state.value.copy(message = TafsirAudioStore.state.value.message)
                speak(step, mine)
            }
            if (source == null) {
                fallBack()
                return@launch
            }
            _state.value = _state.value.copy(message = null)
            runCatching {
                player = MediaPlayer().apply {
                    setAudioAttributes(CarAudioFocusManager.mediaAudioAttributes)
                    FileInputStream(source).use { setDataSource(it.fd) }
                    setOnCompletionListener { mainHandler.post { if (mine == token) finishRecording() } }
                    setOnErrorListener { _, _, _ ->
                        if (mine == token) fallBack()
                        true
                    }
                    setOnPreparedListener {
                        if (mine != token) return@setOnPreparedListener
                        recording = true
                        val index = _state.value.stepIndex
                        val start = recordedAt?.takeIf { at -> at.first == index }?.second
                            ?: (shares(_state.value.steps)[index].orZero() * it.duration).toInt()
                        recordedAt = null
                        it.seekTo(start)
                        it.start()
                        followRecording(mine)
                    }
                    prepareAsync()
                }
            }.onFailure { fallBack() }
        }
    }

    private fun Float?.orZero() = this ?: 0f

    /** How far into the commentary each of its steps begins, from 0 to 1. */
    internal fun shares(steps: List<TafsirStep>): Map<Int, Float> {
        val total = steps.filter { it.part == TafsirPart.TAFSIR }.sumOf { it.text.length }.coerceAtLeast(1)
        var before = 0
        return buildMap {
            steps.forEachIndexed { index, step ->
                if (step.part == TafsirPart.TAFSIR) {
                    put(index, before.toFloat() / total)
                    before += step.text.length
                }
            }
        }
    }

    private fun followRecording(mine: Int) {
        val shares = shares(_state.value.steps)
        val tick = object : Runnable {
            override fun run() {
                val playing = player
                if (mine != token || playing == null) return
                val duration = runCatching { playing.duration }.getOrDefault(0)
                if (duration > 0) {
                    val at = runCatching { playing.currentPosition }.getOrDefault(0).toFloat() / duration
                    val current = _state.value.stepIndex
                    val index = shares.entries.lastOrNull { it.value <= at }?.key ?: current
                    // Only forwards, so a seek that lands a little early does not jump the page back.
                    if (index > current) {
                        _state.value = _state.value.copy(stepIndex = index)
                        appContext?.let { save(it) }
                    }
                }
                mainHandler.postDelayed(this, 500L)
            }
        }
        highlight = tick
        mainHandler.post(tick)
    }

    /** The recording holds the rest of the Surah, so what comes after it is the next Surah. */
    private fun finishRecording() {
        val current = _state.value
        if (!current.playing) return
        if (current.surahIndex < current.surahs.lastIndex) open(current.surahIndex + 1) else stop()
    }

    private fun finished(mine: Int) {
        mainHandler.post { if (mine == token && _state.value.playing) advance() }
    }

    private fun advance() {
        val current = _state.value
        if (current.stepIndex < current.steps.lastIndex) {
            _state.value = current.copy(stepIndex = current.stepIndex + 1, activeWord = -1)
            appContext?.let { save(it) }
            playStep()
        } else if (!next()) {
            stop()
        }
    }

    private fun recite(step: TafsirStep, mine: Int) {
        val app = appContext ?: return
        loading = scope.launch {
            val source = withContext(Dispatchers.IO) { QuranRepository.ayahRecitation(app, step.text) }
            if (mine != token) return@launch
            val skip = {
                _state.value = _state.value.copy(message = "เสียงอาหรับต้องใช้อินเทอร์เน็ต")
                finished(mine)
            }
            if (source == null) {
                skip()
                return@launch
            }
            runCatching {
                player = MediaPlayer().apply {
                    setAudioAttributes(CarAudioFocusManager.mediaAudioAttributes)
                    FileInputStream(source).use { setDataSource(it.fd) }
                    setOnCompletionListener { finished(mine) }
                    setOnErrorListener { _, _, _ ->
                        skip()
                        true
                    }
                    setOnPreparedListener {
                        if (mine == token) {
                            it.start()
                            follow(app, step, mine)
                        }
                    }
                    prepareAsync()
                }
            }.onFailure { skip() }
        }
    }

    /** Moves the lit word along with the recitation. */
    private fun follow(app: Context, step: TafsirStep, mine: Int) {
        if (step.words.isEmpty()) return
        var timing: KaraokeVerseTiming? = null
        scope.launch {
            timing = withContext(Dispatchers.IO) {
                QuranRepository.recitationWordTimings(app, step.text.substringBefore(':').toInt())[step.from]
            }
        }
        val tick = object : Runnable {
            override fun run() {
                val playing = player
                if (mine != token || playing == null) return
                val duration = runCatching { playing.duration }.getOrDefault(0)
                if (duration > 0) {
                    val fraction = runCatching { playing.currentPosition }.getOrDefault(0).toFloat() / duration
                    val word = QuranKaraokeSyncRepository.wordAt(step.words, timing, fraction)
                    if (word != _state.value.activeWord) _state.value = _state.value.copy(activeWord = word)
                }
                mainHandler.postDelayed(this, 80L)
            }
        }
        highlight = tick
        mainHandler.post(tick)
    }

    private fun speak(step: TafsirStep, mine: Int) {
        val app = appContext ?: return
        val say = say@{
            val engine = tts ?: return@say
            runCatching { player?.release() }
            player = null
            DuaRepository.applyThaiVoice(app, engine)
            engine.setSpeechRate(0.95f)
            engine.setAudioAttributes(CarAudioFocusManager.mediaAudioAttributes)
            val text = spoken(step.text)
            if (text.isEmpty() ||
                engine.speak(text, TextToSpeech.QUEUE_FLUSH, Bundle(), mine.toString()) != TextToSpeech.SUCCESS
            ) {
                finished(mine)
            }
        }
        if (tts != null && ttsReady) {
            say()
            return
        }
        pendingSpeech = say
        if (tts == null) createEngine(app)
    }

    private fun createEngine(app: Context) {
        tts = TextToSpeech(app) { status ->
            mainHandler.post {
                if (status != TextToSpeech.SUCCESS) {
                    tts = null
                    _state.value = _state.value.copy(message = "เครื่องนี้ไม่มีเสียงอ่านภาษาไทย")
                    stop()
                    return@post
                }
                ttsReady = true
                tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) = Unit
                    override fun onDone(utteranceId: String?) {
                        utteranceId?.toIntOrNull()?.let { finished(it) }
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        utteranceId?.toIntOrNull()?.let { finished(it) }
                    }
                })
                pendingSpeech?.invoke()
                pendingSpeech = null
            }
        }
    }

    private var saving: Job? = null

    /**
     * Fetches what needs the network: the recited Ayahs of the whole Juz and the recorded
     * commentaries there are. The meanings come with the app and are read by the phone.
     */
    fun downloadOffline(context: Context) {
        initialize(context)
        val app = context.applicationContext
        if (saving?.isActive == true) return
        saving = scope.launch {
            val ayahs = _state.value.surahs.flatMap { surah ->
                (1..surah.passages.last().to).map { "${surah.number}:$it" }
            }
            var missed = 0
            for ((index, key) in ayahs.withIndex()) {
                if (index % 10 == 0) {
                    _state.value = _state.value.copy(offline = "กำลังโหลดเสียงอาหรับ $index/${ayahs.size}")
                }
                if (withContext(Dispatchers.IO) { QuranRepository.ayahRecitation(app, key) } == null) missed++
                // Not one of the first few came: there is no network to go on with.
                if (missed >= 5 && missed == index + 1) break
            }
            TafsirAudioStore.refresh(app, force = true)
            var failed = 0
            for (surah in TafsirAudioStore.state.value.available.keys.sorted()) {
                _state.value = _state.value.copy(offline = "กำลังโหลดเสียงตัฟซีร ซูเราะฮ์ $surah")
                TafsirAudioStore.file(app, surah)
                if (surah !in TafsirAudioStore.state.value.downloaded) failed++
            }
            val recorded = TafsirAudioStore.state.value.downloaded.size
            _state.value = _state.value.copy(
                offline = if (missed == 0 && failed == 0) {
                    "พร้อมฟังออฟไลน์: เสียงอาหรับครบ และตัฟซีรบันทึก $recorded ซูเราะฮ์"
                } else {
                    "โหลดไม่ครบ ตรวจสอบอินเทอร์เน็ตแล้วกดอีกครั้ง (ที่โหลดแล้วไม่ต้องโหลดใหม่)"
                }
            )
        }
    }

    /** The Thai name of a part, for the buttons that switch it on and off. */
    fun label(part: TafsirPart): String = when (part) {
        TafsirPart.ARABIC -> "อาหรับ"
        TafsirPart.TRANSLATION -> "คำแปล"
        TafsirPart.TAFSIR -> "ตัฟซีร"
    }
}
