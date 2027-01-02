package com.ruchdir.muslimauto.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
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
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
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
import androidx.compose.runtime.key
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
import com.ruchdir.muslimauto.home.DuaCategory
import com.ruchdir.muslimauto.home.DuaItem
import com.ruchdir.muslimauto.home.DuaLibraryRepository
import com.ruchdir.muslimauto.home.DuaLibraryState
import com.ruchdir.muslimauto.home.DuaRepository
import com.ruchdir.muslimauto.state.AppLanguage
import com.ruchdir.muslimauto.ui.theme.AmiriFontFamily
import com.ruchdir.muslimauto.ui.theme.MuslimAutoColors

/** Arabic vowel marks and the small signs written over letters, left out when searching. */
private val ARABIC_MARKS = Regex("[\\u0610-\\u061A\\u064B-\\u065F\\u0670\\u06D6-\\u06ED]")

private fun plain(text: String) = text.lowercase().replace(ARABIC_MARKS, "")

/**
 * The Du'as that [query] names. Every word typed must be found somewhere: in a title, the Arabic,
 * how it is said, what it means, where it is from, or the group it is in and that group's words.
 */
internal fun searchDuas(
    duas: List<DuaItem>,
    query: String,
    categories: List<DuaCategory> = emptyList()
): List<DuaItem> {
    val words = plain(query).split(Regex("\\s+")).filter { it.isNotEmpty() }
    if (words.isEmpty()) return duas
    val byId = categories.associateBy { it.id }
    return duas.filter { dua ->
        val group = byId[dua.categoryId]
        val text = plain(
            listOf(
                dua.titleTh, dua.titleEn, dua.arabicText, dua.transliteration, dua.translationTh,
                dua.translationEn, dua.reference, group?.nameTh, group?.nameEn, group?.words
            ).joinToString("\n") { it.orEmpty() }
        )
        words.all { it in text }
    }
}

/** A heading and what is under it. */
internal data class DuaGroup(val id: String, val nameTh: String, val nameEn: String, val duas: List<DuaItem>)

private const val DAILY = "daily"
private const val ALL = "all"

/** The Du'as read aloud in the app's own voice first, then the collection, group by group. */
internal fun duaGroups(daily: List<DuaItem>, library: DuaLibraryState): List<DuaGroup> {
    val rest = library.duas.groupBy { it.categoryId }
    return listOf(DuaGroup(DAILY, "ประจำวัน", "Daily", daily)) + library.categories.mapNotNull { category ->
        rest[category.id]?.let { DuaGroup(category.id, category.nameTh, category.nameEn, it) }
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
    var filter by rememberSaveable { mutableStateOf(ALL) }
    val library by DuaLibraryRepository.state.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { DuaLibraryRepository.load(context) }
    val groups = duaGroups(DuaRepository.items, library)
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
        if (groups.size > 1) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val choices = listOf(ALL to if (isThai) "ทั้งหมด" else "All") +
                    groups.map { it.id to if (isThai) it.nameTh else it.nameEn }
                choices.forEach { (id, name) ->
                    FilterChip(selected = filter == id, onClick = { filter = id }, label = { Text(name) })
                }
            }
        }
        // A new list for each choice, so that it starts at its top.
        key(filter) {
            DuaList(
                groups = groups.filter { filter == ALL || it.id == filter }.ifEmpty { groups },
                isThai = isThai,
                playingId = playingId,
                onOpen = { openId = it.id },
                onSpeak = speak,
                modifier = Modifier.weight(1f)
            ) {
                LibraryStatus(library = library, isThai = isThai) { DuaLibraryRepository.load(context) }
            }
        }
    }

    if (isSearchOpen) {
        ActivityOverlay(onDismiss = { isSearchOpen = false }) {
            DuaSearchPage(
                library = library,
                isThai = isThai,
                playingId = playingId,
                onOpen = { openId = it.id },
                onSpeak = speak,
                onClose = { isSearchOpen = false }
            )
        }
    }

    // Opened over the search page too, so that going back returns to what was found.
    (DuaRepository.items + library.duas).firstOrNull { it.id == openId }?.let { dua ->
        ActivityOverlay(onDismiss = { openId = null }) {
            DuaDetailPage(
                dua = dua,
                category = library.categories.firstOrNull { it.id == dua.categoryId },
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
    groups: List<DuaGroup>,
    isThai: Boolean,
    playingId: String?,
    onOpen: (DuaItem) -> Unit,
    onSpeak: (DuaItem) -> Unit,
    modifier: Modifier = Modifier,
    footer: @Composable () -> Unit = {}
) {
    LazyColumn(modifier = modifier.fillMaxWidth()) {
        groups.forEach { group ->
            item(key = "group_${group.id}") {
                Text(
                    text = if (isThai) group.nameTh else group.nameEn,
                    style = MaterialTheme.typography.titleSmall,
                    color = MuslimAutoColors.AccentCyan,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 12.dp, top = 16.dp, bottom = 8.dp)
                        .semantics { heading() }
                )
            }
            itemsIndexed(group.duas, key = { _, dua -> dua.id }) { index, dua ->
                DuaRow(
                    // The place in its group, so a Du'a keeps its number in every list.
                    number = index + 1,
                    dua = dua,
                    isThai = isThai,
                    isPlaying = playingId == dua.id,
                    onOpen = onOpen,
                    onSpeak = onSpeak
                )
            }
        }
        item(key = "footer") { footer() }
    }
}

@Composable
private fun DuaRow(
    number: Int,
    dua: DuaItem,
    isThai: Boolean,
    isPlaying: Boolean,
    onOpen: (DuaItem) -> Unit,
    onSpeak: (DuaItem) -> Unit
) {
    val title = if (isThai) dua.titleTh else dua.titleEn
    val other = if (isThai) dua.titleEn else dua.titleTh
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(if (isPlaying) MuslimAutoColors.SurfaceInteractive else MuslimAutoColors.SurfaceBase)
            .clickable(role = Role.Button) { onOpen(dua) }
            .padding(start = 12.dp, end = 4.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = "$number",
            style = MaterialTheme.typography.titleLarge,
            color = MuslimAutoColors.TextPrimary,
            modifier = Modifier.widthIn(min = 40.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MuslimAutoColors.TextPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (other != title) {
                Text(
                    text = other,
                    style = MaterialTheme.typography.bodySmall,
                    color = MuslimAutoColors.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = meaning(dua, isThai),
                style = MaterialTheme.typography.bodySmall,
                color = MuslimAutoColors.TextSecondary,
                maxLines = 1,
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

/** What it means in the language chosen, or in the other where that one has none. */
private fun meaning(dua: DuaItem, isThai: Boolean): String =
    if (isThai) dua.translationTh.ifBlank { dua.translationEn } else dua.translationEn.ifBlank { dua.translationTh }

/** Under the list: where the collection is from, or that it is on its way or did not come. */
@Composable
private fun LibraryStatus(library: DuaLibraryState, isThai: Boolean, onRetry: () -> Unit) {
    fun t(th: String, en: String) = if (isThai) th else en
    Column(
        modifier = Modifier.fillMaxWidth().padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        when {
            library.loading -> CircularProgressIndicator()
            library.failed -> {
                Text(
                    t(
                        "โหลดดุอาอ์เพิ่มไม่ได้ ครั้งแรกต้องต่ออินเทอร์เน็ต",
                        "Could not load more Du'as. The first time needs the internet."
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MuslimAutoColors.TextPrimary,
                    textAlign = TextAlign.Center
                )
                Button(onClick = onRetry) { Text(t("ลองใหม่", "Try again")) }
            }
            library.duas.isNotEmpty() -> Text(
                libraryCredit(isThai),
                style = MaterialTheme.typography.bodySmall,
                color = MuslimAutoColors.TextSecondary,
                textAlign = TextAlign.Center
            )
        }
    }
}

private fun libraryCredit(isThai: Boolean) = if (isThai) {
    "ตัวบทและอังกฤษจาก UmmahAPI (ummahapi.com) คำแปลไทยโดย AI ยังไม่ได้ตรวจ"
} else {
    "Text and English from UmmahAPI (ummahapi.com). Thai translated by AI, not reviewed."
}

@Composable
private fun DuaSearchPage(
    library: DuaLibraryState,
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
                placeholder = { Text(if (isThai) "ค้นหา เช่น เดินทาง ฝน ป่วย" else "Search, e.g. travel, rain") },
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

        // Searched group by group, so that what is found stays under its heading.
        val found = duaGroups(DuaRepository.items, library)
            .map { it.copy(duas = searchDuas(it.duas, query, library.categories)) }
            .filter { it.duas.isNotEmpty() }
        if (found.isEmpty()) {
            Text(
                text = if (isThai) "ไม่พบดุอาอ์ ลองคำอื่น" else "No Du'a found. Try another word",
                color = MuslimAutoColors.TextSecondary,
                modifier = Modifier.padding(16.dp)
            )
        } else {
            DuaList(
                groups = found,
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
    category: DuaCategory?,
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
            val about = listOfNotNull(
                category?.let { if (isThai) it.nameTh else it.nameEn },
                dua.repeat.takeIf { it > 1 }?.let { if (isThai) "อ่าน $it ครั้ง" else "Say $it times" }
            )
            if (about.isNotEmpty()) {
                Text(
                    text = about.joinToString(" · "),
                    style = MaterialTheme.typography.labelLarge,
                    color = MuslimAutoColors.AccentCyan
                )
            }
            val note = if (isThai) dua.noteTh.ifBlank { dua.noteEn } else dua.noteEn
            if (note.isNotBlank()) {
                Text(
                    text = (if (isThai) "หมายเหตุ: " else "Note: ") + note,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MuslimAutoColors.TextPrimary,
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MuslimAutoColors.SurfaceInteractive, RoundedCornerShape(8.dp))
                        .padding(12.dp)
                )
            }
            DuaText(dua = dua, isThai = isThai, large = true)
            if (dua.reference.isNotBlank()) {
                Text(
                    text = (if (isThai) "ที่มา: " else "Source: ") + dua.reference,
                    style = MaterialTheme.typography.bodySmall,
                    color = MuslimAutoColors.TextSecondary
                )
            }
            if (category != null && dua.id !in DuaRepository.items.map { it.id }) {
                Text(
                    text = libraryCredit(isThai),
                    style = MaterialTheme.typography.bodySmall,
                    color = MuslimAutoColors.TextSecondary
                )
            }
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
    val primary = meaning(dua, isThai)
    Text(
        text = primary,
        style = if (large) MaterialTheme.typography.bodyLarge else MaterialTheme.typography.bodyMedium,
        color = MuslimAutoColors.TextPrimary
    )
    // The other language, smaller, under the one chosen.
    val other = meaning(dua, !isThai)
    if (large && other != primary) {
        Text(
            text = other,
            style = MaterialTheme.typography.bodySmall,
            color = MuslimAutoColors.TextSecondary
        )
    }
}
