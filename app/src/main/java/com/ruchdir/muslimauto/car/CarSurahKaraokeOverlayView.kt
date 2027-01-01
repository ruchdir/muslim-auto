package com.ruchdir.muslimauto.car

import com.ruchdir.muslimauto.home.SurahVerseItem
import com.ruchdir.muslimauto.home.QuranSurahInfo
import com.ruchdir.muslimauto.home.QuranRepository
import android.content.Context
import androidx.core.content.ContextCompat
import android.widget.ImageView
import android.widget.ImageButton
import android.content.res.ColorStateList
import android.graphics.Typeface
import android.text.Spannable
import android.text.SpannableStringBuilder
import android.text.TextUtils
import android.text.style.ForegroundColorSpan
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.TextView
import androidx.core.content.res.ResourcesCompat
import com.ruchdir.muslimauto.R
import com.ruchdir.muslimauto.home.TafsirRepository
import com.ruchdir.muslimauto.home.KaraokeSyncPointer
import com.ruchdir.muslimauto.home.QuranKaraokeData
import com.ruchdir.muslimauto.home.QuranKaraokeSyncRepository
import com.ruchdir.muslimauto.home.QuranSurahUiState
import java.util.Locale

private const val PREFS_NAME = "muslimauto_karaoke"
private const val KEY_SYNC_DELAY_MS = "car_highlight_delay_ms"
private const val SYNC_STEP_MS = 200
private const val MAX_SYNC_LATE_MS = 3000
private const val MAX_SYNC_EARLY_MS = 2000
private const val MIN_ARABIC_SP = 38f
private const val MAX_ARABIC_SP = 120f
private const val MIN_TRANSLATION_SP = 20f
private const val MAX_TRANSLATION_SP = 44f

/**
 * Pure Android View fullscreen Ayah + word-by-word karaoke overlay for Android Auto Presentation.
 * Default playback stays audio-only; user taps Fullscreen to show this view.
 */
class CarSurahKaraokeOverlayView(
    context: Context,
    private val onPrevAyah: () -> Unit,
    private val onTogglePauseResume: () -> Unit,
    private val onNextAyah: () -> Unit,
    private val onOpenTafsir: (Int, Int) -> Unit = { _, _ -> }
) : FrameLayout(context) {

    private val surahTitleText: TextView
    private val subtitleText: TextView
    private val ayahScroll: AyahFitScrollView
    private val arabicKaraokeText: TextView
    private val translationText: TextView
    private val nextPreviewText: TextView
    private val timeText: TextView
    private val progressBar: ProgressBar
    private val prevAyahBtn: ImageButton
    private val playPauseBtn: ImageButton
    private val ring: CarAyahRingView
    private val nextAyahBtn: ImageButton
    private val hifzLoopBtn: TextView
    private val tafsirBtn: TextView
    private var shownAyah: Pair<Int, Int>? = null
    private lateinit var heartBtn: ImageButton
    private var shownVerseItem: SurahVerseItem? = null
    private var shownSurahInfo: QuranSurahInfo? = null
    private var favorites: Set<String> = emptySet()
    private val rootCol: LinearLayout
    private val topBar: LinearLayout
    private val btnRow: LinearLayout
    /** The words: title, ayah and progress. */
    private val mainCol: LinearLayout
    /** On a wide screen, the ring and keys beside the words. */
    private val sideCol: LinearLayout
    private var mirrored = false
    private var compact: Boolean? = null
    private var shownPaused: Boolean? = null
    private val titleFont: Typeface = context.carFont(R.font.taviraj_light)
    private val boldFont: Typeface = runCatching {
        ResourcesCompat.getFont(context, R.font.ibm_plex_sans_thai_semibold)
    }.getOrNull() ?: Typeface.DEFAULT_BOLD

    private val amiriTypeface: Typeface? = runCatching {
        ResourcesCompat.getFont(context, R.font.amiri_quran_regular)
    }.getOrNull()

    private var lastRenderedVerseIndex = -1
    private var lastRenderedWordIndex = -2
    private var lastRenderedSurah = -1
    private var lastRenderedThai = true

    /** How far the highlight trails the player clock; car head units play audio a little late. */
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private var syncDelayMs = prefs.getInt(KEY_SYNC_DELAY_MS, 0)
    private val syncSlowerBtn: TextView
    private val syncFasterBtn: TextView
    private val syncDelayText: TextView
    private var lastBind: Triple<QuranSurahUiState, QuranKaraokeData, Boolean>? = null
    private var drawnLooping: Boolean? = null

    init {
        isClickable = true
        isFocusable = true
        setBackgroundColor(CarPalette.BACKGROUND)
        layoutParams = LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT
        )

        rootCol = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }

        // Header: which ayah, the recitation loop and close.
        topBar = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        surahTitleText = singleLine(CarPalette.TEXT).apply { typeface = titleFont }
        // The line starts with the Arabic name, which would otherwise flip it right-to-left.
        subtitleText = singleLine(CarPalette.MUTED).apply { textDirection = View.TEXT_DIRECTION_LTR }
        val titleCol = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            addView(surahTitleText)
            addView(subtitleText)
        }
        hifzLoopBtn = makePillButton("ซ้ำอายะฮ์: ปิด") {
            com.ruchdir.muslimauto.home.QuranSurahRepository.cycleHifzLoopMode()
        }
        tafsirBtn = makePillButton("ตัฟซีร") {
            shownAyah?.let { (surah, ayah) -> onOpenTafsir(surah, ayah) }
        }.apply { visibility = View.GONE }
        heartBtn = roundButton(R.drawable.ic_car_heart_outline, "Favourite ayah", CarPalette.KEY) {
            val surah = shownSurahInfo
            val verse = shownVerseItem
            if (surah != null && verse != null) {
                QuranRepository.toggleFavorite(context, surah, verse)
                favorites = QuranRepository.favoriteKeys(context)
                showHeart()
            }
        }.apply { visibility = View.GONE }
        topBar.addView(titleCol)
        topBar.addView(heartBtn)
        topBar.addView(tafsirBtn)
        topBar.addView(hifzLoopBtn)

        ayahScroll = AyahFitScrollView(context).apply {
            isFillViewport = true
            isVerticalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_NEVER
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
        }

        val scrollInner = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }

        arabicKaraokeText = TextView(context).apply {
            setTextColor(CarPalette.TEXT)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, MIN_ARABIC_SP)
            setLineSpacing(0f, 1.1f)
            layoutDirection = View.LAYOUT_DIRECTION_LTR
            textAlignment = View.TEXT_ALIGNMENT_GRAVITY
            gravity = Gravity.CENTER_HORIZONTAL
            textDirection = View.TEXT_DIRECTION_RTL
            amiriTypeface?.let { typeface = it }
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }

        translationText = TextView(context).apply {
            setTextColor(CarPalette.ITEM)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, MIN_TRANSLATION_SP)
            setLineSpacing(carDp(3).toFloat(), 1.15f)
            gravity = Gravity.CENTER_HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = carDp(12)
            }
        }

        scrollInner.addView(arabicKaraokeText)
        scrollInner.addView(translationText)
        ayahScroll.addView(scrollInner)

        nextPreviewText = singleLine(CarPalette.PASSED).apply {
            layoutDirection = View.LAYOUT_DIRECTION_LTR
            textAlignment = View.TEXT_ALIGNMENT_GRAVITY
            gravity = Gravity.CENTER_HORIZONTAL
            textDirection = View.TEXT_DIRECTION_RTL
            amiriTypeface?.let { typeface = it }
        }

        // Highlight timing, progress and clock share one quiet row.
        val progressRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        syncSlowerBtn = makePillButton("ช้าลง") { changeSyncDelay(SYNC_STEP_MS) }
        syncDelayText = singleLine(CarPalette.MUTED).apply { setPadding(carDp(8), 0, carDp(8), 0) }
        syncFasterBtn = makePillButton("เร็วขึ้น") { changeSyncDelay(-SYNC_STEP_MS) }
        progressBar = ProgressBar(context, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 1000
            progressTintList = ColorStateList.valueOf(CarPalette.HIGHLIGHT)
            progressBackgroundTintList = ColorStateList.valueOf(CarPalette.OUTLINE)
            layoutParams = LinearLayout.LayoutParams(0, carDp(6), 1f).apply {
                marginStart = carDp(16)
                marginEnd = carDp(12)
            }
        }
        timeText = singleLine(CarPalette.MUTED).apply { typeface = Typeface.MONOSPACE }
        progressRow.addView(syncSlowerBtn)
        progressRow.addView(syncDelayText)
        progressRow.addView(syncFasterBtn)
        progressRow.addView(progressBar)
        progressRow.addView(timeText)

        // Transport, centred.
        btnRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }
        prevAyahBtn = roundButton(R.drawable.ic_car_prev, "Previous ayah", CarPalette.KEY) {
            onPrevAyah()
        }
        playPauseBtn = roundButton(R.drawable.ic_car_pause, "Pause", CarPalette.HIGHLIGHT) {
            onTogglePauseResume()
        }.apply { setColorFilter(CarPalette.ON_HIGHLIGHT) }
        ring = CarAyahRingView(context, playPauseBtn)
        nextAyahBtn = roundButton(R.drawable.ic_car_skip_next, "Next ayah", CarPalette.KEY) {
            onNextAyah()
        }

        mainCol = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            addView(topBar)
            addView(ayahScroll)
            addView(nextPreviewText)
            addView(progressRow)
        }
        sideCol = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
        }
        addView(rootCol)
        setCompact(false)
    }

    /** Keeps the keys on the side of the menu, nearer the driver. */
    fun setMirrored(value: Boolean) {
        if (mirrored == value) return
        mirrored = value
        compact?.let { arrange(it) }
    }

    /**
     * Beside the words when the screen is wide, and in one row under them when it is not. Previous
     * stays left of next either way.
     */
    private fun arrange(small: Boolean) {
        listOf(prevAyahBtn, ring, nextAyahBtn, btnRow, mainCol, sideCol).forEach {
            (it.parent as? ViewGroup)?.removeView(it)
        }
        val ringSize = carDp(if (small) 96 else 320)
        val key = carDp(if (small) 66 else 96)
        val keyPad = carDp(if (small) 18 else 28)
        listOf(prevAyahBtn, nextAyahBtn).forEach { button ->
            button.setPadding(keyPad, keyPad, keyPad, keyPad)
            button.layoutParams = LinearLayout.LayoutParams(key, key)
        }
        val playPad = carDp(if (small) 16 else 72)
        playPauseBtn.setPadding(playPad, playPad, playPad, playPad)

        btnRow.addView(prevAyahBtn)
        if (small) {
            ring.layoutParams = LinearLayout.LayoutParams(ringSize, ringSize).apply {
                marginStart = carDp(20)
                marginEnd = carDp(20)
            }
            btnRow.addView(ring)
            btnRow.addView(nextAyahBtn)
            mainCol.addView(btnRow)
            btnRow.layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = carDp(4) }
            rootCol.orientation = LinearLayout.VERTICAL
            mainCol.layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
            rootCol.addView(mainCol)
        } else {
            (nextAyahBtn.layoutParams as LinearLayout.LayoutParams).marginStart = carDp(96)
            btnRow.addView(nextAyahBtn)
            // The ring gives up height before the keys under it do.
            ring.layoutParams = LinearLayout.LayoutParams(ringSize, 0, 1f)
            sideCol.addView(ring)
            sideCol.addView(btnRow)
            btnRow.layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = carDp(16) }
            rootCol.orientation = LinearLayout.HORIZONTAL
            sideCol.layoutParams = LinearLayout.LayoutParams(ringSize, ViewGroup.LayoutParams.MATCH_PARENT).apply {
                if (mirrored) marginEnd = carDp(40) else marginStart = carDp(40)
            }
            mainCol.layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f)
            // The keys are on the menu's side: right unless the menu was moved.
            (if (mirrored) listOf(sideCol, mainCol) else listOf(mainCol, sideCol)).forEach { rootCol.addView(it) }
        }
        val across = when {
            small -> Gravity.CENTER_HORIZONTAL
            else -> Gravity.RIGHT
        }
        arabicKaraokeText.gravity = across
        translationText.gravity = across
        nextPreviewText.gravity = across
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val width = MeasureSpec.getSize(widthMeasureSpec)
        val height = MeasureSpec.getSize(heightMeasureSpec)
        setCompact(width in 1 until carDp(960) || height in 1 until carDp(520))
        super.onMeasure(widthMeasureSpec, heightMeasureSpec)
    }

    private fun setCompact(value: Boolean) {
        if (compact == value) return
        compact = value
        val side = carDp(if (value) 14 else 40)
        rootCol.setPadding(side, carDp(if (value) 10 else 22), side, carDp(if (value) 8 else 20))

        surahTitleText.setTextSize(TypedValue.COMPLEX_UNIT_DIP, if (value) 18f else 30f)
        subtitleText.setTextSize(TypedValue.COMPLEX_UNIT_DIP, if (value) 16f else 18f)
        nextPreviewText.setTextSize(TypedValue.COMPLEX_UNIT_DIP, if (value) 18f else 24f)
        nextPreviewText.layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { bottomMargin = carDp(if (value) 4 else 10) }

        val round = carDp(if (value) 56 else 72)
        val heartPad = carDp(if (value) 15 else 20)
        heartBtn.setPadding(heartPad, heartPad, heartPad, heartPad)
        heartBtn.layoutParams = LinearLayout.LayoutParams(round, round).apply { marginEnd = carDp(8) }
        tafsirBtn.setTextSize(TypedValue.COMPLEX_UNIT_DIP, if (value) 16f else 18f)
        tafsirBtn.layoutParams =
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, round).apply { marginEnd = carDp(8) }
        hifzLoopBtn.setTextSize(TypedValue.COMPLEX_UNIT_DIP, if (value) 16f else 18f)
        hifzLoopBtn.layoutParams =
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, round)

        listOf(syncSlowerBtn, syncFasterBtn).forEach { button ->
            button.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 16f)
            button.layoutParams =
                LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, carDp(56))
        }
        syncDelayText.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 16f)
        timeText.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 16f)

        arrange(value)
        shownPaused = null
        lastBind?.let { (state, _, isThai) -> bindPlayButton(state.isPaused, isThai) }
    }

    private fun bindPlayButton(paused: Boolean, isThai: Boolean) {
        val label = if (paused) {
            if (isThai) "เล่นต่อ" else "Resume"
        } else {
            if (isThai) "หยุด" else "Pause"
        }
        if (shownPaused == paused && playPauseBtn.contentDescription == label) return
        shownPaused = paused
        playPauseBtn.setImageResource(if (paused) R.drawable.ic_car_play else R.drawable.ic_car_pause)
        playPauseBtn.setColorFilter(CarPalette.ON_HIGHLIGHT)
        playPauseBtn.contentDescription = label
    }

    fun bind(
        surahState: QuranSurahUiState,
        karaokeData: QuranKaraokeData,
        isThai: Boolean
    ) {
        val playingNum = surahState.playingSurahNumber ?: return
        lastBind = Triple(surahState, karaokeData, isThai)
        syncSlowerBtn.showText(if (isThai) "ช้าลง" else "Later")
        syncFasterBtn.showText(if (isThai) "เร็วขึ้น" else "Sooner")
        val delayLabel = String.format(Locale.US, "%+.1f", syncDelayMs / 1000f)
        syncDelayText.showText(if (isThai) "ไฮไลต์ $delayLabel วิ" else "Highlight $delayLabel s")
        val surahInfo = surahState.surahs.firstOrNull { it.number == playingNum }
        val reciter = surahState.playingReciter ?: surahState.activeReciter
        val pointer: KaraokeSyncPointer = QuranKaraokeSyncRepository.resolvePointer(
            data = karaokeData,
            positionMs = surahState.positionMs - syncDelayMs,
            durationMs = surahState.durationMs
        )

        val surahLabel = if (surahInfo != null) {
            "${surahInfo.number} · ${surahInfo.nameSimple}"
        } else {
            "Surah $playingNum"
        }
        val reciterLabel = if (isThai) reciter.nameTh else reciter.nameEn
        // Only worth saying when the highlighting is not ready.
        val syncLabel = when {
            karaokeData.isLoadingTimings -> if (isThai) "กำลังซิงค์..." else "Syncing..."
            !karaokeData.hasExactTimings && !pointer.isExactWordSynced ->
                if (isThai) "ออฟไลน์" else "Offline"
            else -> null
        }
        subtitleText.showText(listOfNotNull(surahInfo?.nameArabic, reciterLabel, syncLabel).joinToString(" · "))

        val shownVerse = karaokeData.verses.getOrNull(pointer.activeVerseIndex)
        shownAyah = shownVerse?.let { playingNum to it.verseNumber }
        if (shownVerse?.verseKey != shownVerseItem?.verseKey) {
            favorites = QuranRepository.favoriteKeys(context)
        }
        shownVerseItem = shownVerse
        shownSurahInfo = surahInfo
        ring.bind(shownVerse?.verseNumber ?: 0, surahInfo?.versesCount ?: karaokeData.verses.size)
        showHeart()
        tafsirBtn.text = if (isThai) "ตัฟซีร" else "Tafsir"
        tafsirBtn.visibility =
            if (shownAyah != null && TafsirRepository.hasSurah(context, playingNum)) View.VISIBLE else View.GONE
        surahTitleText.text = when {
            shownVerse != null -> surahLabel + "  " + (if (isThai) "อายะฮ์" else "Ayah") +
                " ${shownVerse.verseNumber} / ${surahInfo?.versesCount ?: karaokeData.verses.size}"
            karaokeData.verses.isEmpty() ->
                "$surahLabel  " + if (isThai) "กำลังโหลดอายะฮ์..." else "Loading ayahs..."
            else -> surahLabel
        }

        val looping = surahState.hifzLoopMode != com.ruchdir.muslimauto.home.HifzLoopMode.OFF
        hifzLoopBtn.text = when (surahState.hifzLoopMode) {
            com.ruchdir.muslimauto.home.HifzLoopMode.OFF -> if (isThai) "ซ้ำอายะฮ์: ปิด" else "Loop: Off"
            com.ruchdir.muslimauto.home.HifzLoopMode.LOOP_3X -> {
                val rep = (surahState.hifzRepeatDone + 1).coerceIn(1, 3)
                if (isThai) "ท่องจำ 3× ($rep/3)" else "Hifz 3× ($rep/3)"
            }
            com.ruchdir.muslimauto.home.HifzLoopMode.LOOP_INFINITE ->
                if (isThai) "ซ้ำอายะฮ์นี้ ∞" else "Loop Ayah ∞"
        }
        if (looping != drawnLooping) {
            drawnLooping = looping
            hifzLoopBtn.setTextColor(if (looping) CarPalette.ON_HIGHLIGHT else CarPalette.TEXT)
            hifzLoopBtn.background =
                roundedFill(if (looping) CarPalette.HIGHLIGHT else CarPalette.KEY, CarPage.CORNER)
        }

        bindPlayButton(surahState.isPaused, isThai)

        val durMs = surahState.durationMs.coerceAtLeast(0)
        val posMs = surahState.positionMs.coerceAtLeast(0)
        progressBar.progress = if (durMs > 0) ((posMs.toLong() * 1000L) / durMs).toInt().coerceIn(0, 1000) else 0
        timeText.text = "${formatTime(posMs)} / ${if (durMs > 0) formatTime(durMs) else "--:--"}"

        if (karaokeData.verses.isEmpty()) {
            arabicKaraokeText.text = ""
            translationText.text = ""
            nextPreviewText.visibility = View.GONE
            // Cleared, so the same Ayah and word must be drawn again when the verses return.
            lastRenderedVerseIndex = -1
            return
        }

        val activeVerse = karaokeData.verses.getOrNull(pointer.activeVerseIndex) ?: karaokeData.verses.first()

        if (pointer.isBismillahIntro) {
            arabicKaraokeText.text = "بِسْمِ ٱللَّهِ ٱلرَّحْمَـٰنِ ٱلرَّحِيمِ"
            translationText.text = if (isThai) {
                "ด้วยพระนามของอัลลอฮ์ ผู้ทรงกรุณาปรานี ผู้ทรงเมตตาเสมอ"
            } else {
                "In the name of Allah, the Entirely Merciful, the Especially Merciful."
            }
            nextPreviewText.visibility = View.VISIBLE
            nextPreviewText.text = activeVerse.arabic
            lastRenderedVerseIndex = -1
            return
        }

        val verseChanged = playingNum != lastRenderedSurah ||
            pointer.activeVerseIndex != lastRenderedVerseIndex ||
            isThai != lastRenderedThai
        val wordChanged = verseChanged || pointer.activeWordIndex != lastRenderedWordIndex
        if (!wordChanged) return

        lastRenderedSurah = playingNum
        lastRenderedThai = isThai
        lastRenderedVerseIndex = pointer.activeVerseIndex
        lastRenderedWordIndex = pointer.activeWordIndex

        // Build word-by-word karaoke Spannable
        val sb = SpannableStringBuilder()
        var activeWordStart = 0
        activeVerse.words.forEachIndexed { idx, word ->
            if (idx > 0) sb.append(" ")
            val start = sb.length
            if (idx == pointer.activeWordIndex) {
                activeWordStart = start
                sb.append(word)
                val end = sb.length
                sb.setSpan(
                    ForegroundColorSpan(CarPalette.GOLD_CURRENT),
                    start,
                    end,
                    Spannable.SPAN_EXCLUSIVE_EXCLUSIVE
                )
            } else {
                sb.append(word)
            }
        }
        sb.append("  ﴿${toArabicIndic(activeVerse.verseNumber)}﴾")
        arabicKaraokeText.text = sb

        translationText.text = if (isThai) {
            activeVerse.translationTh.ifBlank { activeVerse.translationEn }
        } else {
            activeVerse.translationEn.ifBlank { activeVerse.translationTh }
        }

        val nextVerse = karaokeData.verses.getOrNull(pointer.activeVerseIndex + 1)
        if (nextVerse != null) {
            nextPreviewText.visibility = View.VISIBLE
            nextPreviewText.text = "${nextVerse.arabic}  ﴿${toArabicIndic(nextVerse.verseNumber)}﴾"
        } else {
            nextPreviewText.visibility = View.GONE
        }

        if (verseChanged) {
            ayahScroll.scrollTo(0, 0)
        }
        ayahScroll.follow(activeWordStart)
    }

    private fun showHeart() {
        val verse = shownVerseItem
        heartBtn.visibility = if (verse != null && shownSurahInfo != null) View.VISIBLE else View.GONE
        val liked = verse != null && verse.verseKey in favorites
        heartBtn.setImageResource(if (liked) R.drawable.ic_car_heart_filled else R.drawable.ic_car_heart_outline)
        heartBtn.setColorFilter(if (liked) CarPalette.BACK else CarPalette.TEXT)
    }

    private fun changeSyncDelay(deltaMs: Int) {
        syncDelayMs = (syncDelayMs + deltaMs).coerceIn(-MAX_SYNC_EARLY_MS, MAX_SYNC_LATE_MS)
        prefs.edit().putInt(KEY_SYNC_DELAY_MS, syncDelayMs).apply()
        // Re-render right away, also while paused.
        lastBind?.let { (state, data, isThai) -> bind(state, data, isThai) }
    }

    /** Picks the largest Arabic + translation size at which the whole ayah fits the stage. */
    private inner class AyahFitScrollView(context: Context) : ScrollView(context) {
        private var fittedFor: List<Any>? = null
        private var followOffset = 0

        /** Long ayahs do not fit even at the smallest size: keep the recited line on screen. */
        fun follow(charOffset: Int) {
            followOffset = charOffset
            requestLayout()
        }

        override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
            super.onLayout(changed, l, t, r, b)
            val layout = arabicKaraokeText.layout ?: return
            val line = layout.getLineForOffset(followOffset.coerceIn(0, layout.text.length))
            val target = (arabicKaraokeText.top + layout.getLineTop(line) - height / 3).coerceAtLeast(0)
            val maxScroll = ((getChildAt(0)?.height ?: 0) - height).coerceAtLeast(0)
            val y = target.coerceAtMost(maxScroll)
            if (isAttachedToWindow) smoothScrollTo(0, y) else scrollTo(0, y)
        }

        override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
            val width = MeasureSpec.getSize(widthMeasureSpec) - paddingLeft - paddingRight
            val height = MeasureSpec.getSize(heightMeasureSpec) - paddingTop - paddingBottom
            val content = getChildAt(0)
            val key = listOf(width, height, arabicKaraokeText.text.toString(), translationText.text.toString())
            if (content != null && width > 0 && height > 0 && key != fittedFor) {
                var low = MIN_ARABIC_SP.toInt()
                var high = MAX_ARABIC_SP.toInt()
                while (low < high) {
                    val mid = (low + high + 1) / 2
                    if (contentHeight(content, width, mid.toFloat()) <= height) low = mid else high = mid - 1
                }
                contentHeight(content, width, low.toFloat())
                fittedFor = key
            }
            super.onMeasure(widthMeasureSpec, heightMeasureSpec)
        }

        private fun contentHeight(content: View, width: Int, arabicSp: Float): Int {
            arabicKaraokeText.setTextSize(TypedValue.COMPLEX_UNIT_SP, arabicSp)
            translationText.setTextSize(
                TypedValue.COMPLEX_UNIT_SP,
                (arabicSp * 0.36f).coerceIn(MIN_TRANSLATION_SP, MAX_TRANSLATION_SP)
            )
            content.measure(
                MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED)
            )
            return content.measuredHeight
        }
    }

    private fun singleLine(color: Int): TextView = TextView(context).apply {
        setTextColor(color)
        maxLines = 1
        ellipsize = TextUtils.TruncateAt.END
    }

    private fun makePillButton(label: String, onClick: () -> Unit): TextView {
        return TextView(context).apply {
            text = label
            setTextColor(CarPalette.TEXT)
            typeface = boldFont
            gravity = Gravity.CENTER
            maxLines = 1
            setPadding(carDp(16), 0, carDp(16), 0)
            background = roundedFill(CarPalette.KEY, CarPage.CORNER)
            isClickable = true
            setOnClickListener { onClick() }
        }
    }

    private fun roundButton(iconRes: Int, label: String, fill: Int, onClick: () -> Unit) =
        ImageButton(context).apply {
            setImageDrawable(ContextCompat.getDrawable(context, iconRes)?.mutate())
            scaleType = ImageView.ScaleType.FIT_CENTER
            contentDescription = label
            setColorFilter(CarPalette.TEXT)
            background = ovalFill(fill)
            setOnClickListener { onClick() }
        }

    private fun formatTime(ms: Int): String {
        val sec = (ms / 1000).coerceAtLeast(0)
        return String.format(Locale.US, "%02d:%02d", sec / 60, sec % 60)
    }

    private fun toArabicIndic(num: Int): String {
        val digits = charArrayOf('٠', '١', '٢', '٣', '٤', '٥', '٦', '٧', '٨', '٩')
        return num.toString().map { ch ->
            if (ch in '0'..'9') digits[ch - '0'] else ch
        }.joinToString("")
    }
}
