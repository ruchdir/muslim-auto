package com.ruchdir.muslimauto.home

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

data class SurahVerseItem(
    val verseNumber: Int,
    val verseKey: String,
    val arabic: String,
    val words: List<String>,
    val translationTh: String,
    val translationEn: String
)

data class KaraokeWordSegment(
    val wordIndex0: Int,
    val startMs: Int,
    val endMs: Int
)

data class KaraokeVerseTiming(
    val verseNumber: Int,
    val verseKey: String,
    val startMs: Int,
    val endMs: Int,
    val segments: List<KaraokeWordSegment>
)

data class QuranKaraokeData(
    val surahNumber: Int = 0,
    val reciterId: String = "",
    val qdcReciterId: Int = 0,
    val verses: List<SurahVerseItem> = emptyList(),
    val timingsByVerse: Map<Int, KaraokeVerseTiming> = emptyMap(),
    val hasExactTimings: Boolean = false,
    val hasExactWordSegments: Boolean = false,
    val isLoadingVerses: Boolean = false,
    val isLoadingTimings: Boolean = false
)

data class KaraokeSyncPointer(
    val activeVerseIndex: Int = 0,
    val activeWordIndex: Int = -1,
    val isExactWordSynced: Boolean = false,
    val isBismillahIntro: Boolean = false
)

private val ARABIC_LETTER = Regex("[\\u0621-\\u064A\\u066E-\\u06D3]")

/**
 * Splits Uthmani text into the words the reciter actually says, matching QDC word positions.
 * Pause marks, sajdah and rub-el-hizb signs are space-separated in the text but are not words,
 * so each one stays glued (non-breaking space) to its neighbouring word.
 */
internal fun splitQuranWords(arabic: String): List<String> {
    val words = mutableListOf<String>()
    var leadingMarks = ""
    for (token in arabic.split(Regex("\\s+")).filter { it.isNotBlank() }) {
        when {
            ARABIC_LETTER.containsMatchIn(token) -> {
                words.add(leadingMarks + token)
                leadingMarks = ""
            }
            words.isEmpty() -> leadingMarks += "$token\u00A0"
            else -> words[words.lastIndex] = words.last() + "\u00A0" + token
        }
    }
    return words
}

/**
 * Provides offline-first Surah Ayah verses + exact word-by-word millisecond karaoke timestamps
 * from Quran.com QDC audio_files API (cached on disk for offline playback).
 */
object QuranKaraokeSyncRepository {

    private const val CONNECT_TIMEOUT_MS = 9000
    private const val READ_TIMEOUT_MS = 18000

    private val _data = MutableStateFlow(QuranKaraokeData())
    val data: StateFlow<QuranKaraokeData> = _data.asStateFlow()

    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val memoryCache = mutableMapOf<String, Map<Int, KaraokeVerseTiming>>()
    private var activeLoadJob: Job? = null

    fun ensureLoaded(context: Context, surahNumber: Int, reciter: QuranReciter, forceRetry: Boolean = false) {
        val clamped = surahNumber.coerceIn(1, 114)
        val cur = _data.value
        if (!forceRetry &&
            cur.surahNumber == clamped &&
            cur.reciterId == reciter.id &&
            cur.verses.isNotEmpty() &&
            (cur.hasExactTimings || cur.isLoadingTimings)
        ) {
            return
        }

        val appContext = context.applicationContext
        val cacheKey = "${reciter.qdcReciterId}:$clamped"

        if (cur.surahNumber != clamped || cur.verses.isEmpty()) {
            _data.value = QuranKaraokeData(
                surahNumber = clamped,
                reciterId = reciter.id,
                qdcReciterId = reciter.qdcReciterId,
                verses = emptyList(),
                timingsByVerse = emptyMap(),
                hasExactTimings = false,
                hasExactWordSegments = false,
                isLoadingVerses = true,
                isLoadingTimings = true
            )
        }

        activeLoadJob?.cancel()
        activeLoadJob = ioScope.launch {
            var verses = QuranRepository.getSurahVersesOffline(appContext, clamped)
            if (verses.isEmpty()) {
                verses = fetchSurahVersesOnlineFallback(clamped)
            }
            val memTimings = synchronized(memoryCache) { memoryCache[cacheKey] }
            if (memTimings != null && memTimings.isNotEmpty()) {
                _data.value = QuranKaraokeData(
                    surahNumber = clamped,
                    reciterId = reciter.id,
                    qdcReciterId = reciter.qdcReciterId,
                    verses = verses,
                    timingsByVerse = memTimings,
                    hasExactTimings = true,
                    hasExactWordSegments = memTimings.values.any { it.segments.isNotEmpty() },
                    isLoadingVerses = false,
                    isLoadingTimings = false
                )
                return@launch
            }

            // Publish verses immediately (0ms offline UX) while timings load from disk or QDC API.
            _data.value = QuranKaraokeData(
                surahNumber = clamped,
                reciterId = reciter.id,
                qdcReciterId = reciter.qdcReciterId,
                verses = verses,
                timingsByVerse = emptyMap(),
                hasExactTimings = false,
                hasExactWordSegments = false,
                isLoadingVerses = false,
                isLoadingTimings = true
            )

            val diskTimings = loadTimingsFromDisk(appContext, reciter.qdcReciterId, clamped, verses)
            if (diskTimings.isNotEmpty()) {
                synchronized(memoryCache) { memoryCache[cacheKey] = diskTimings }
                if (_data.value.surahNumber == clamped && _data.value.reciterId == reciter.id) {
                    _data.value = _data.value.copy(
                        timingsByVerse = diskTimings,
                        hasExactTimings = true,
                        hasExactWordSegments = diskTimings.values.any { it.segments.isNotEmpty() },
                        isLoadingVerses = false,
                        isLoadingTimings = false
                    )
                }
                return@launch
            }

            val remoteJson = fetchQdcVerseTimingsJson(reciter.qdcReciterId, clamped)
            val parsed = if (remoteJson != null) {
                saveTimingsToDisk(appContext, reciter.qdcReciterId, clamped, remoteJson)
                parseTimingsArray(remoteJson, verses)
            } else {
                emptyMap()
            }

            if (parsed.isNotEmpty()) {
                synchronized(memoryCache) { memoryCache[cacheKey] = parsed }
            }
            if (_data.value.surahNumber == clamped && _data.value.reciterId == reciter.id) {
                _data.value = _data.value.copy(
                    timingsByVerse = parsed,
                    hasExactTimings = parsed.isNotEmpty(),
                    hasExactWordSegments = parsed.values.any { it.segments.isNotEmpty() },
                    isLoadingVerses = false,
                    isLoadingTimings = false
                )
            }
        }
    }

    /**
     * Resolves which Ayah and which Arabic word index (0-based) are currently being recited at [positionMs].
     * Uses exact QDC word segments when available, falling back smoothly to character-weighted interpolation.
     */
    fun resolvePointer(
        data: QuranKaraokeData,
        positionMs: Int,
        durationMs: Int
    ): KaraokeSyncPointer {
        val verses = data.verses
        if (verses.isEmpty()) return KaraokeSyncPointer()
        val pos = positionMs.coerceAtLeast(0)

        if (data.hasExactTimings && data.timingsByVerse.isNotEmpty()) {
            val orderedTimings = verses.mapNotNull { v -> data.timingsByVerse[v.verseNumber] }
            if (orderedTimings.isNotEmpty()) {
                val firstTiming = orderedTimings.first()
                if (pos < firstTiming.startMs && data.surahNumber != 1 && data.surahNumber != 9) {
                    return KaraokeSyncPointer(
                        activeVerseIndex = 0,
                        activeWordIndex = -1,
                        isExactWordSynced = data.hasExactWordSegments,
                        isBismillahIntro = true
                    )
                }

                var activeTiming = orderedTimings.first()
                for (t in orderedTimings) {
                    if (pos >= t.startMs && pos <= t.endMs) {
                        activeTiming = t
                        break
                    }
                    if (pos >= t.startMs) {
                        activeTiming = t
                    } else {
                        break
                    }
                }

                val verseIdx = verses.indexOfFirst { it.verseNumber == activeTiming.verseNumber }
                    .takeIf { it >= 0 } ?: 0
                val verse = verses[verseIdx]
                val wordCount = verse.words.size.coerceAtLeast(1)

                if (activeTiming.segments.isNotEmpty()) {
                    var matchedSeg: KaraokeWordSegment? = null
                    for (seg in activeTiming.segments) {
                        if (pos >= seg.startMs && pos <= seg.endMs) {
                            matchedSeg = seg
                            break
                        }
                        if (pos >= seg.startMs) {
                            matchedSeg = seg
                        }
                    }
                    val wordIdx = (matchedSeg?.wordIndex0 ?: 0).coerceIn(0, wordCount - 1)
                    return KaraokeSyncPointer(
                        activeVerseIndex = verseIdx,
                        activeWordIndex = wordIdx,
                        isExactWordSynced = true,
                        isBismillahIntro = false
                    )
                }

                // Exact verse timing, interpolated word progress weighted by word length
                val verseDur = (activeTiming.endMs - activeTiming.startMs).coerceAtLeast(1)
                val frac = ((pos - activeTiming.startMs).toFloat() / verseDur.toFloat()).coerceIn(0f, 0.999f)
                val wordIdx = interpolateWordByWeight(verse.words, frac)
                return KaraokeSyncPointer(
                    activeVerseIndex = verseIdx,
                    activeWordIndex = wordIdx,
                    isExactWordSynced = false,
                    isBismillahIntro = false
                )
            }
        }

        // Offline fallback before timings have been fetched: proportional interpolation across all verses
        val dur = durationMs.coerceAtLeast(1)
        val frac = (pos.toFloat() / dur.toFloat()).coerceIn(0f, 0.999f)
        val verseWeights = verses.map { v -> v.arabic.length.coerceAtLeast(8) }
        val totalWeight = verseWeights.sum().coerceAtLeast(1)
        val targetWeight = frac * totalWeight

        var acc = 0f
        for (i in verses.indices) {
            val w = verseWeights[i].toFloat()
            if (targetWeight <= acc + w || i == verses.lastIndex) {
                val localFrac = ((targetWeight - acc) / w.coerceAtLeast(1f)).coerceIn(0f, 0.999f)
                return KaraokeSyncPointer(
                    activeVerseIndex = i,
                    activeWordIndex = interpolateWordByWeight(verses[i].words, localFrac),
                    isExactWordSynced = false,
                    isBismillahIntro = false
                )
            }
            acc += w
        }
        return KaraokeSyncPointer()
    }

    /** Where [verse] starts in this reciter's recording of the Surah, or null if unknown. Blocks. */
    fun verseStartMs(context: Context, reciter: QuranReciter, surahNumber: Int, verse: Int): Int? =
        verseTimings(context, reciter.qdcReciterId, surahNumber)[verse]?.startMs

    /** The timings of every Ayah of a Surah: from memory, disk or the network. Blocks. */
    internal fun verseTimings(context: Context, qdcReciterId: Int, surahNumber: Int): Map<Int, KaraokeVerseTiming> {
        val appContext = context.applicationContext
        val cacheKey = "$qdcReciterId:$surahNumber"
        synchronized(memoryCache) { memoryCache[cacheKey] }?.let { return it }

        val verses = QuranRepository.getSurahVersesOffline(appContext, surahNumber)
        var timings = loadTimingsFromDisk(appContext, qdcReciterId, surahNumber, verses)
        if (timings.isEmpty()) {
            val remoteJson = fetchQdcVerseTimingsJson(qdcReciterId, surahNumber) ?: return emptyMap()
            saveTimingsToDisk(appContext, qdcReciterId, surahNumber, remoteJson)
            timings = parseTimingsArray(remoteJson, verses)
        }
        if (timings.isNotEmpty()) synchronized(memoryCache) { memoryCache[cacheKey] = timings }
        return timings
    }

    /**
     * The word being recited [fraction] of the way through a recording of one Ayah. The word
     * timings come from the Surah recording, so they are stretched to fit; without them longer
     * words are simply given more time.
     */
    internal fun wordAt(words: List<String>, timing: KaraokeVerseTiming?, fraction: Float): Int {
        if (timing == null || timing.segments.isEmpty()) return interpolateWordByWeight(words, fraction)
        val pos = timing.startMs + (fraction.coerceIn(0f, 1f) * (timing.endMs - timing.startMs)).toInt()
        val segment = timing.segments.lastOrNull { it.startMs <= pos } ?: timing.segments.first()
        return segment.wordIndex0.coerceIn(0, (words.size - 1).coerceAtLeast(0))
    }

    fun seekMsForVerse(data: QuranKaraokeData, verseNumber: Int, durationMs: Int): Int? {
        data.timingsByVerse[verseNumber]?.let { return it.startMs.coerceAtLeast(0) }
        val verses = data.verses
        if (verses.isEmpty() || durationMs <= 0) return null
        val targetIdx = verses.indexOfFirst { it.verseNumber == verseNumber }
        if (targetIdx < 0) return null
        val weights = verses.map { it.arabic.length.coerceAtLeast(8) }
        val total = weights.sum().coerceAtLeast(1)
        val before = weights.take(targetIdx).sum()
        return ((before.toDouble() / total.toDouble()) * durationMs).toInt().coerceAtLeast(0)
    }

    private fun interpolateWordByWeight(words: List<String>, fraction: Float): Int {
        if (words.isEmpty()) return -1
        val weights = words.map { it.length.coerceAtLeast(2) }
        val total = weights.sum().coerceAtLeast(1)
        val target = fraction.coerceIn(0f, 0.999f) * total
        var acc = 0f
        for (i in words.indices) {
            val w = weights[i].toFloat()
            if (target <= acc + w || i == words.lastIndex) return i
            acc += w
        }
        return words.lastIndex
    }

    private fun timingsCacheFile(appContext: Context, qdcReciterId: Int, surahNumber: Int): File {
        val dir = File(appContext.filesDir, "quran_karaoke_timings")
        if (!dir.exists()) dir.mkdirs()
        return File(dir, "r${qdcReciterId}_s${surahNumber}.json")
    }

    private fun loadTimingsFromDisk(
        appContext: Context,
        qdcReciterId: Int,
        surahNumber: Int,
        verses: List<SurahVerseItem>
    ): Map<Int, KaraokeVerseTiming> {
        val file = timingsCacheFile(appContext, qdcReciterId, surahNumber)
        if (!file.exists() || file.length() <= 2L) return emptyMap()
        return runCatching {
            val arr = JSONArray(file.readText(Charsets.UTF_8))
            parseTimingsArray(arr, verses)
        }.getOrDefault(emptyMap())
    }

    private fun saveTimingsToDisk(
        appContext: Context,
        qdcReciterId: Int,
        surahNumber: Int,
        arr: JSONArray
    ) {
        runCatching {
            timingsCacheFile(appContext, qdcReciterId, surahNumber)
                .writeText(arr.toString(), Charsets.UTF_8)
        }
    }

    private fun fetchQdcVerseTimingsJson(qdcReciterId: Int, surahNumber: Int): JSONArray? {
        return runCatching {
            val url = "https://api.qurancdn.com/api/qdc/audio/reciters/$qdcReciterId/audio_files?chapter=$surahNumber&segments=true"
            val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                requestMethod = "GET"
                setRequestProperty("User-Agent", "Muslim Auto/1.0")
            }
            try {
                if (conn.responseCode !in 200..299) return@runCatching null
                val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                val root = JSONObject(body)
                val fileObj = root.optJSONArray("audio_files")?.optJSONObject(0) ?: return@runCatching null
                fileObj.optJSONArray("verse_timings")
            } finally {
                conn.disconnect()
            }
        }.getOrNull()
    }

    private fun parseTimingsArray(
        arr: JSONArray,
        verses: List<SurahVerseItem>
    ): Map<Int, KaraokeVerseTiming> {
        val wordsCountByVerse = verses.associate { it.verseNumber to it.words.size.coerceAtLeast(1) }
        val result = LinkedHashMap<Int, KaraokeVerseTiming>(arr.length())
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val verseKey = obj.optString("verse_key")
            val verseNum = verseKey.substringAfter(":").toIntOrNull() ?: continue
            val fromMs = obj.optInt("timestamp_from", 0).coerceAtLeast(0)
            val toMs = obj.optInt("timestamp_to", fromMs).coerceAtLeast(fromMs)
            val maxWords = wordsCountByVerse[verseNum] ?: 1

            val segArr = obj.optJSONArray("segments")
            val parsedSegs = ArrayList<KaraokeWordSegment>()
            if (segArr != null) {
                for (j in 0 until segArr.length()) {
                    val seg = segArr.optJSONArray(j) ?: continue
                    val parsedSeg = when {
                        seg.length() >= 4 -> {
                            val wordPos1 = seg.optInt(0, -1)
                            val start = seg.optInt(2, -1)
                            val end = seg.optInt(3, -1)
                            if (wordPos1 > 0 && start >= 0 && end >= start) {
                                KaraokeWordSegment((wordPos1 - 1).coerceIn(0, maxWords - 1), start, end)
                            } else null
                        }
                        seg.length() == 3 -> {
                            val wordPos1 = seg.optInt(0, -1)
                            val start = seg.optInt(1, -1)
                            val end = seg.optInt(2, -1)
                            if (wordPos1 > 0 && start >= 0 && end >= start) {
                                KaraokeWordSegment((wordPos1 - 1).coerceIn(0, maxWords - 1), start, end)
                            } else null
                        }
                        else -> null
                    }
                    if (parsedSeg != null) {
                        parsedSegs.add(parsedSeg)
                    }
                }
            }
            parsedSegs.sortBy { it.startMs }
            result[verseNum] = KaraokeVerseTiming(
                verseNumber = verseNum,
                verseKey = verseKey,
                startMs = fromMs,
                endMs = toMs,
                segments = parsedSegs
            )
        }
        return result
    }

    private fun fetchSurahVersesOnlineFallback(surahNumber: Int): List<SurahVerseItem> {
        return runCatching {
            val url = "https://api.quran.com/api/v4/verses/by_chapter/$surahNumber?language=th&translations=230,131&fields=text_uthmani&per_page=300"
            val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                requestMethod = "GET"
                setRequestProperty("User-Agent", "Muslim Auto/1.0")
            }
            try {
                if (conn.responseCode !in 200..299) return@runCatching emptyList()
                val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                val root = JSONObject(body)
                val versesArr = root.optJSONArray("verses") ?: return@runCatching emptyList()
                val cleanHtml = Regex("<[^>]+>")
                val result = ArrayList<SurahVerseItem>(versesArr.length())
                for (i in 0 until versesArr.length()) {
                    val v = versesArr.optJSONObject(i) ?: continue
                    val vKey = v.optString("verse_key")
                    val vNum = v.optInt("verse_number", vKey.substringAfter(":").toIntOrNull() ?: (i + 1))
                    val arabic = v.optString("text_uthmani").trim()
                    if (arabic.isBlank()) continue
                    var th = ""
                    var en = ""
                    val trArr = v.optJSONArray("translations")
                    if (trArr != null) {
                        for (t in 0 until trArr.length()) {
                            val tr = trArr.optJSONObject(t) ?: continue
                            val rid = tr.optInt("resource_id", -1)
                            val txt = tr.optString("text").replace(cleanHtml, "").trim()
                            if (rid == 230) th = txt else if (rid == 131) en = txt
                        }
                    }
                    result.add(
                        SurahVerseItem(
                            verseNumber = vNum,
                            verseKey = vKey.ifBlank { "$surahNumber:$vNum" },
                            arabic = arabic,
                            words = splitQuranWords(arabic),
                            translationTh = th.ifBlank { en },
                            translationEn = en.ifBlank { th }
                        )
                    )
                }
                result.sortedBy { it.verseNumber }
            } finally {
                conn.disconnect()
            }
        }.getOrDefault(emptyList())
    }
}
