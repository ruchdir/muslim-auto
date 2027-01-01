package com.ruchdir.muslimauto.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ruchdir.muslimauto.home.DuaItem
import com.ruchdir.muslimauto.home.DuaRepository
import com.ruchdir.muslimauto.state.AppLanguage
import com.ruchdir.muslimauto.ui.theme.AmiriFontFamily
import com.ruchdir.muslimauto.ui.theme.MuslimAutoColors

/** Arabic vowel marks and the small signs written over letters, left out when searching. */
private val ARABIC_MARKS = Regex("[\\u0610-\\u061A\\u064B-\\u065F\\u0670\\u06D6-\\u06ED]")

private fun plain(text: String) = text.lowercase().replace(ARABIC_MARKS, "")

/** The Du'as that [query] names, in either title, the Arabic, how it is said or what it means. */
internal fun searchDuas(duas: List<DuaItem>, query: String): List<DuaItem> {
    val q = plain(query.trim())
    if (q.isEmpty()) return duas
    return duas.filter { dua ->
        listOf(
            dua.titleTh, dua.titleEn, dua.arabicText, dua.transliteration, dua.translationTh, dua.translationEn
        ).any { q in plain(it) }
    }
}

/** The Du'a tab: every Du'a as a list, as the Qur'an tab lists its Surahs. Phone only. */
@Composable
internal fun DuaWorkspace(language: AppLanguage, topBarEnd: @Composable () -> Unit) {
    val context = LocalContext.current
    val isThai = language == AppLanguage.TH
    val playingId by DuaRepository.playingDuaId.collectAsStateWithLifecycle()
    var openId by rememberSaveable { mutableStateOf<String?>(null) }
    var isSearchOpen by rememberSaveable { mutableStateOf(false) }
    val speak: (DuaItem) -> Unit = { DuaRepository.toggleSpeak(context, it, language) }

    Column(modifier = Modifier.fillMaxSize()) {
        PhoneTopBar(
            title = if (isThai) "ดุอาอ์" else "Du'a",
            actions = {
                IconButton(onClick = { isSearchOpen = true }) {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = if (isThai) "ค้นหาดุอาอ์" else "Search Du'as",
                        tint = MuslimAutoColors.TextPrimary
                    )
                }
                topBarEnd()
            }
        )
        DuaList(
            duas = DuaRepository.items,
            isThai = isThai,
            playingId = playingId,
            onOpen = { openId = it.id },
            onSpeak = speak,
            modifier = Modifier.weight(1f)
        )
    }

    if (isSearchOpen) {
        ActivityOverlay(onDismiss = { isSearchOpen = false }) {
            DuaSearchPage(
                isThai = isThai,
                playingId = playingId,
                onOpen = { openId = it.id },
                onSpeak = speak,
                onClose = { isSearchOpen = false }
            )
        }
    }

    // Opened over the search page too, so that going back returns to what was found.
    DuaRepository.items.firstOrNull { it.id == openId }?.let { dua ->
        ActivityOverlay(onDismiss = { openId = null }) {
            DuaDetailPage(
                dua = dua,
                isThai = isThai,
                isSpeaking = playingId == dua.id,
                onSpeak = { speak(dua) },
                onClose = { openId = null }
            )
        }
    }
}

@Composable
private fun DuaList(
    duas: List<DuaItem>,
    isThai: Boolean,
    playingId: String?,
    onOpen: (DuaItem) -> Unit,
    onSpeak: (DuaItem) -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(modifier = modifier.fillMaxWidth()) {
        items(duas, key = { it.id }) { dua ->
            val isPlaying = playingId == dua.id
            val title = if (isThai) dua.titleTh else dua.titleEn
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(if (isPlaying) MuslimAutoColors.SurfaceInteractive else MuslimAutoColors.SurfaceBase)
                    .clickable(role = Role.Button) { onOpen(dua) }
                    .padding(start = 12.dp, end = 4.dp, top = 12.dp, bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // The number in the full list, so a Du'a keeps it while searching.
                Text(
                    text = "${DuaRepository.items.indexOf(dua) + 1}",
                    style = MaterialTheme.typography.titleLarge,
                    color = MuslimAutoColors.TextPrimary,
                    modifier = Modifier.width(40.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MuslimAutoColors.TextPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (isThai) dua.translationTh else dua.translationEn,
                        style = MaterialTheme.typography.bodySmall,
                        color = MuslimAutoColors.TextSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(onClick = { onSpeak(dua) }) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Rounded.Stop else Icons.AutoMirrored.Rounded.VolumeUp,
                        contentDescription = when {
                            isPlaying -> if (isThai) "หยุด $title" else "Stop $title"
                            else -> if (isThai) "ฟัง $title" else "Listen to $title"
                        },
                        tint = MuslimAutoColors.AccentCyan
                    )
                }
            }
            HorizontalDivider(color = MuslimAutoColors.BorderSubtle)
        }
    }
}

@Composable
private fun DuaSearchPage(
    isThai: Boolean,
    playingId: String?,
    onOpen: (DuaItem) -> Unit,
    onSpeak: (DuaItem) -> Unit,
    onClose: () -> Unit
) {
    var query by rememberSaveable { mutableStateOf("") }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }

    Column(modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onClose) {
                Icon(
                    Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = if (isThai) "ปิด" else "Close",
                    tint = MuslimAutoColors.TextPrimary
                )
            }
            TextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text(if (isThai) "ค้นหา เช่น ออกจากบ้าน" else "Search, e.g. travel") },
                singleLine = true,
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = Color.Transparent,
                    unfocusedContainerColor = Color.Transparent,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent
                ),
                modifier = Modifier.weight(1f).focusRequester(focus)
            )
            if (query.isNotEmpty()) {
                IconButton(onClick = { query = "" }) {
                    Icon(
                        Icons.Rounded.Clear,
                        contentDescription = if (isThai) "ล้าง" else "Clear",
                        tint = MuslimAutoColors.TextPrimary
                    )
                }
            }
        }
        HorizontalDivider(color = MuslimAutoColors.BorderSubtle)

        val found = searchDuas(DuaRepository.items, query)
        if (found.isEmpty()) {
            Text(
                text = if (isThai) "ไม่พบดุอาอ์ ลองคำอื่น" else "No Du'a found. Try another word",
                color = MuslimAutoColors.TextSecondary,
                modifier = Modifier.padding(16.dp)
            )
        } else {
            DuaList(
                duas = found,
                isThai = isThai,
                playingId = playingId,
                onOpen = onOpen,
                onSpeak = onSpeak,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun DuaDetailPage(
    dua: DuaItem,
    isThai: Boolean,
    isSpeaking: Boolean,
    onSpeak: () -> Unit,
    onClose: () -> Unit
) {
    Column(modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onClose) {
                Icon(
                    Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = if (isThai) "กลับ" else "Back",
                    tint = MuslimAutoColors.TextPrimary
                )
            }
            Text(
                text = if (isThai) dua.titleTh else dua.titleEn,
                modifier = Modifier.weight(1f).semantics { heading() }.padding(vertical = 12.dp, horizontal = 4.dp),
                style = MaterialTheme.typography.titleLarge,
                color = MuslimAutoColors.TextPrimary
            )
        }
        HorizontalDivider(color = MuslimAutoColors.BorderSubtle)
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            DuaText(dua = dua, isThai = isThai, large = true)
        }
        Button(
            onClick = onSpeak,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp).heightIn(min = 52.dp),
            shape = RoundedCornerShape(8.dp)
        ) {
            Icon(
                imageVector = if (isSpeaking) Icons.Rounded.Stop else Icons.AutoMirrored.Rounded.VolumeUp,
                contentDescription = null,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                if (isSpeaking) {
                    if (isThai) "หยุด" else "Stop"
                } else {
                    if (isThai) "ฟังดุอาอ์" else "Listen"
                }
            )
        }
    }
}

/** A Du'a as it is read: the Arabic, how to say it, and what it means. */
@Composable
internal fun DuaText(dua: DuaItem, isThai: Boolean, large: Boolean = false) {
    Text(
        text = dua.arabicText,
        style = TextStyle(
            fontFamily = AmiriFontFamily,
            fontSize = if (large) 30.sp else 22.sp,
            lineHeight = if (large) 54.sp else 38.sp,
            textDirection = TextDirection.Rtl
        ),
        color = MuslimAutoColors.TextPrimary,
        textAlign = TextAlign.Right,
        modifier = Modifier.fillMaxWidth()
    )
    Text(
        text = dua.transliteration,
        style = if (large) MaterialTheme.typography.bodyLarge else MaterialTheme.typography.bodySmall,
        color = MuslimAutoColors.TextSecondary
    )
    Text(
        text = if (isThai) dua.translationTh else dua.translationEn,
        style = if (large) MaterialTheme.typography.bodyLarge else MaterialTheme.typography.bodyMedium,
        color = MuslimAutoColors.TextPrimary
    )
}
