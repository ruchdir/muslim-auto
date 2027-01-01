package com.ruchdir.muslimauto.ui

import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import com.ruchdir.muslimauto.ui.theme.MuslimAutoDark
import com.ruchdir.muslimauto.home.QuranDivisions
import com.ruchdir.muslimauto.home.QuranDivision
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.DropdownMenu
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material.icons.rounded.OfflinePin
import com.ruchdir.muslimauto.home.TafsirRepository
import com.ruchdir.muslimauto.R
import androidx.compose.ui.res.painterResource
import androidx.activity.compose.BackHandler
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Check
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Air
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.FormatListNumbered
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Thunderstorm
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ruchdir.muslimauto.home.AmbientDashboardRepository
import com.ruchdir.muslimauto.home.AmbientDashboardState
import com.ruchdir.muslimauto.home.DuaItem
import com.ruchdir.muslimauto.home.DuaRepository
import com.ruchdir.muslimauto.home.HeadingSource
import com.ruchdir.muslimauto.home.LocationSourceKind
import com.ruchdir.muslimauto.home.QiblaHeadingTracker
import com.ruchdir.muslimauto.home.QuranRepository
import com.ruchdir.muslimauto.home.QuranSurahInfo
import com.ruchdir.muslimauto.home.QuranSurahRepository
import com.ruchdir.muslimauto.home.QuranSurahUiState
import com.ruchdir.muslimauto.home.QuranUiState
import com.ruchdir.muslimauto.state.AppStrings
import com.ruchdir.muslimauto.state.DashBridgeUiState
import com.ruchdir.muslimauto.ui.theme.AmiriFontFamily
import com.ruchdir.muslimauto.ui.theme.MuslimAutoColors
import com.ruchdir.muslimauto.ui.theme.MuslimAutoFontFamily
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalTime
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun HomeLandingWorkspace(
    uiState: DashBridgeUiState,
    strings: AppStrings,
    reduceMotion: Boolean,
    onRequestLocationAndRefresh: () -> Unit,
    onRefreshOnly: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val ambient by AmbientDashboardRepository.state.collectAsStateWithLifecycle()
    val quranState by QuranRepository.state.collectAsStateWithLifecycle()
    val surahState by QuranSurahRepository.state.collectAsStateWithLifecycle()
    var isQuranFullscreen by remember { mutableStateOf(false) }
    var isQuranBookmarksDialogOpen by remember { mutableStateOf(false) }
    var isQuranSurahsDialogOpen by remember { mutableStateOf(false) }
    var isSurahKaraokeOpen by remember { mutableStateOf(false) }
    // A Surah opened to read its Tafsir, without starting the recitation.
    var readingSurah by rememberSaveable { mutableStateOf<Int?>(null) }
    var isFavoritesOpen by rememberSaveable { mutableStateOf(false) }
    var isQuranSearchOpen by rememberSaveable { mutableStateOf(false) }
    var isQiblaDialogOpen by remember { mutableStateOf(false) }
    var now by remember { mutableStateOf(ZonedDateTime.now()) }

    LaunchedEffect(Unit) {
        com.ruchdir.muslimauto.car.CarVoiceCommandManager.uiActions.collect { action ->
            when (action) {
                com.ruchdir.muslimauto.car.VoiceUiAction.OPEN_KARAOKE -> isSurahKaraokeOpen = true
                com.ruchdir.muslimauto.car.VoiceUiAction.CLOSE_KARAOKE -> isSurahKaraokeOpen = false
                else -> Unit
            }
        }
    }

    LaunchedEffect(Unit) {
        QuranSurahRepository.initialize(context)
        QuranRepository.ensureDailyAyah(context)
        while (true) {
            now = ZonedDateTime.now()
            delay(1000L)
        }
    }

    val isThai = uiState.language.code == "th"
    val locale = if (isThai) Locale.forLanguageTag("th-TH") else Locale.ENGLISH
    val dateFormatter = remember(isThai) {
        DateTimeFormatter.ofPattern("EEE d MMM yyyy", locale)
    }
    val timeHm = remember(now) {
        String.format(Locale.US, "%02d:%02d", now.hour, now.minute)
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        QuranSurahQuickTopBar(
            surahState = surahState,
            strings = strings,
            isThai = isThai,
            onOpenSurahList = { isQuranSurahsDialogOpen = true },
            onOpenKaraokeFullscreen = { isSurahKaraokeOpen = true },
            onRandomSurah = { QuranSurahRepository.playRandomAyah(context) },
            onTogglePlayStop = { QuranSurahRepository.togglePlayPauseHome(context) }
        )

        MuslimAutoDark {
            HeroClockWeatherCard(
                ambient = ambient,
                strings = strings,
                isThai = isThai,
                reduceMotion = reduceMotion,
                timeHm = timeHm,
                dateText = now.format(dateFormatter),
                onLocationClick = onRequestLocationAndRefresh,
                onRefreshClick = onRefreshOnly
            )
        }


        AirAndAtmosphereRow(
            ambient = ambient,
            strings = strings
        )

        PhoneSmartCockpitHub(
            ambient = ambient,
            isThai = isThai,
            now = now
        )

        QuranDailyCard(
            quranState = quranState,
            strings = strings,
            isThai = isThai,
            onShuffle = {
                scope.launch { QuranRepository.ensureDailyAyah(context, forceRandom = true) }
            },
            onNextAyah = {
                scope.launch { QuranRepository.loadAdjacentAyah(context, step = 1) }
            },
            onToggleBookmark = {
                QuranRepository.toggleBookmark(context)
            },
            onOpenBookmarks = {
                isQuranBookmarksDialogOpen = true
            },
            onToggleAudio = {
                QuranRepository.toggleAudio(context, uiState.language)
            },
            onExpand = { isQuranFullscreen = true }
        )

        DuaSectionCard(
            strings = strings,
            uiState = uiState
        )

        PrayerTimesCard(
            ambient = ambient,
            strings = strings,
            isThai = isThai,
            currentTime = now.toLocalTime(),
            onQiblaClick = { isQiblaDialogOpen = true }
        )

        ambient.errorMessage?.let { err ->
            Text(
                text = err,
                style = MaterialTheme.typography.bodySmall,
                color = MuslimAutoColors.TextSecondary,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
        }
    }

    if (isQuranFullscreen) {
        QuranFullscreenDialog(
            quranState = quranState,
            strings = strings,
            isThai = isThai,
            onShuffle = {
                scope.launch { QuranRepository.ensureDailyAyah(context, forceRandom = true) }
            },
            onNextAyah = {
                scope.launch { QuranRepository.loadAdjacentAyah(context, step = 1) }
            },
            onToggleBookmark = {
                QuranRepository.toggleBookmark(context)
            },
            onSelectAyah = { saved ->
                QuranRepository.selectAyah(context, saved)
            },
            onOpenSurahList = {
                isQuranFullscreen = false
                isQuranSurahsDialogOpen = true
            },
            onToggleAudio = {
                QuranRepository.toggleAudio(context, uiState.language)
            },
            onDismiss = { isQuranFullscreen = false }
        )
    }

    if (isQuranSurahsDialogOpen) {
        ActivityOverlay(onDismiss = { isQuranSurahsDialogOpen = false }) {
        QuranSurahsDialog(
            surahState = surahState,
            strings = strings,
            isThai = isThai,
            onPlayToggleSurah = { num ->
                // Tapping a Surah goes into it, reading it if it was not already.
                if (surahState.playingSurahNumber != num || surahState.isPaused) {
                    QuranSurahRepository.playOrToggleSurah(context, num)
                }
                isSurahKaraokeOpen = true
            },
            onTogglePauseResume = {
                QuranSurahRepository.togglePauseResume(context)
            },
            onSeekTo = { ms ->
                QuranSurahRepository.seekTo(ms)
            },
            onNextSurah = {
                QuranSurahRepository.playNextSurah(context)
            },
            onPreviousSurah = {
                QuranSurahRepository.playPreviousSurah(context)
            },
            onStopSurah = {
                QuranSurahRepository.stopPlayback()
            },
            onDownloadSurah = { num ->
                QuranSurahRepository.downloadSurah(context, num)
            },
            onDeleteSurah = { num ->
                QuranSurahRepository.deleteDownloadedSurah(context, num)
            },
            onDownloadAll = {
                QuranSurahRepository.downloadAllSurahs(context)
            },
            onCancelAllDownloads = {
                QuranSurahRepository.cancelAllDownloads()
            },
            onSelectReciter = { reciterId ->
                QuranSurahRepository.selectReciter(context, reciterId)
            },
            onOpenKaraokeFullscreen = {
                isSurahKaraokeOpen = true
            },
            onOpenTafsir = { number -> readingSurah = number },
            onOpenFavorites = { isFavoritesOpen = true },
            onOpenSearch = { isQuranSearchOpen = true },
            onDismiss = { isQuranSurahsDialogOpen = false }
        )
        }
    }


    if (isFavoritesOpen) {
        ActivityOverlay(onDismiss = { isFavoritesOpen = false }) {
            FavoritesScreen(isThai = isThai, onClose = { isFavoritesOpen = false })
        }
    }

    if (isQuranSearchOpen) {
        ActivityOverlay(onDismiss = { isQuranSearchOpen = false }) {
            QuranSearchScreen(
                surahs = surahState.surahs,
                isThai = isThai,
                onPlaySurah = { number ->
                    isQuranSearchOpen = false
                    QuranSurahRepository.playOrToggleSurah(context, number, startFromBeginning = true)
                    isSurahKaraokeOpen = true
                },
                onPlayAyah = { number, ayah ->
                    isQuranSearchOpen = false
                    QuranSurahRepository.playFromAyah(context, number, ayah)
                    isSurahKaraokeOpen = true
                },
                onClose = { isQuranSearchOpen = false }
            )
        }
    }

    if (readingSurah != null || (isSurahKaraokeOpen && surahState.playingSurahNumber != null)) {
        QuranSurahKaraokeDialog(
            surahState = surahState,
            isThai = isThai,
            browseSurah = readingSurah,
            onDismiss = {
                readingSurah = null
                isSurahKaraokeOpen = false
            }
        )
    }

    if (isQuranBookmarksDialogOpen) {
        QuranBookmarksDialog(
            bookmarks = quranState.bookmarks,
            currentVerseKey = quranState.ayah.verseKey,
            strings = strings,
            isThai = isThai,
            onSelectAyah = { saved ->
                QuranRepository.selectAyah(context, saved)
                isQuranBookmarksDialogOpen = false
            },
            onRemoveBookmark = { saved ->
                QuranRepository.toggleBookmark(context, saved)
            },
            onDismiss = { isQuranBookmarksDialogOpen = false }
        )
    }

    if (isQiblaDialogOpen) {
        QiblaCompassDialog(
            ambient = ambient,
            strings = strings,
            isThai = isThai,
            onDismiss = { isQiblaDialogOpen = false }
        )
    }
}

@Composable
private fun QuranSurahQuickTopBar(
    surahState: QuranSurahUiState,
    strings: AppStrings,
    isThai: Boolean,
    onOpenSurahList: () -> Unit,
    onOpenKaraokeFullscreen: () -> Unit,
    onRandomSurah: () -> Unit,
    onTogglePlayStop: () -> Unit
) {
    val playingSurah = surahState.playingSurahNumber?.let { num ->
        surahState.surahs.firstOrNull { it.number == num }
    }
    val reciterName = if (isThai) {
        (surahState.playingReciter ?: surahState.activeReciter).nameTh
    } else {
        (surahState.playingReciter ?: surahState.activeReciter).nameEn
    }
    val titleText = if (playingSurah != null) {
        val statusSuffix = when {
            surahState.isPaused -> {
                val timeStr = formatSurahTime(surahState.positionMs)
                if (isThai) "พักไว้ $timeStr" else "Paused $timeStr"
            }
            else -> reciterName
        }
        "${playingSurah.number}. ${playingSurah.nameSimple}\n$statusSuffix"
    } else {
        "${strings.surahListTitle}\n$reciterName"
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (playingSurah != null) MuslimAutoColors.SurfaceElevated else MuslimAutoColors.SurfaceBase,
        border = BorderStroke(
            1.dp,
            if (playingSurah != null) MuslimAutoColors.BorderStrong else MuslimAutoColors.BorderSubtle
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onOpenSurahList)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 56.dp)
                .padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.MenuBook,
                contentDescription = strings.surahListTitle,
                tint = when {
                    playingSurah != null && surahState.isPaused -> MuslimAutoColors.TextSecondary
                    playingSurah != null -> MuslimAutoColors.StatusGreen
                    else -> MuslimAutoColors.AccentCyan
                },
                modifier = Modifier.size(20.dp)
            )
            Spacer(Modifier.width(4.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = titleText.substringBefore('\n'),
                    style = MaterialTheme.typography.titleSmall,
                    color = MuslimAutoColors.TextPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = titleText.substringAfter('\n'),
                    style = MaterialTheme.typography.bodySmall,
                    color = MuslimAutoColors.TextSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (playingSurah != null) {
                IconButton(
                    onClick = onOpenKaraokeFullscreen,
                    modifier = Modifier.size(42.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.OpenInFull,
                        contentDescription = if (isThai) "เต็มจอคาราโอเกะ" else "Fullscreen Karaoke",
                        tint = MuslimAutoColors.AccentCyan,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }
            IconButton(
                onClick = onRandomSurah,
                modifier = Modifier.size(42.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Shuffle,
                    contentDescription = strings.randomNewAyahBtn,
                    tint = MuslimAutoColors.TextSecondary,
                    modifier = Modifier.size(20.dp)
                )
            }
            IconButton(
                onClick = onTogglePlayStop,
                modifier = Modifier.size(44.dp)
            ) {
                when {
                    surahState.isAudioPreparing -> CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = MuslimAutoColors.TextPrimary
                    )
                    playingSurah != null && !surahState.isPaused -> Icon(
                        imageVector = Icons.Rounded.Pause,
                        contentDescription = if (isThai) "พักการเล่น" else "Pause",
                        tint = MuslimAutoColors.StatusGreen,
                        modifier = Modifier.size(22.dp)
                    )
                    playingSurah != null && surahState.isPaused -> Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = if (isThai) "เล่นต่อ" else "Resume",
                        tint = MuslimAutoColors.TextSecondary,
                        modifier = Modifier.size(24.dp)
                    )
                    else -> Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = strings.listenDuaBtn,
                        tint = MuslimAutoColors.TextPrimary,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun QuranDailyCard(
    quranState: QuranUiState,
    strings: AppStrings,
    isThai: Boolean,
    onShuffle: () -> Unit,
    onNextAyah: () -> Unit,
    onToggleBookmark: () -> Unit,
    onOpenBookmarks: () -> Unit,
    onToggleAudio: () -> Unit,
    onExpand: () -> Unit
) {
    val ayah = quranState.ayah
    val isBookmarked = quranState.isBookmarked()
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MuslimAutoColors.SurfaceBase,
        border = BorderStroke(1.dp, MuslimAutoColors.BorderSubtle)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(role = Role.Button, onClick = onExpand)
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.MenuBook,
                        contentDescription = null,
                        tint = MuslimAutoColors.AccentCyan,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = strings.dailyQuranTitle,
                        // The title gives way first, so the saved count beside it stays whole.
                        modifier = Modifier.weight(1f, fill = false).semantics { heading() },
                        style = MaterialTheme.typography.titleSmall,
                        color = MuslimAutoColors.TextPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (quranState.bookmarks.isNotEmpty()) {
                        Surface(
                            shape = CircleShape,
                            color = MuslimAutoColors.SurfaceElevated,
                            border = BorderStroke(1.dp, MuslimAutoColors.Outline),
                            modifier = Modifier.clickable(role = Role.Button, onClick = onOpenBookmarks)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Favorite,
                                    contentDescription = strings.savedAyahsTitle,
                                    tint = MuslimAutoColors.AccentCyan,
                                    modifier = Modifier.size(11.dp)
                                )
                                Text(
                                    text = "${quranState.bookmarks.size}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MuslimAutoColors.TextPrimary
                                )
                            }
                        }
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onShuffle, modifier = Modifier.size(44.dp)) {
                        if (quranState.isLoading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = MuslimAutoColors.AccentCyan
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Shuffle,
                                contentDescription = strings.randomNewAyahBtn,
                                tint = MuslimAutoColors.TextSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    IconButton(onClick = onNextAyah, modifier = Modifier.size(44.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.SkipNext,
                            contentDescription = strings.nextAyahBtn,
                            tint = MuslimAutoColors.TextPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    IconButton(onClick = onToggleBookmark, modifier = Modifier.size(44.dp)) {
                        Icon(
                            imageVector = if (isBookmarked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                            contentDescription = strings.bookmarkAyahBtn,
                            tint = if (isBookmarked) MuslimAutoColors.AccentCyan else MuslimAutoColors.TextSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(onClick = onToggleAudio, modifier = Modifier.size(44.dp)) {
                        Icon(
                            imageVector = if (quranState.isPlayingAudio) {
                                Icons.Rounded.Stop
                            } else {
                                Icons.AutoMirrored.Rounded.VolumeUp
                            },
                            contentDescription = if (quranState.isPlayingAudio) strings.stopDuaBtn else strings.listenDuaBtn,
                            tint = MuslimAutoColors.AccentCyan,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MuslimAutoColors.SurfaceBase,
                border = BorderStroke(1.dp, MuslimAutoColors.SurfaceInteractive)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${ayah.surahNameEn} · ${ayah.verseKey}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MuslimAutoColors.TextSecondary
                        )
                        if (ayah.surahNameAr.isNotBlank()) {
                            Text(
                                text = ayah.surahNameAr,
                                style = TextStyle(
                                    fontFamily = AmiriFontFamily,
                                    fontSize = 15.sp,
                                    textDirection = TextDirection.Rtl
                                ),
                                textAlign = TextAlign.Right,
                                color = MuslimAutoColors.TextSecondary
                            )
                        }
                    }
                    Text(
                        text = ayah.arabicUthmani,
                        style = TextStyle(
                            fontFamily = AmiriFontFamily,
                            fontSize = 23.sp,
                            lineHeight = 46.sp,
                            fontWeight = FontWeight.Normal,
                            textDirection = TextDirection.Rtl
                        ),
                        color = MuslimAutoColors.TextPrimary,
                        textAlign = TextAlign.Right,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        text = if (isThai) ayah.translationTh else ayah.translationEn,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MuslimAutoColors.TextPrimary
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun QuranFullscreenDialog(
    quranState: QuranUiState,
    strings: AppStrings,
    isThai: Boolean,
    onShuffle: () -> Unit,
    onNextAyah: () -> Unit,
    onToggleBookmark: () -> Unit,
    onSelectAyah: (com.ruchdir.muslimauto.home.DailyQuranAyah) -> Unit,
    onOpenSurahList: () -> Unit,
    onToggleAudio: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val ayah = quranState.ayah
    val isBookmarked = quranState.isBookmarked()
    var showSavedList by remember { mutableStateOf(false) }

    LaunchedEffect(ayah.verseKey) {
        QuranRepository.ensureWords(ayah.verseKey, context)
        QuranRepository.ensureTafsir(ayah.verseKey, context)
    }

    ActivityOverlay(onDismiss = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MuslimAutoColors.Canvas)
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = strings.dailyQuranTitle,
                        modifier = Modifier.semantics { heading() },
                        style = MaterialTheme.typography.titleMedium,
                        color = MuslimAutoColors.TextPrimary
                    )
                    Text(
                        text = listOfNotNull(
                            "${ayah.surahNameEn} ${ayah.verseKey}",
                            ayah.surahNameAr.takeIf { it.isNotBlank() }
                        ).joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MuslimAutoColors.TextSecondary
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onToggleBookmark, modifier = Modifier.size(48.dp)) {
                        Icon(
                            imageVector = if (isBookmarked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                            contentDescription = strings.bookmarkAyahBtn,
                            tint = if (isBookmarked) MuslimAutoColors.AccentCyan else MuslimAutoColors.TextPrimary
                        )
                    }
                    if (quranState.bookmarks.isNotEmpty()) {
                        IconButton(
                            onClick = { showSavedList = !showSavedList },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Bookmarks,
                                contentDescription = strings.savedAyahsTitle,
                                tint = if (showSavedList) MuslimAutoColors.AccentCyan else MuslimAutoColors.TextSecondary
                            )
                        }
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.size(48.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = strings.closeLabel,
                            tint = MuslimAutoColors.TextPrimary
                        )
                    }
                }
            }

            if (showSavedList && quranState.bookmarks.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    quranState.bookmarks.forEach { saved ->
                        val active = saved.verseKey == ayah.verseKey
                        FilterChip(
                            selected = active,
                            onClick = {
                                onSelectAyah(saved)
                                showSavedList = false
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.Favorite,
                                    contentDescription = null,
                                    tint = MuslimAutoColors.AccentCyan,
                                    modifier = Modifier.size(14.dp)
                                )
                            },
                            label = {
                                Text("${saved.surahNameEn} ${saved.verseKey}")
                            }
                        )
                    }
                }
            }

            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                shape = RoundedCornerShape(22.dp),
                color = MuslimAutoColors.SurfaceBase,
                border = BorderStroke(1.dp, MuslimAutoColors.BorderSubtle)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(22.dp),
                    verticalArrangement = Arrangement.spacedBy(20.dp)
                ) {
                    Text(
                        text = ayah.arabicUthmani,
                        style = TextStyle(
                            fontFamily = AmiriFontFamily,
                            fontSize = 30.sp,
                            lineHeight = 62.sp,
                            fontWeight = FontWeight.Normal,
                            textDirection = TextDirection.Rtl
                        ),
                        color = MuslimAutoColors.TextPrimary,
                        textAlign = TextAlign.Right,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        text = if (isThai) ayah.translationTh else ayah.translationEn,
                        style = MaterialTheme.typography.bodyLarge.copy(fontSize = 18.sp, lineHeight = 29.sp),
                        color = MuslimAutoColors.TextPrimary
                    )

                    HorizontalDivider(color = MuslimAutoColors.BorderSubtle)

                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = strings.wordByWordTitle,
                            modifier = Modifier.semantics { heading() },
                            style = MaterialTheme.typography.titleSmall,
                            color = MuslimAutoColors.AccentCyan
                        )
                        when {
                            quranState.isWordsLoading -> {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp,
                                        color = MuslimAutoColors.AccentCyan
                                    )
                                    Text(
                                        text = strings.wordByWordLoadingLabel,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MuslimAutoColors.TextSecondary
                                    )
                                }
                            }
                            quranState.words.isNotEmpty() -> {
                                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                                    FlowRow(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        quranState.words.forEach { word ->
                                            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                                Surface(
                                                    shape = RoundedCornerShape(12.dp),
                                                    color = MuslimAutoColors.SurfaceBase,
                                                    border = BorderStroke(1.dp, MuslimAutoColors.SurfaceInteractive)
                                                ) {
                                                    Column(
                                                        modifier = Modifier.padding(
                                                            horizontal = 10.dp,
                                                            vertical = 8.dp
                                                        ),
                                                        horizontalAlignment = Alignment.CenterHorizontally,
                                                        verticalArrangement = Arrangement.spacedBy(3.dp)
                                                    ) {
                                                        Text(
                                                            text = word.arabic,
                                                            style = TextStyle(
                                                                fontFamily = AmiriFontFamily,
                                                                fontSize = 22.sp,
                                                                lineHeight = 36.sp,
                                                                textDirection = TextDirection.Rtl
                                                            ),
                                                            color = MuslimAutoColors.TextPrimary,
                                                            textAlign = TextAlign.Right
                                                        )
                                                        if (word.transliteration.isNotBlank()) {
                                                            Text(
                                                                text = word.transliteration,
                                                                style = MaterialTheme.typography.labelSmall,
                                                                color = MuslimAutoColors.TextSecondary,
                                                                textAlign = TextAlign.Center
                                                            )
                                                        }
                                                        if (word.translation.isNotBlank()) {
                                                            Text(
                                                                text = word.translation,
                                                                style = MaterialTheme.typography.labelSmall,
                                                                color = MuslimAutoColors.TextItem,
                                                                textAlign = TextAlign.Center
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                            else -> {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = strings.tafsirUnavailableLabel,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MuslimAutoColors.TextSecondary,
                                        modifier = Modifier.weight(1f)
                                    )
                                    TextButton(
                                        onClick = {
                                            kotlinx.coroutines.MainScope().launch {
                                                QuranRepository.ensureWords(ayah.verseKey, context)
                                            }
                                        }
                                    ) {
                                        Text(strings.retryLabel)
                                    }
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = MuslimAutoColors.BorderSubtle)

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = strings.tafsirIbnKathirTitle,
                            modifier = Modifier.semantics { heading() },
                            style = MaterialTheme.typography.titleSmall,
                            color = MuslimAutoColors.TextSecondary
                        )
                        when {
                            quranState.isTafsirLoading -> {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp,
                                        color = MuslimAutoColors.TextSecondary
                                    )
                                    Text(
                                        text = strings.tafsirLoadingLabel,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MuslimAutoColors.TextSecondary
                                    )
                                }
                            }
                            !quranState.tafsirText.isNullOrBlank() -> {
                                Text(
                                    text = quranState.tafsirText,
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontSize = 15.5.sp,
                                        lineHeight = 25.sp
                                    ),
                                    color = MuslimAutoColors.TextItem
                                )
                            }
                            else -> {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = strings.tafsirUnavailableLabel,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MuslimAutoColors.TextSecondary,
                                        modifier = Modifier.weight(1f)
                                    )
                                    TextButton(
                                        onClick = {
                                            kotlinx.coroutines.MainScope().launch {
                                                QuranRepository.ensureTafsir(ayah.verseKey, context)
                                            }
                                        }
                                    ) {
                                        Text(strings.retryLabel)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Thumb-zone bottom action dock (48dp+ touch targets)
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MuslimAutoColors.SurfaceElevated,
                border = BorderStroke(1.dp, MuslimAutoColors.BorderSubtle),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    IconButton(onClick = onShuffle, modifier = Modifier.size(48.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.Shuffle,
                            contentDescription = strings.randomNewAyahBtn,
                            tint = MuslimAutoColors.TextPrimary
                        )
                    }
                    IconButton(onClick = onNextAyah, modifier = Modifier.size(48.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.SkipNext,
                            contentDescription = strings.nextAyahBtn,
                            tint = MuslimAutoColors.TextPrimary
                        )
                    }
                    FilledTonalButton(
                        onClick = onToggleAudio,
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                    ) {
                        Icon(
                            imageVector = if (quranState.isPlayingAudio) {
                                Icons.Rounded.Stop
                            } else {
                                Icons.AutoMirrored.Rounded.VolumeUp
                            },
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(if (quranState.isPlayingAudio) strings.stopDuaBtn else strings.listenDuaBtn)
                    }
                    IconButton(onClick = onOpenSurahList, modifier = Modifier.size(48.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.FormatListNumbered,
                            contentDescription = strings.surahListTitle,
                            tint = MuslimAutoColors.TextPrimary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun QuranBookmarksDialog(
    bookmarks: List<com.ruchdir.muslimauto.home.DailyQuranAyah>,
    currentVerseKey: String,
    strings: AppStrings,
    isThai: Boolean,
    onSelectAyah: (com.ruchdir.muslimauto.home.DailyQuranAyah) -> Unit,
    onRemoveBookmark: (com.ruchdir.muslimauto.home.DailyQuranAyah) -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MuslimAutoColors.SurfaceBase,
            border = BorderStroke(1.dp, MuslimAutoColors.BorderSubtle),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 520.dp)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Favorite,
                            contentDescription = null,
                            tint = MuslimAutoColors.AccentCyan,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "${strings.savedAyahsTitle} (${bookmarks.size})",
                            modifier = Modifier.semantics { heading() },
                            style = MaterialTheme.typography.titleSmall,
                            color = MuslimAutoColors.TextPrimary
                        )
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = strings.closeLabel,
                            tint = MuslimAutoColors.TextSecondary
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    bookmarks.forEach { saved ->
                        val active = saved.verseKey == currentVerseKey
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (active) MuslimAutoColors.SurfaceElevated else MuslimAutoColors.SurfaceBase,
                            border = BorderStroke(
                                1.dp,
                                if (active) MuslimAutoColors.AccentCyan else MuslimAutoColors.SurfaceInteractive
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(role = Role.Button) { onSelectAyah(saved) }
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "${saved.surahNameEn} ${saved.verseKey}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MuslimAutoColors.TextSecondary
                                    )
                                    IconButton(
                                        onClick = { onRemoveBookmark(saved) },
                                        modifier = Modifier.size(28.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Favorite,
                                            contentDescription = strings.bookmarkAyahBtn,
                                            tint = MuslimAutoColors.AccentCyan,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = saved.arabicUthmani,
                                    style = TextStyle(
                                        fontFamily = AmiriFontFamily,
                                        fontSize = 18.sp,
                                        lineHeight = 34.sp,
                                        textDirection = TextDirection.Rtl
                                    ),
                                    color = MuslimAutoColors.TextPrimary,
                                    textAlign = TextAlign.Right,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Text(
                                    text = if (isThai) saved.translationTh else saved.translationEn,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MuslimAutoColors.TextItem,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun QuranSurahsDialog(
    surahState: QuranSurahUiState,
    strings: AppStrings,
    isThai: Boolean,
    onPlayToggleSurah: (Int) -> Unit,
    onTogglePauseResume: () -> Unit,
    onSeekTo: (Int) -> Unit,
    onNextSurah: () -> Unit,
    onPreviousSurah: () -> Unit,
    onStopSurah: () -> Unit,
    onDownloadSurah: (Int) -> Unit,
    onDeleteSurah: (Int) -> Unit,
    onDownloadAll: () -> Unit,
    onCancelAllDownloads: () -> Unit,
    onSelectReciter: (String) -> Unit,
    onOpenKaraokeFullscreen: () -> Unit,
    onOpenTafsir: (Int) -> Unit,
    onOpenFavorites: () -> Unit,
    onOpenSearch: () -> Unit,
    onDismiss: () -> Unit
) {
    var onlyOffline by remember { mutableStateOf(false) }
    var showDownloadAllConfirm by remember { mutableStateOf(false) }

    val filteredSurahs = remember(surahState.surahs, surahState.downloadedSurahs, onlyOffline) {
        surahState.surahs.filter { !onlyOffline || it.number in surahState.downloadedSurahs }
    }

    val playingSurah = surahState.playingSurahNumber?.let { num ->
        surahState.surahs.firstOrNull { it.number == num }
    }

    BackHandler(onBack = onDismiss)

    // Shown in an ActivityOverlay, over the app's header and bottom bar, not in a Dialog window,
    // which could overhang the bottom of the screen and cut off the mini player.
    Surface(modifier = Modifier.fillMaxSize(), color = MuslimAutoColors.Canvas) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 12.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Header
            var menuOpen by remember { mutableStateOf(false) }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = strings.closeLabel,
                        tint = MuslimAutoColors.TextPrimary
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isThai) "อัลกุรอาน" else "Qur'an",
                        modifier = Modifier.semantics { heading() },
                        style = MaterialTheme.typography.titleMedium,
                        color = MuslimAutoColors.TextPrimary
                    )
                    Text(
                        text = if (isThai) surahState.activeReciter.nameTh else surahState.activeReciter.nameEn,
                        style = MaterialTheme.typography.bodySmall,
                        color = MuslimAutoColors.TextSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(onClick = onOpenSearch) {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = if (isThai) "ค้นหา" else "Search",
                        tint = MuslimAutoColors.TextPrimary
                    )
                }
                IconButton(onClick = onOpenFavorites) {
                    Icon(
                        imageVector = Icons.Rounded.Favorite,
                        contentDescription = if (isThai) "อายะฮ์ที่ชอบ" else "Favourite ayahs",
                        tint = MuslimAutoColors.StatusRed
                    )
                }
                // Reciter, the offline filter and downloading live in one menu.
                Box {
                    IconButton(onClick = { menuOpen = true }) {
                        Icon(
                            imageVector = Icons.Rounded.MoreVert,
                            contentDescription = if (isThai) "ตัวเลือก" else "Options",
                            tint = MuslimAutoColors.TextPrimary
                        )
                    }
                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        surahState.reciters.forEach { reciter ->
                            DropdownMenuItem(
                                text = { Text(if (isThai) reciter.nameTh else reciter.nameEn) },
                                leadingIcon = {
                                    if (reciter.id == surahState.selectedReciterId) {
                                        Icon(Icons.Rounded.Check, contentDescription = null)
                                    }
                                },
                                onClick = {
                                    menuOpen = false
                                    onSelectReciter(reciter.id)
                                }
                            )
                        }
                        HorizontalDivider()
                        DropdownMenuItem(
                            text = { Text("${strings.filterOfflineLabel} (${surahState.downloadedSurahs.size})") },
                            leadingIcon = { if (onlyOffline) Icon(Icons.Rounded.Check, contentDescription = null) },
                            onClick = {
                                menuOpen = false
                                onlyOffline = !onlyOffline
                            }
                        )
                        if (surahState.isDownloadingAll || surahState.downloadedSurahs.size < 114) {
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        if (surahState.isDownloadingAll) strings.cancelDownloadBtn
                                        else strings.downloadAllSurahsBtn
                                    )
                                },
                                leadingIcon = { Icon(Icons.Rounded.Download, contentDescription = null) },
                                onClick = {
                                    menuOpen = false
                                    if (surahState.isDownloadingAll) onCancelAllDownloads()
                                    else showDownloadAllConfirm = true
                                }
                            )
                        }
                    }
                }
            }

            if (surahState.isDownloadingAll) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = strings.downloadingAllProgressFmt(surahState.downloadedSurahs.size, 114),
                        style = MaterialTheme.typography.labelSmall,
                        color = MuslimAutoColors.TextSecondary
                    )
                    LinearProgressIndicator(
                        progress = { (surahState.downloadedSurahs.size / 114f).coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth(),
                        color = MuslimAutoColors.TextSecondary,
                        trackColor = MuslimAutoColors.BorderSubtle
                    )
                }
            }

            if (showDownloadAllConfirm) {
                val remaining = (114 - surahState.downloadedSurahs.size).coerceAtLeast(0)
                AlertDialog(
                    onDismissRequest = { showDownloadAllConfirm = false },
                    title = { Text(strings.downloadAllConfirmTitle) },
                    text = { Text(strings.downloadAllConfirmFmt(remaining)) },
                    confirmButton = {
                        FilledTonalButton(
                            onClick = {
                                showDownloadAllConfirm = false
                                onDownloadAll()
                            }
                        ) {
                            Text(strings.downloadAllSurahsBtn)
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { showDownloadAllConfirm = false }) {
                            Text(strings.cancelLabel)
                        }
                    }
                )
            }

            // 114 Surahs Lazy List
            val context = LocalContext.current
            // By Surah, or by where a page, Juz, Hizb or Ruku begins.
            var division by rememberSaveable { mutableStateOf<QuranDivision?>(null) }
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                (listOf<QuranDivision?>(null) + QuranDivision.entries).forEach { tab ->
                    FilterChip(
                        selected = division == tab,
                        onClick = { division = tab },
                        label = { Text(divisionName(tab, isThai), maxLines = 1) }
                    )
                }
            }
            val places = remember(division) {
                division?.let { QuranDivisions.places(context, it) }.orEmpty()
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentPadding = PaddingValues(bottom = 8.dp)
            ) {
                item(key = "recents") {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (surahState.recents.isNotEmpty()) {
                        Text(
                            text = if (isThai) "ฟังล่าสุด" else "Recently played",
                            modifier = Modifier.semantics { heading() },
                            style = MaterialTheme.typography.titleSmall,
                            color = MuslimAutoColors.TextSecondary
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(surahState.recents, key = { it.surahNumber }) { recent ->
                                val surah = surahState.surahs.firstOrNull { it.number == recent.surahNumber }
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = MuslimAutoColors.SurfaceElevated,
                                    border = BorderStroke(1.dp, MuslimAutoColors.BorderSubtle),
                                    onClick = {
                                        QuranSurahRepository.resumeRecent(context, recent)
                                        onOpenKaraokeFullscreen()
                                    }
                                ) {
                                    Text(
                                        text = "${recent.surahNumber}. ${surah?.nameSimple.orEmpty()} · ${recent.positionLabel}",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MuslimAutoColors.TextPrimary,
                                        maxLines = 1,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                                    )
                                }
                            }
                        }
                    }
                    }
                }
                items(places, key = { "place${it.number}" }) { place ->
                    val name = surahState.surahs.firstOrNull { it.number == place.surah }?.nameSimple.orEmpty()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(role = Role.Button) {
                                QuranSurahRepository.playFromAyah(context, place.surah, place.ayah)
                                onOpenKaraokeFullscreen()
                            }
                            .padding(horizontal = 8.dp, vertical = 16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${divisionName(division, isThai)} ${place.number}",
                            style = MaterialTheme.typography.titleMedium,
                            color = MuslimAutoColors.TextPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "$name ${place.surah}:${place.ayah}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MuslimAutoColors.TextSecondary
                        )
                    }
                    HorizontalDivider(color = MuslimAutoColors.BorderSubtle)
                }
                items(if (division == null) filteredSurahs else emptyList(), key = { it.number }) { surah ->
                    val isCurrent = surahState.playingSurahNumber == surah.number &&
                        surahState.playingReciterId == surahState.selectedReciterId
                    SurahListRowCard(
                        surah = surah,
                        isCurrent = isCurrent,
                        isPaused = isCurrent && surahState.isPaused,
                        isPreparing = surahState.isAudioPreparing &&
                            surahState.playingSurahNumber == surah.number,
                        isDownloaded = surah.number in surahState.downloadedSurahs,
                        downloadPct = surahState.downloadingProgress[surah.number],
                        strings = strings,
                        isThai = isThai,
                        onPlayToggle = { onPlayToggleSurah(surah.number) },
                        onTafsir = if (TafsirRepository.hasSurah(LocalContext.current, surah.number)) {
                            { onOpenTafsir(surah.number) }
                        } else null,
                        onDownload = { onDownloadSurah(surah.number) },
                        onDelete = { onDeleteSurah(surah.number) }
                    )
                }
            }

            // Sticky Pause/Continue + Seek Mini Player
            if (playingSurah != null) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MuslimAutoColors.SurfaceElevated,
                    border = BorderStroke(
                        1.dp,
                        if (surahState.isPaused) MuslimAutoColors.TextSecondary.copy(alpha = 0.6f)
                        else MuslimAutoColors.BorderStrong
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 4.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                val reciterName = if (isThai) {
                                    surahState.playingReciter?.nameTh ?: surahState.activeReciter.nameTh
                                } else {
                                    surahState.playingReciter?.nameEn ?: surahState.activeReciter.nameEn
                                }
                                Text(
                                    text = "${playingSurah.number}. ${playingSurah.nameSimple} · ${playingSurah.nameArabic}",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MuslimAutoColors.TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                val statusTag = when {
                                    surahState.isAudioPreparing -> if (isThai) "กำลังเตรียมเสียง..." else "Loading..."
                                    surahState.isPaused -> if (isThai) "พักไว้ · แตะปุ่มเล่นเพื่อฟังต่อ" else "Paused · Tap play to continue"
                                    surahState.isPlayingOfflineFile -> ""
                                    else -> "Streaming"
                                }
                                Text(
                                    text = if (statusTag.isEmpty()) reciterName else "$reciterName · $statusTag",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = when {
                                        surahState.isPaused -> MuslimAutoColors.TextSecondary
                                        surahState.isPlayingOfflineFile -> MuslimAutoColors.StatusGreen
                                        else -> MuslimAutoColors.TextSecondary
                                    },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = MuslimAutoColors.AccentCyan.copy(alpha = 0.16f),
                                border = BorderStroke(1.dp, MuslimAutoColors.AccentCyan.copy(alpha = 0.53f)),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .clickable(role = Role.Button, onClick = onOpenKaraokeFullscreen)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.OpenInFull,
                                        contentDescription = if (isThai) "เต็มจอคาราโอเกะ" else "Fullscreen Karaoke",
                                        tint = MuslimAutoColors.TextPrimary,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = if (isThai) "เต็มจอ" else "Full",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MuslimAutoColors.TextPrimary,
                                        maxLines = 1
                                    )
                                }
                            }
                            IconButton(
                                onClick = onStopSurah,
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = strings.stopDuaBtn,
                                    tint = MuslimAutoColors.TextSecondary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }

                        if (surahState.durationMs > 0) {
                            val dur = surahState.durationMs.toFloat()
                            val pos = surahState.positionMs.coerceIn(0, surahState.durationMs).toFloat()
                            Slider(
                                value = pos,
                                onValueChange = { onSeekTo(it.toInt()) },
                                valueRange = 0f..dur,
                                modifier = Modifier.semantics { contentDescription = if (isThai) "ตำแหน่งการเล่น" else "Playback position" }
                                    .fillMaxWidth()
                                    .height(28.dp),
                                colors = SliderDefaults.colors(
                                    thumbColor = if (surahState.isPaused) MuslimAutoColors.TextSecondary else MuslimAutoColors.AccentCyan,
                                    activeTrackColor = if (surahState.isPaused) MuslimAutoColors.TextSecondary else MuslimAutoColors.AccentCyan,
                                    inactiveTrackColor = MuslimAutoColors.BorderSubtle
                                )
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = if (surahState.durationMs > 0) {
                                    "${formatSurahTime(surahState.positionMs)} / ${formatSurahTime(surahState.durationMs)}"
                                } else {
                                    formatSurahTime(surahState.positionMs)
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MuslimAutoColors.TextSecondary
                            )

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                IconButton(onClick = onPreviousSurah, modifier = Modifier.size(40.dp)) {
                                    Icon(
                                        imageVector = Icons.Rounded.SkipPrevious,
                                        contentDescription = if (isThai) "ซูเราะฮ์ก่อนหน้า" else "Previous Surah",
                                        tint = MuslimAutoColors.TextPrimary
                                    )
                                }
                                Surface(
                                    shape = CircleShape,
                                    color = if (surahState.isPaused) MuslimAutoColors.TextSecondary else MuslimAutoColors.TextPrimary,
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(CircleShape)
                                        .clickable(role = Role.Button, onClick = onTogglePauseResume)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        if (surahState.isAudioPreparing) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(18.dp),
                                                strokeWidth = 2.dp,
                                                color = MuslimAutoColors.OnAccent
                                            )
                                        } else {
                                            Icon(
                                                imageVector = if (surahState.isPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                                                contentDescription = if (surahState.isPaused) {
                                                    if (isThai) "เล่นต่อ" else "Resume"
                                                } else {
                                                    if (isThai) "พักการเล่น" else "Pause"
                                                },
                                                tint = MuslimAutoColors.OnAccent,
                                                modifier = Modifier.size(24.dp)
                                            )
                                        }
                                    }
                                }
                                IconButton(onClick = onNextSurah, modifier = Modifier.size(40.dp)) {
                                    Icon(
                                        imageVector = Icons.Rounded.SkipNext,
                                        contentDescription = if (isThai) "ซูเราะฮ์ถัดไป" else "Next Surah",
                                        tint = MuslimAutoColors.TextPrimary
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun divisionName(division: QuranDivision?, isThai: Boolean): String = when (division) {
    null -> if (isThai) "ซูเราะฮ์" else "Surah"
    QuranDivision.PAGE -> if (isThai) "หน้า" else "Page"
    QuranDivision.JUZ -> if (isThai) "ญุซ" else "Juz"
    QuranDivision.HIZB -> if (isThai) "ฮิซบ์" else "Hizb"
    QuranDivision.RUKU -> if (isThai) "รุกูอ์" else "Ruku"
}

private fun formatSurahTime(ms: Int): String {
    val totalSec = (ms / 1000).coerceAtLeast(0)
    val hrs = totalSec / 3600
    val mins = (totalSec % 3600) / 60
    val secs = totalSec % 60
    return if (hrs > 0) {
        String.format(Locale.US, "%d:%02d:%02d", hrs, mins, secs)
    } else {
        String.format(Locale.US, "%02d:%02d", mins, secs)
    }
}

@Composable
private fun SurahListRowCard(
    surah: QuranSurahInfo,
    isCurrent: Boolean,
    isPaused: Boolean,
    isPreparing: Boolean,
    isDownloaded: Boolean,
    downloadPct: Int?,
    strings: AppStrings,
    isThai: Boolean,
    onPlayToggle: () -> Unit,
    onTafsir: (() -> Unit)?,
    onDownload: () -> Unit,
    onDelete: () -> Unit
) {
    val delete by rememberUpdatedState(onDelete)
    val swipe = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            if (value == SwipeToDismissBoxValue.EndToStart) delete()
            // The Surah stays in the list; only its audio goes.
            false
        }
    )
    SwipeToDismissBox(
        state = swipe,
        enableDismissFromStartToEnd = false,
        gesturesEnabled = isDownloaded,
        backgroundContent = {
            if (swipe.dismissDirection == SwipeToDismissBoxValue.EndToStart) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0xFF7F1D1D))
                        .padding(horizontal = 20.dp),
                    contentAlignment = Alignment.CenterEnd
                ) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = strings.deleteLabel, tint = Color.White)
                }
            }
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(if (isCurrent) MuslimAutoColors.SurfaceInteractive else MuslimAutoColors.SurfaceBase)
                .semantics {
                    selected = isCurrent
                    if (isDownloaded) {
                        customActions = listOf(CustomAccessibilityAction(strings.deleteLabel) { delete(); true })
                    }
                }
                .clickable(role = Role.Button, onClick = onPlayToggle)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "${surah.number}",
                    style = MaterialTheme.typography.titleLarge,
                    color = MuslimAutoColors.TextPrimary,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.width(40.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = surah.nameSimple,
                            style = MaterialTheme.typography.titleMedium,
                            color = MuslimAutoColors.TextPrimary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (isDownloaded) {
                            Icon(
                                imageVector = Icons.Rounded.OfflinePin,
                                contentDescription = strings.offlineReadyBadge,
                                tint = MuslimAutoColors.StatusGreen,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = when {
                                isCurrent && isPaused -> if (isThai) "พักไว้" else "Paused"
                                downloadPct != null -> "$downloadPct%"
                                isCurrent -> if (isThai) "กำลังอ่าน" else "Reciting"
                                else -> surah.meaningEn
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MuslimAutoColors.TextSecondary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        Icon(
                            painter = painterResource(
                                if (surah.isMadani) R.drawable.ic_madinah else R.drawable.ic_makkah
                            ),
                            contentDescription = if (surah.isMadani) "Madani" else "Makki",
                            tint = MuslimAutoColors.TextSecondary,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }

                Text(
                    text = surah.nameArabic,
                    style = TextStyle(
                        fontFamily = AmiriFontFamily,
                        fontSize = 26.sp,
                        textDirection = TextDirection.Rtl
                    ),
                    textAlign = TextAlign.Right,
                    color = MuslimAutoColors.TextPrimary,
                    maxLines = 1,
                    softWrap = false
                )

                if (onTafsir != null) {
                    TextButton(onClick = onTafsir, contentPadding = PaddingValues(horizontal = 8.dp)) {
                        Text(if (isThai) "ตัฟซีร" else "Tafsir", maxLines = 1, softWrap = false)
                    }
                }
                if (!isDownloaded) {
                    IconButton(
                        onClick = onDownload,
                        enabled = downloadPct == null,
                        modifier = Modifier.size(38.dp)
                    ) {
                        if (downloadPct != null) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = MuslimAutoColors.TextSecondary
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Download,
                                contentDescription = strings.downloadNowBtn,
                                tint = MuslimAutoColors.TextSecondary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
            HorizontalDivider(color = MuslimAutoColors.BorderSubtle)
        }
    }
}

@Composable
private fun HeroClockWeatherCard(
    ambient: AmbientDashboardState,
    strings: AppStrings,
    isThai: Boolean,
    reduceMotion: Boolean,
    timeHm: String,
    dateText: String,
    onLocationClick: () -> Unit,
    onRefreshClick: () -> Unit
) {
    val aqLevel = ambient.airQualityLevel()

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = Color(0xFF0E0E10),
        border = BorderStroke(1.dp, Color(0x33E4E4E8))
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
            // Top location + GPS badge + Refresh action
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Surface(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .heightIn(min = 40.dp)
                        .clip(RoundedCornerShape(50))
                        .clickable(role = Role.Button, onClick = onLocationClick),
                    shape = RoundedCornerShape(50),
                    color = Color(0xA6141417),
                    border = BorderStroke(1.dp, Color(0x28E4E4E8))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val pinColor = when (ambient.locationSource) {
                            LocationSourceKind.GPS -> MuslimAutoColors.StatusGreen
                            LocationSourceKind.NETWORK_IP -> MuslimAutoColors.AccentCyan
                            LocationSourceKind.DEFAULT_FALLBACK -> Color(0xFFB4B5BB)
                        }
                        Icon(
                            imageVector = Icons.Rounded.LocationOn,
                            contentDescription = ambient.locationLabel,
                            tint = pinColor,
                            modifier = Modifier.size(16.dp)
                        )
                        Column {
                            Text(
                                text = ambient.locationLabel,
                                style = MaterialTheme.typography.labelLarge,
                                color = MuslimAutoColors.TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            val sub = when {
                                !ambient.hasLocationPermission -> strings.enableGpsHint
                                ambient.locationSubLabel.isNotBlank() -> ambient.locationSubLabel
                                else -> null
                            }
                            if (!sub.isNullOrBlank()) {
                                Text(
                                    text = sub,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (!ambient.hasLocationPermission) {
                                        MuslimAutoColors.AccentCyan
                                    } else {
                                        MuslimAutoColors.TextSecondary
                                    },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                IconButton(
                    onClick = onRefreshClick,
                    modifier = Modifier.size(44.dp)
                ) {
                    if (ambient.isLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                            color = MuslimAutoColors.AccentCyan
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = strings.reloadLabel,
                            tint = MuslimAutoColors.AccentCyan
                        )
                    }
                }
            }

            // Clock + Date + Hijri Header
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        text = timeHm,
                        fontSize = 42.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = MuslimAutoFontFamily,
                        color = MuslimAutoColors.TextPrimary,
                        letterSpacing = (-1).sp
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = dateText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MuslimAutoColors.TextSecondary
                    )
                    if (ambient.hijriDateLabel.isNotBlank()) {
                        Text(
                            text = ambient.hijriDateLabel,
                            style = MaterialTheme.typography.bodySmall,
                            color = MuslimAutoColors.TextSecondary
                        )
                    }
                }
            }

            // Temperature (Left) & Dust / PM2.5 right-aligned (Right) on the same row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(
                    modifier = Modifier.weight(0.95f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = weatherIconFor(ambient.weatherCode),
                            contentDescription = null,
                            tint = weatherTintFor(ambient.weatherCode),
                            modifier = Modifier.size(26.dp)
                        )
                        Text(
                            text = ambient.temperatureC?.let { "${it.roundToInt()}°C" } ?: "--°",
                            fontSize = 30.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = MuslimAutoFontFamily,
                            color = MuslimAutoColors.TextPrimary
                        )
                    }
                    Text(
                        text = AmbientDashboardRepository.weatherConditionLabel(ambient.weatherCode, isThai),
                        style = MaterialTheme.typography.bodySmall,
                        color = MuslimAutoColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val feels = ambient.feelsLikeC?.roundToInt()
                    val hi = ambient.tempHighC?.roundToInt()
                    val lo = ambient.tempLowC?.roundToInt()
                    val subWeather = when {
                        hi != null && lo != null && feels != null ->
                            if (isThai) "รู้สึก $feels° · สูง $hi°/ต่ำ $lo°" else "Feels $feels° · $hi°/$lo°"
                        hi != null && lo != null -> strings.hiLoFmt(hi, lo)
                        feels != null -> strings.feelsLikeFmt(feels)
                        else -> ""
                    }
                    if (subWeather.isNotBlank()) {
                        Text(
                            text = subWeather,
                            style = MaterialTheme.typography.labelSmall,
                            color = MuslimAutoColors.TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Column(
                    modifier = Modifier.weight(1.05f),
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = "PM2.5 ${ambient.pm25?.let { String.format(Locale.US, "%.1f", it) } ?: "--"}",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = MuslimAutoColors.TextPrimary
                    )
                    Text(
                        text = if (isThai) aqLevel.thLabel else aqLevel.enLabel,
                        style = MaterialTheme.typography.bodySmall,
                        color = MuslimAutoColors.TextPrimary,
                        textAlign = TextAlign.End
                    )
                    ambient.usAqi?.let {
                        Text(
                            text = "AQI $it",
                            style = MaterialTheme.typography.labelSmall,
                            color = MuslimAutoColors.TextSecondary
                        )
                    }
                }
            }
        }
    }
    }
}

@Composable
private fun AirAndAtmosphereRow(
    ambient: AmbientDashboardState,
    strings: AppStrings
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MuslimAutoColors.SurfaceBase,
        border = BorderStroke(1.dp, MuslimAutoColors.BorderSubtle)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.WaterDrop,
                        contentDescription = null,
                        tint = MuslimAutoColors.AccentCyan,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "${strings.humidityLabel} ${ambient.humidityPercent?.let { "$it%" } ?: "--"}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MuslimAutoColors.TextPrimary
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Air,
                        contentDescription = null,
                        tint = MuslimAutoColors.TextSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "${strings.windLabel} ${ambient.windKmh?.let { "${it.roundToInt()} km/h" } ?: "--"}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MuslimAutoColors.TextPrimary
                    )
                }
            }

        }
    }
}

@Composable
private fun PrayerTimesCard(
    ambient: AmbientDashboardState,
    strings: AppStrings,
    isThai: Boolean,
    currentTime: LocalTime,
    onQiblaClick: () -> Unit
) {
    val nextPair = remember(ambient.prayerTimes, currentTime.hour, currentTime.minute) {
        AmbientDashboardRepository.findNextPrayer(ambient.prayerTimes, currentTime)
    }
    val nowMin = currentTime.hour * 60 + currentTime.minute

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MuslimAutoColors.SurfaceBase,
        border = BorderStroke(1.dp, MuslimAutoColors.BorderSubtle)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Schedule,
                        contentDescription = null,
                        tint = MuslimAutoColors.AccentCyan,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = strings.prayerTimesTitle,
                        modifier = Modifier.semantics { heading() },
                        style = MaterialTheme.typography.titleSmall,
                        color = MuslimAutoColors.TextPrimary
                    )
                }

                nextPair?.let { (entry, minsLeft) ->
                    val hours = minsLeft / 60
                    val mins = minsLeft % 60
                    val countdown = if (hours > 0) {
                        strings.countdownHrMinFmt(hours, mins)
                    } else {
                        strings.countdownMinFmt(mins)
                    }
                    val label = if (isThai) entry.key.thLabel else entry.key.enLabel
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = MuslimAutoColors.AccentCyan.copy(alpha = 0.14f)
                    ) {
                        Text(
                            text = "${strings.nextPrayerLabel}: $label · $countdown",
                            style = MaterialTheme.typography.labelSmall,
                            color = MuslimAutoColors.AccentCyan,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            val qiblaDeg = AmbientDashboardRepository.computeQiblaBearingDegrees(
                ambient.latitude,
                ambient.longitude
            )
            val qiblaLabel = AmbientDashboardRepository.formatQiblaLabel(
                ambient.latitude,
                ambient.longitude,
                isThai
            )
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MuslimAutoColors.SurfaceElevated,
                border = BorderStroke(1.dp, MuslimAutoColors.BorderSubtle),
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(role = Role.Button, onClick = onQiblaClick)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Explore,
                        contentDescription = qiblaLabel,
                        tint = MuslimAutoColors.TextSecondary,
                        modifier = Modifier
                            .size(16.dp)
                            .rotate((qiblaDeg - 45).toFloat())
                    )
                    Text(
                        text = qiblaLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = MuslimAutoColors.TextPrimary
                    )
                    Text(
                        text = if (isThai) "· แตะดูมุมจากหน้ารถ" else "· View Compass",
                        style = MaterialTheme.typography.labelSmall,
                        color = MuslimAutoColors.TextSecondary
                    )
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = null,
                        tint = MuslimAutoColors.TextSecondary,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }

            if (ambient.prayerTimes.isEmpty()) {
                Text(
                    text = if (ambient.isLoading) strings.refreshingLabel else "--:--",
                    style = MaterialTheme.typography.bodySmall,
                    color = MuslimAutoColors.TextSecondary
                )
            } else {
                PrayerSolarChartCanvas(
                    entries = ambient.prayerTimes,
                    nextKey = nextPair?.first?.key,
                    nowMinutes = nowMin,
                    isThai = isThai,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(142.dp)
                )
            }
        }
    }
}

@Composable
private fun QiblaCompassDialog(
    ambient: AmbientDashboardState,
    strings: AppStrings,
    isThai: Boolean,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val headingState by QiblaHeadingTracker.state.collectAsStateWithLifecycle()

    DisposableEffect(Unit) {
        QiblaHeadingTracker.start(context)
        onDispose { QiblaHeadingTracker.stop() }
    }

    val qiblaTrueDeg = remember(ambient.latitude, ambient.longitude) {
        AmbientDashboardRepository.computeQiblaBearingDegrees(ambient.latitude, ambient.longitude)
    }
    val distanceKm = remember(ambient.latitude, ambient.longitude) {
        QiblaHeadingTracker.distanceToKaabaKm(ambient.latitude, ambient.longitude)
    }
    val turnDeg = QiblaHeadingTracker.signedTurnAngle(qiblaTrueDeg, headingState.headingDegrees)
    val guidanceText = QiblaHeadingTracker.formatTurnGuidance(turnDeg, isThai)
    val aligned = kotlin.math.abs(turnDeg) <= 8

    ActivityOverlay(onDismiss = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MuslimAutoColors.Canvas)
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isThai) "ทิศกิบลัต (ยึดด้านบนหน้าจอ / หน้ารถ)" else "Car-Relative Qibla (Heading-Up)",
                        modifier = Modifier.semantics { heading() },
                        style = MaterialTheme.typography.titleMedium,
                        color = MuslimAutoColors.TextPrimary
                    )
                    Text(
                        text = "${ambient.locationLabel} · ${if (isThai) "ห่างมักกะฮ์ ~$distanceKm กม." else "Makkah ~$distanceKm km"}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MuslimAutoColors.TextSecondary
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = strings.closeLabel,
                        tint = MuslimAutoColors.TextPrimary
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = if (aligned) MuslimAutoColors.SurfaceElevated else MuslimAutoColors.SurfaceBase,
                border = BorderStroke(1.dp, if (aligned) MuslimAutoColors.StatusGreen else MuslimAutoColors.TextSecondary),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = guidanceText,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = if (aligned) MuslimAutoColors.StatusGreen else MuslimAutoColors.TextSecondary,
                        textAlign = TextAlign.Center
                    )
                    val srcLabel = when (headingState.source) {
                        HeadingSource.GPS_CAR_COURSE ->
                            if (isThai) "อ้างอิงจาก GPS ทิศขับขี่ (${headingState.speedKmh.roundToInt()} km/h)" else "GPS Car Course (${headingState.speedKmh.roundToInt()} km/h)"
                        HeadingSource.COMPASS_SENSOR ->
                            if (isThai) "อ้างอิงจากเข็มทิศหน้าจอ (เหมือน Google Maps)" else "Live Screen Compass (Google Maps style)"
                        HeadingSource.MANUAL_CAR_HEADING ->
                            if (isThai) "กำหนดทิศหน้ารถเอง" else "Manual Car Heading"
                    }
                    Text(
                        text = srcLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MuslimAutoColors.TextSecondary
                    )
                }
            }

            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                shape = RoundedCornerShape(22.dp),
                color = MuslimAutoColors.SurfaceBase,
                border = BorderStroke(1.dp, MuslimAutoColors.BorderSubtle)
            ) {
                QiblaCompassCanvas(
                    qiblaTrueDeg = qiblaTrueDeg,
                    headingDeg = headingState.headingDegrees,
                    turnDeg = turnDeg,
                    isThai = isThai,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp)
                )
            }

            Text(
                text = strings.qiblaHintLine,
                style = MaterialTheme.typography.labelSmall,
                color = MuslimAutoColors.TextSecondary
            )

            // Quick orientation helpers for parked cars where dashboard steel affects sensors
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = headingState.manualHeadingDegrees == null,
                    onClick = { QiblaHeadingTracker.setManualHeading(null) },
                    label = { Text(if (isThai) "Auto (GPS/เข็มทิศ)" else "Auto") }
                )
                FilterChip(
                    selected = false,
                    onClick = { QiblaHeadingTracker.nudgeManualHeading(-15f) },
                    label = { Text("-15°") }
                )
                FilterChip(
                    selected = false,
                    onClick = { QiblaHeadingTracker.nudgeManualHeading(+15f) },
                    label = { Text("+15°") }
                )
                listOf(
                    0f to if (isThai) "เหนือ (N)" else "Car N",
                    90f to if (isThai) "ออก (E)" else "Car E",
                    180f to if (isThai) "ใต้ (S)" else "Car S",
                    270f to if (isThai) "ตก (W)" else "Car W"
                ).forEach { (deg, lbl) ->
                    FilterChip(
                        selected = headingState.manualHeadingDegrees == deg,
                        onClick = { QiblaHeadingTracker.setManualHeading(deg) },
                        label = { Text(lbl) }
                    )
                }
            }
        }
    }
}

@Composable
private fun DuaSectionCard(
    strings: AppStrings,
    uiState: DashBridgeUiState
) {
    val context = LocalContext.current
    val items = DuaRepository.items
    val playingDuaId by DuaRepository.playingDuaId.collectAsStateWithLifecycle()
    val ambientWeatherCode = AmbientDashboardRepository.state.collectAsStateWithLifecycle().value.weatherCode
    var selectedId by remember {
        val nowLocal = LocalTime.now()
        mutableStateOf(
            DuaRepository.recommendedDuaId(
                hourOfDay = nowLocal.hour,
                minuteOfHour = nowLocal.minute,
                weatherCode = ambientWeatherCode
            )
        )
    }
    val selectedDua: DuaItem = items.firstOrNull { it.id == selectedId } ?: items.first()
    val isThai = uiState.language.code == "th"
    val isSpeaking = playingDuaId == selectedDua.id

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MuslimAutoColors.SurfaceBase,
        border = BorderStroke(1.dp, MuslimAutoColors.BorderSubtle)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.MenuBook,
                        contentDescription = null,
                        tint = MuslimAutoColors.AccentCyan,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = strings.dailyDuasTitle,
                        modifier = Modifier.semantics { heading() },
                        style = MaterialTheme.typography.titleSmall,
                        color = MuslimAutoColors.TextPrimary
                    )
                }

                FilledTonalButton(
                    onClick = {
                        DuaRepository.toggleSpeak(context, selectedDua, uiState.language)
                    },
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier.heightIn(min = 38.dp)
                ) {
                    Icon(
                        imageVector = if (isSpeaking) Icons.Rounded.Stop else Icons.AutoMirrored.Rounded.VolumeUp,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isSpeaking) strings.stopDuaBtn else strings.listenDuaBtn,
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items.forEach { dua ->
                    FilterChip(
                        selected = dua.id == selectedDua.id,
                        onClick = { selectedId = dua.id },
                        label = {
                            Text(
                                text = if (isThai) dua.titleTh else dua.titleEn,
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MuslimAutoColors.SurfaceBase,
                border = BorderStroke(1.dp, MuslimAutoColors.SurfaceInteractive)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = selectedDua.arabicText,
                        style = TextStyle(
                            fontFamily = AmiriFontFamily,
                            fontSize = 22.sp,
                            lineHeight = 38.sp,
                            fontWeight = FontWeight.Normal,
                            textDirection = TextDirection.Rtl
                        ),
                        color = MuslimAutoColors.TextPrimary,
                        textAlign = TextAlign.Right,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        text = selectedDua.transliteration,
                        style = MaterialTheme.typography.bodySmall,
                        color = MuslimAutoColors.TextSecondary
                    )
                    Text(
                        text = if (isThai) selectedDua.translationTh else selectedDua.translationEn,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MuslimAutoColors.TextPrimary
                    )
                }
            }
        }
    }
}

private fun weatherIconFor(code: Int): ImageVector = when {
    code == 0 -> Icons.Rounded.WbSunny
    code in listOf(1, 2, 3, 45, 48) -> Icons.Rounded.Cloud
    code in listOf(51, 53, 55, 56, 57, 61, 63, 65, 66, 67, 80, 81, 82) -> Icons.Rounded.WaterDrop
    code in listOf(95, 96, 99) -> Icons.Rounded.Thunderstorm
    else -> Icons.Rounded.WbSunny
}

@Composable
private fun weatherTintFor(code: Int): Color = when {
    code == 0 -> MuslimAutoColors.AccentCyan
    code in listOf(1, 2, 3, 45, 48) -> MuslimAutoColors.TextSecondary
    code in listOf(51, 53, 55, 56, 57, 61, 63, 65, 66, 67, 80, 81, 82) -> MuslimAutoColors.AccentCyan
    code in listOf(95, 96, 99) -> MuslimAutoColors.StatusRed
    else -> MuslimAutoColors.AccentCyan
}
