package com.ruchdir.muslimauto.ui

import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.selection.toggleable
import com.ruchdir.muslimauto.home.TafsirPassage
import com.ruchdir.muslimauto.home.TafsirPart
import com.ruchdir.muslimauto.home.TafsirAudioStore
import androidx.compose.material.icons.rounded.Tune
import com.ruchdir.muslimauto.home.QuranWordItem
import com.ruchdir.muslimauto.home.QuranRepository
import androidx.compose.runtime.produceState
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import com.ruchdir.muslimauto.home.TafsirRepository
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ruchdir.muslimauto.home.QuranKaraokeSyncRepository
import com.ruchdir.muslimauto.home.QuranSurahRepository
import com.ruchdir.muslimauto.home.QuranSurahUiState
import com.ruchdir.muslimauto.home.SurahVerseItem
import com.ruchdir.muslimauto.ui.theme.AmiriFontFamily
import com.ruchdir.muslimauto.ui.theme.MuslimAutoColors
import java.util.Locale

private val ARABIC_INDIC_DIGITS = charArrayOf('٠', '١', '٢', '٣', '٤', '٥', '٦', '٧', '٨', '٩')

private fun toArabicDigits(num: Int): String {
    return num.toString().map { ch ->
        if (ch in '0'..'9') ARABIC_INDIC_DIGITS[ch - '0'] else ch
    }.joinToString("")
}

private fun formatKaraokeMs(ms: Int): String {
    val totalSec = (ms / 1000).coerceAtLeast(0)
    return String.format(Locale.US, "%02d:%02d", totalSec / 60, totalSec % 60)
}

/**
 * Fullscreen Ayah & Word-by-Word Karaoke Highlighting Dialog for 114 Surahs on Phone.
 * Opened explicitly via the Fullscreen button (default playback stays audio-only).
 */
private val GOLD_CURRENT = Color(0xFFF2C75C)
private val TEXT_AYAH = Color(0xFFD6D6DB)

@Composable
fun QuranSurahKaraokeDialog(
    surahState: QuranSurahUiState,
    isThai: Boolean,
    /** A Surah opened to be read, whether or not it is the one being recited. */
    browseSurah: Int? = null,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val karaokeData by QuranKaraokeSyncRepository.data.collectAsStateWithLifecycle()
    val playingSurahNum = browseSurah ?: surahState.playingSurahNumber ?: return
    // Following the voice only makes sense while this Surah is the one being recited.
    val live = surahState.playingSurahNumber == playingSurahNum
    val playingSurah = remember(playingSurahNum, surahState.surahs) {
        surahState.surahs.firstOrNull { it.number == playingSurahNum }
    }
    val activeReciter = surahState.playingReciter ?: surahState.activeReciter

    DisposableEffect(Unit) {
        QuranSurahRepository.setKaraokePrecisionMode(true)
        onDispose {
            QuranSurahRepository.setKaraokePrecisionMode(false)
        }
    }

    LaunchedEffect(playingSurahNum, activeReciter.id) {
        QuranKaraokeSyncRepository.ensureLoaded(context, playingSurahNum, activeReciter)
    }

    val pointer = remember(karaokeData, surahState.positionMs, surahState.durationMs, live) {
        QuranKaraokeSyncRepository.resolvePointer(
            data = karaokeData,
            positionMs = if (live) surahState.positionMs else 0,
            durationMs = if (live) surahState.durationMs else 0
        )
    }

    var view by remember { mutableStateOf(ReaderView.load(context)) }
    var menuOpen by remember { mutableStateOf(false) }
    var audioMenu by remember { mutableStateOf(false) }
    fun change(next: ReaderView) {
        view = next
        next.save(context)
    }
    LaunchedEffect(Unit) { TafsirRepository.initialize(context) }
    // Asked for from a Tafsir button: show it.
    LaunchedEffect(browseSurah) { if (browseSurah != null && !view.tafsir) change(view.copy(tafsir = true)) }
    val tafsirState by TafsirRepository.state.collectAsStateWithLifecycle()
    val tafsirAudio by TafsirAudioStore.state.collectAsStateWithLifecycle()
    val tafsirSurah = tafsirState.surahs.firstOrNull { it.number == playingSurahNum }
    // The paragraph of the commentary being read aloud, if it is this Surah's.
    val spoken = tafsirState.step?.takeIf {
        tafsirState.playing && tafsirState.surah?.number == playingSurahNum && it.part == TafsirPart.TAFSIR
    }
    // Read once: the rows index into the same list the items were built from, even while the next
    // Surah is arriving.
    val verses = karaokeData.verses
    val items = remember(verses, view.tafsir, tafsirSurah) {
        buildList {
            verses.forEachIndexed { index, verse ->
                add(PageItem.Verse(index))
                if (!view.tafsir) return@forEachIndexed
                val passage = tafsirSurah?.passages?.firstOrNull { it.to == verse.verseNumber }
                    ?: return@forEachIndexed
                passage.text.split('\n').map { it.trim() }.filter { it.isNotEmpty() }
                    .forEachIndexed { paragraph, text -> add(PageItem.Commentary(passage, paragraph, text)) }
            }
        }
    }
    fun listenToTafsir(passage: TafsirPassage) {
        if (spoken?.from == passage.from) {
            TafsirRepository.togglePlay(context)
            return
        }
        if (TafsirRepository.state.value.playing) TafsirRepository.togglePlay(context)
        TafsirRepository.openSurah(context, playingSurahNum, passage.from)
        TafsirRepository.togglePlay(context)
    }
    fun playFrom(verse: SurahVerseItem) {
        if (!live) {
            QuranSurahRepository.playFromAyah(context, playingSurahNum, verse.verseNumber)
            return
        }
        QuranKaraokeSyncRepository.seekMsForVerse(karaokeData, verse.verseNumber, surahState.durationMs)
            ?.let { QuranSurahRepository.seekTo(it) }
    }
    if (audioMenu) TafsirAudioDialog(tafsirAudio, tafsirState.offline) { audioMenu = false }

    val listState = rememberLazyListState()
    val quran by QuranRepository.state.collectAsStateWithLifecycle()
    val favorites = remember(quran.bookmarks) { QuranRepository.favoriteKeys(context) }
    val meanings by produceState(emptyMap<String, List<QuranWordItem>>(), playingSurahNum) {
        value = runCatching { QuranRepository.surahWords(context, playingSurahNum) }.getOrDefault(emptyMap())
    }
    var autoScrollEnabled by remember { mutableStateOf(true) }

    DarkActivityOverlay(onDismiss = onDismiss) {
        Surface(
            // The page behind the open menu is not there for a screen reader either.
            modifier = coveredWhen(menuOpen),
            color = Color(0xFF000000)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
            ) {
                // Top Header Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (playingSurah != null) {
                                "${playingSurah.number}. ${playingSurah.nameSimple}"
                            } else {
                                "Surah $playingSurahNum"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            color = Color(0xFFE4E4E8),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val activeAyahNum = karaokeData.verses.getOrNull(pointer.activeVerseIndex)?.verseNumber ?: 1
                        val totalAyahs = playingSurah?.versesCount ?: karaokeData.verses.size
                        val syncBadge = when {
                            karaokeData.isLoadingVerses -> if (isThai) "กำลังโหลดอายะห์..." else "Loading Ayahs..."
                            karaokeData.isLoadingTimings -> if (isThai) "กำลังซิงค์คำ..." else "Syncing..."
                            pointer.isExactWordSynced -> if (isThai) "ซิงค์คำแม่นยำ" else "Word Sync"
                            karaokeData.hasExactTimings -> if (isThai) "ซิงค์อายะห์" else "Ayah Sync"
                            else -> ""
                        }
                        Text(
                            text = "${if (isThai) "อายะห์" else "Ayah"} $activeAyahNum/$totalAyahs" +
                                if (syncBadge.isEmpty()) "" else " · $syncBadge",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (pointer.isExactWordSynced) Color(0xFFB4B5BB) else Color(0xFFA1A1A8),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    IconButton(onClick = { menuOpen = true }) {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = if (isThai) "เลือกสิ่งที่แสดง" else "What to show",
                            tint = Color(0xFFE4E4E8)
                        )
                    }

                    // Auto-scroll lock toggle chip
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = if (autoScrollEnabled) Color(0xFF1B1B1F) else Color(0xFF141417),
                        border = BorderStroke(
                            1.dp,
                            if (autoScrollEnabled) Color(0xFF3A3A41) else Color(0xFF222226)
                        ),
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .toggleable(value = autoScrollEnabled, role = Role.Switch) { autoScrollEnabled = it }
                    ) {
                        Text(
                            text = if (autoScrollEnabled) {
                                if (isThai) "ตามเสียง" else "Follow"
                            } else {
                                if (isThai) "อิสระ" else "Free"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (autoScrollEnabled) Color(0xFFB4B5BB) else Color(0xFFA1A1A8),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }

                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF141417))
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = if (isThai) "ปิดเต็มจอ" else "Close Fullscreen",
                            tint = Color(0xFFE4E4E8),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                HorizontalDivider(color = Color(0xFF1B1B1F))

                // Optional Bismillah intro banner when audio is reciting Bismillah before Ayah 1
                if (pointer.isBismillahIntro) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = Color(0xFF0E0E10),
                        border = BorderStroke(1.dp, Color(0x88B4B5BB)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = "بِسْمِ ٱللَّهِ ٱلرَّحْمَـٰنِ ٱلرَّحِيمِ",
                            style = TextStyle(
                                fontFamily = AmiriFontFamily,
                                fontSize = 24.sp,
                                color = Color(0xFFE4E4E8),
                                textAlign = TextAlign.Center,
                                textDirection = TextDirection.Rtl
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 10.dp, horizontal = 14.dp)
                        )
                    }
                }

                // Scrollable Verses List with Live Word-by-Word Karaoke Highlight
                if (karaokeData.verses.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        if (karaokeData.isLoadingVerses || karaokeData.surahNumber != playingSurahNum) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                CircularProgressIndicator(color = Color(0xFFB4B5BB))
                                Text(
                                    text = if (isThai) "กำลังโหลดอายะห์..." else "Loading Ayahs...",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFFA1A1A8)
                                )
                            }
                        } else {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.padding(horizontal = 24.dp)
                            ) {
                                Text(
                                    text = if (isThai) "ไม่พบข้อมูลอายะห์ในขณะนี้" else "Unable to load Ayahs right now",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Color(0xFFC9C9CF)
                                )
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = Color(0xFF141417),
                                    border = BorderStroke(1.dp, Color(0xFFB4B5BB)),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(50))
                                        .clickable(role = Role.Button) {
                                            QuranKaraokeSyncRepository.ensureLoaded(
                                                context = context,
                                                surahNumber = playingSurahNum,
                                                reciter = activeReciter,
                                                forceRetry = true
                                            )
                                        }
                                ) {
                                    Text(
                                        text = if (isThai) "ลองโหลดใหม่" else "Retry",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = Color(0xFFB4B5BB),
                                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)
                                    )
                                }
                            }
                        }
                    }
                } else {
                    var placed by remember(karaokeData.surahNumber) { mutableStateOf(false) }
                    val followed = items.indexOfFirst { it is PageItem.Verse && it.index == pointer.activeVerseIndex }
                        .coerceAtLeast(0)
                    LaunchedEffect(followed, autoScrollEnabled, karaokeData.surahNumber) {
                        if (autoScrollEnabled && live) {
                            val targetIdx = followed
                            // The first move is a request the list honours when it is measured: a
                            // suspending scroll made before then can be left waiting for good.
                            if (placed) {
                                listState.animateScrollToItem(index = targetIdx, scrollOffset = -90)
                            } else {
                                listState.requestScrollToItem(index = targetIdx, scrollOffset = -90)
                                placed = true
                            }
                        }
                    }
                    val spokenAt = spoken?.let { step ->
                        items.indexOfFirst {
                            it is PageItem.Commentary && it.passage.from == step.from && step.text in it.text
                        }
                    } ?: -1
                    LaunchedEffect(spokenAt) {
                        if (spokenAt >= 0 && autoScrollEnabled) listState.animateScrollToItem(spokenAt)
                    }
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        itemsIndexed(
                            items = items,
                            key = { _, item ->
                                when (item) {
                                    is PageItem.Verse -> verses[item.index].verseKey
                                    is PageItem.Commentary -> "t:${item.passage.from}:${item.paragraph}"
                                }
                            }
                        ) { position, item ->
                            when (item) {
                                is PageItem.Verse -> {
                                    val verse = verses[item.index]
                                    val isActive = live && item.index == pointer.activeVerseIndex && !pointer.isBismillahIntro
                                    KaraokeVerseCard(
                                        verse = verse,
                                        isActive = isActive,
                                        activeWordIndex = if (isActive) pointer.activeWordIndex else -1,
                                        isThai = isThai,
                                        view = view,
                                        meanings = meanings[verse.verseKey].orEmpty().map { it.translation },
                                        isFavorite = verse.verseKey in favorites,
                                        onFavorite = {
                                            playingSurah?.let { QuranRepository.toggleFavorite(context, it, verse) }
                                        },
                                        onClickAyah = { playFrom(verse) }
                                    )
                                }
                                is PageItem.Commentary -> Column(modifier = Modifier.padding(horizontal = 4.dp)) {
                                    if (item.paragraph == 0) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            val passage = item.passage
                                            val range = if (passage.from == passage.to) "${passage.from}"
                                            else "${passage.from}–${passage.to}"
                                            Text(
                                                text = if (isThai) "ตัฟซีร อายะฮ์ $range" else "Tafsir, Ayah $range",
                                                style = MaterialTheme.typography.titleMedium,
                                                color = Color(0xFFC9C9CF),
                                                modifier = Modifier.weight(1f)
                                            )
                                            IconButton(onClick = { listenToTafsir(passage) }) {
                                                Icon(
                                                    imageVector = if (spoken?.from == passage.from) Icons.Rounded.Pause
                                                    else Icons.Rounded.PlayArrow,
                                                    contentDescription = if (isThai) "ฟังตัฟซีรช่วงนี้" else "Listen",
                                                    tint = Color(0xFFE4E4E8)
                                                )
                                            }
                                        }
                                        // Where it comes from, said once on the page.
                                        if (tafsirSurah?.passages?.firstOrNull() == item.passage) {
                                            Text(
                                                text = tafsirState.source,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = Color(0xFF8E8E96),
                                                modifier = Modifier.padding(bottom = 8.dp)
                                            )
                                        }
                                    }
                                    Text(
                                        text = TafsirRepository.shown(item.text),
                                        fontSize = (17 * view.textScale).sp,
                                        lineHeight = (29 * view.textScale).sp,
                                        color = if (position == spokenAt) GOLD_CURRENT else Color(0xFFD6D6DB)
                                    )
                                }
                            }
                        }
                    }
                }

                // Bottom Playback Control Bar
                Surface(
                    color = Color(0xFF0E0E10),
                    border = BorderStroke(1.dp, Color(0xFF1B1B1F)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val durMs = if (live) surahState.durationMs.coerceAtLeast(0) else 0
                        val posMs = surahState.positionMs.coerceIn(0, durMs.coerceAtLeast(1))
                        var sliderDraft by remember(playingSurahNum) {
                            mutableStateOf(if (durMs > 0) posMs.toFloat() / durMs.toFloat() else 0f)
                        }
                        var isSeeking by remember { mutableStateOf(false) }
                        val shownPosMs = if (isSeeking && durMs > 0) {
                            (sliderDraft * durMs).toInt()
                        } else {
                            if (live) surahState.positionMs else 0
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = formatKaraokeMs(shownPosMs),
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFFC9C9CF)
                            )
                            Slider(
                                value = if (isSeeking) sliderDraft else {
                                    if (durMs > 0) (posMs.toFloat() / durMs.toFloat()).coerceIn(0f, 1f) else 0f
                                },
                                onValueChange = { frac ->
                                    isSeeking = true
                                    sliderDraft = frac.coerceIn(0f, 1f)
                                },
                                onValueChangeFinished = {
                                    if (durMs > 0) {
                                        QuranSurahRepository.seekTo((sliderDraft * durMs).toInt())
                                    }
                                    isSeeking = false
                                },
                                enabled = durMs > 0 && !surahState.isAudioPreparing,
                                modifier = Modifier.semantics { contentDescription = if (isThai) "ตำแหน่งการเล่น" else "Playback position" }
                                    .weight(1f)
                                    .height(26.dp),
                                colors = SliderDefaults.colors(
                                    thumbColor = if (surahState.isPaused) MuslimAutoColors.TextSecondary else Color(0xFFB4B5BB),
                                    activeTrackColor = if (surahState.isPaused) MuslimAutoColors.TextSecondary else Color(0xFFB4B5BB),
                                    inactiveTrackColor = Color(0xFF222226)
                                )
                            )
                            Text(
                                text = if (durMs > 0) formatKaraokeMs(durMs) else "--:--",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFFA1A1A8)
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            // Previous Ayah
                            IconButton(
                                enabled = live,
                                onClick = {
                                    val prevIdx = (pointer.activeVerseIndex - 1).coerceAtLeast(0)
                                    val prevVerse = karaokeData.verses.getOrNull(prevIdx)
                                    if (prevVerse != null) {
                                        QuranKaraokeSyncRepository.seekMsForVerse(
                                            karaokeData,
                                            prevVerse.verseNumber,
                                            surahState.durationMs
                                        )?.let { QuranSurahRepository.seekTo(it) }
                                    } else {
                                        QuranSurahRepository.playPreviousSurah(context)
                                    }
                                },
                                modifier = Modifier.size(44.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.SkipPrevious,
                                    contentDescription = if (isThai) "อายะห์ก่อนหน้า" else "Previous Ayah",
                                    tint = Color(0xFFE4E4E8),
                                    modifier = Modifier.size(28.dp)
                                )
                            }

                            // Pause / Continue
                            val showsPlay = surahState.isPaused || !live
                            // Dark ink on the light button, light ink on the dark one.
                            val playInk = if (showsPlay) Color(0xFF000000) else Color(0xFFE4E4E8)
                            val playName = when {
                                surahState.isAudioPreparing -> if (isThai) "กำลังโหลดเสียง" else "Loading audio"
                                !live -> if (isThai) "เล่น" else "Play"
                                surahState.isPaused -> if (isThai) "เล่นต่อ" else "Resume"
                                else -> if (isThai) "พัก" else "Pause"
                            }
                            Surface(
                                shape = CircleShape,
                                color = if (showsPlay) MuslimAutoColors.TextSecondary else Color(0xFF3A3A41),
                                modifier = Modifier
                                    .size(50.dp)
                                    .clip(CircleShape)
                                    .clickable(role = Role.Button) {
                                        if (live) QuranSurahRepository.togglePauseResume(context)
                                        else QuranSurahRepository.playOrToggleSurah(context, playingSurahNum)
                                    }
                                    .semantics { contentDescription = playName }
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    if (surahState.isAudioPreparing) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(20.dp),
                                            strokeWidth = 2.dp,
                                            color = playInk
                                        )
                                    } else {
                                        Icon(
                                            imageVector = if (showsPlay) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                                            contentDescription = null,
                                            tint = playInk,
                                            modifier = Modifier.size(28.dp)
                                        )
                                    }
                                }
                            }

                            // Next Ayah
                            IconButton(
                                enabled = live,
                                onClick = {
                                    val nextIdx = pointer.activeVerseIndex + 1
                                    val nextVerse = karaokeData.verses.getOrNull(nextIdx)
                                    if (nextVerse != null) {
                                        QuranKaraokeSyncRepository.seekMsForVerse(
                                            karaokeData,
                                            nextVerse.verseNumber,
                                            surahState.durationMs
                                        )?.let { QuranSurahRepository.seekTo(it) }
                                    } else {
                                        QuranSurahRepository.playNextSurah(context)
                                    }
                                },
                                modifier = Modifier.size(44.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.SkipNext,
                                    contentDescription = if (isThai) "อายะห์ถัดไป" else "Next Ayah",
                                    tint = Color(0xFFE4E4E8),
                                    modifier = Modifier.size(28.dp)
                                )
                            }

                            // Hifz Ayah Loop Mode (Off -> 3x -> Infinite)
                            val loopLabel = when (surahState.hifzLoopMode) {
                                com.ruchdir.muslimauto.home.HifzLoopMode.OFF ->
                                    if (isThai) "ซ้ำ: ปิด" else "Loop: Off"
                                com.ruchdir.muslimauto.home.HifzLoopMode.LOOP_3X ->
                                    if (isThai) "ท่องจำ 3× (${(surahState.hifzRepeatDone + 1).coerceIn(1, 3)}/3)"
                                    else "3× (${(surahState.hifzRepeatDone + 1).coerceIn(1, 3)}/3)"
                                com.ruchdir.muslimauto.home.HifzLoopMode.LOOP_INFINITE ->
                                    if (isThai) "ซ้ำอายะห์ ∞" else "Loop ∞"
                            }
                            val loopActive = surahState.hifzLoopMode != com.ruchdir.muslimauto.home.HifzLoopMode.OFF
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = if (loopActive) Color(0xFF141417) else Color(0xFF141417),
                                border = BorderStroke(
                                    1.dp,
                                    if (loopActive) Color(0xFFB4B5BB) else Color(0xFF222226)
                                ),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .clickable(role = Role.Button) { QuranSurahRepository.cycleHifzLoopMode() }
                            ) {
                                Text(
                                    text = loopLabel,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (loopActive) Color(0xFFE4E4E8) else Color(0xFFC9C9CF),
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
        if (menuOpen) {
            ReaderMenu(
                view = view,
                isThai = isThai,
                hasTafsir = tafsirSurah != null,
                reciters = surahState.reciters,
                selectedReciterId = surahState.selectedReciterId,
                onChange = ::change,
                onSelectReciter = { QuranSurahRepository.selectReciter(context, it) },
                onTafsirAudio = {
                    menuOpen = false
                    audioMenu = true
                },
                onClose = { menuOpen = false }
            )
        }
    }
}

/** One thing on the reading page. */
private sealed interface PageItem {
    data class Verse(val index: Int) : PageItem
    data class Commentary(val passage: TafsirPassage, val paragraph: Int, val text: String) : PageItem
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun KaraokeVerseCard(
    verse: SurahVerseItem,
    isActive: Boolean,
    activeWordIndex: Int,
    isThai: Boolean,
    view: ReaderView,
    meanings: List<String>,
    isFavorite: Boolean,
    onFavorite: () -> Unit,
    onClickAyah: () -> Unit
) {
    val bgColor = if (isActive) Color(0xFF141417) else Color(0xFF0E0E10)
    val borderColor = if (isActive) Color(0x99B4B5BB) else Color(0xFF1B1B1F)

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = bgColor,
        border = BorderStroke(if (isActive) 1.5.dp else 1.dp, borderColor),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClickAyah)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 12.dp, top = 4.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // Ayah badge
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = if (isActive) Color(0x33B4B5BB) else Color(0xFF1B1B1F)
                ) {
                    Text(
                        text = verse.verseKey,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isActive) Color(0xFFE4E4E8) else Color(0xFFA1A1A8),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (isActive) {
                        Text(
                            text = if (isThai) "● กำลังอ่าน" else "● Reciting",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFFB4B5BB),
                            modifier = Modifier.padding(end = 8.dp)
                        )
                    }
                    IconButton(onClick = onClickAyah, modifier = Modifier.size(40.dp)) {
                        Icon(
                            Icons.Rounded.PlayArrow,
                            contentDescription = if (isThai) "อ่านจากอายะฮ์นี้" else "Play from here",
                            tint = Color(0xFFC9C9CF)
                        )
                    }
                    IconButton(onClick = onFavorite, modifier = Modifier.size(40.dp)) {
                        Icon(
                            if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                            contentDescription = if (isThai) "อายะฮ์ที่ชอบ" else "Favourite",
                            tint = if (isFavorite) Color(0xFFF87171) else Color(0xFFC9C9CF)
                        )
                    }
                }
            }

            if (!view.arabic) {
                // The meaning alone was asked for.
            } else if (view.wordByWord && meanings.size == verse.words.size && meanings.isNotEmpty()) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        verse.words.forEachIndexed { index, word ->
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = word,
                                    style = TextStyle(
                                        fontFamily = AmiriFontFamily,
                                        fontSize = (28 * view.textScale).sp,
                                        textDirection = TextDirection.Rtl
                                    ),
                                    color = if (isActive && index == activeWordIndex) GOLD_CURRENT else TEXT_AYAH
                                )
                                Text(
                                    text = meanings[index],
                                    style = MaterialTheme.typography.bodySmall.copy(textDirection = TextDirection.Ltr),
                                    color = Color(0xFF8E8E96)
                                )
                            }
                        }
                    }
                }
            } else {
                // Right-aligned RTL Arabic with Word-by-Word Karaoke Highlight
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    val annotated = remember(verse.words, isActive, activeWordIndex) {
                        buildAnnotatedString {
                            verse.words.forEachIndexed { wIdx, word ->
                                if (wIdx > 0) append(" ")
                                // Gold only once the recitation reaches the word.
                                val color = if (isActive && wIdx == activeWordIndex) GOLD_CURRENT else TEXT_AYAH
                                withStyle(SpanStyle(color = color)) {
                                    append(word)
                                }
                            }
                            append("  ")
                            withStyle(
                                SpanStyle(
                                    color = if (isActive) Color(0xFFB4B5BB) else Color(0xFF77777F),
                                    fontSize = if (isActive) 22.sp else 18.sp
                                )
                            ) {
                                append("﴿${toArabicDigits(verse.verseNumber)}﴾")
                            }
                        }
                    }

                    Text(
                        text = annotated,
                        style = TextStyle(
                            fontFamily = AmiriFontFamily,
                            fontSize = ((if (isActive) 30 else 24) * view.textScale).sp,
                            lineHeight = ((if (isActive) 56 else 44) * view.textScale).sp,
                            textAlign = TextAlign.Right,
                            textDirection = TextDirection.Rtl
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            val translation = if (isThai) {
                verse.translationTh.ifBlank { verse.translationEn }
            } else {
                verse.translationEn.ifBlank { verse.translationTh }
            }
            if (view.translation && translation.isNotBlank()) {
                Text(
                    text = translation,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (isActive) Color(0xFFE4E4E8) else Color(0xFFC9C9CF),
                    fontSize = (15 * view.textScale).sp,
                    lineHeight = (24 * view.textScale).sp
                )
            }
        }
    }
}
