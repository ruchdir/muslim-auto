package com.ruchdir.muslimauto.ui

import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.Role
import android.app.Activity
import android.content.Intent
import android.speech.RecognizerIntent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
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
import androidx.compose.ui.unit.dp
import com.ruchdir.muslimauto.home.AyahQuery
import com.ruchdir.muslimauto.home.QuranSurahInfo
import com.ruchdir.muslimauto.ui.theme.MuslimAutoColors

private val SUGGESTIONS = listOf("ยาซีน", "2:255", "อายะกุรซี", "อัลมุลก์", "อัลกะฮ์ฟิ")

/** Surahs that [query] names, by number, Arabic, English or Thai. */
internal fun searchSurahs(surahs: List<QuranSurahInfo>, query: String): List<QuranSurahInfo> {
    val q = query.trim().lowercase()
    if (q.isEmpty()) return emptyList()
    val asked = AyahQuery.parse(q)?.surah
    return surahs.filter { s ->
        s.number == asked || s.number.toString() == q ||
            s.nameSimple.lowercase().contains(q) ||
            s.nameArabic.contains(q) ||
            s.meaningEn.lowercase().contains(q)
    }
}

/** The search page of the Qur'an: type or say a Surah, or an Ayah such as 2:255. */
@Composable
internal fun QuranSearchScreen(
    surahs: List<QuranSurahInfo>,
    isThai: Boolean,
    onPlaySurah: (Int) -> Unit,
    onPlayAyah: (Int, Int) -> Unit,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    var query by rememberSaveable { mutableStateOf("") }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    val speech = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()?.let { query = it }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onClose) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "ปิด", tint = MuslimAutoColors.TextPrimary)
            }
            TextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text(if (isThai) "ค้นหา เช่น ยาซีน หรือ 2:255" else "Search, e.g. Yasin or 2:255") },
                singleLine = true,
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = Color.Transparent,
                    unfocusedContainerColor = Color.Transparent,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent
                ),
                modifier = Modifier.weight(1f).focusRequester(focus)
            )
            IconButton(onClick = {
                val ask = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                    .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    .putExtra(RecognizerIntent.EXTRA_LANGUAGE, if (isThai) "th-TH" else "en-US")
                runCatching { speech.launch(ask) }.onFailure {
                    Toast.makeText(context, if (isThai) "เครื่องนี้ไม่มีระบบรับเสียง" else "No speech input", Toast.LENGTH_SHORT).show()
                }
            }) {
                Icon(Icons.Rounded.Mic, contentDescription = if (isThai) "พูดค้นหา" else "Speak", tint = MuslimAutoColors.TextPrimary)
            }
        }
        HorizontalDivider(color = MuslimAutoColors.BorderSubtle)

        val asked = AyahQuery.parse(query)
        val found = searchSurahs(surahs, query)
        LazyColumn(modifier = Modifier.weight(1f).fillMaxWidth()) {
            if (query.isBlank()) {
                item {
                    Text(
                        text = if (isThai) "ค้นหาบ่อย" else "Popular",
                        style = MaterialTheme.typography.titleSmall,
                        color = MuslimAutoColors.TextSecondary,
                        modifier = Modifier.semantics { heading() }.padding(16.dp)
                    )
                }
                items(SUGGESTIONS) { suggestion ->
                    SearchRow(Icons.Rounded.Search, suggestion) { query = suggestion }
                }
            }
            if (asked?.ayah != null) {
                item {
                    val name = surahs.firstOrNull { it.number == asked.surah }?.nameSimple.orEmpty()
                    val where = "$name ${asked.surah}:${asked.ayah}"
                    SearchRow(
                        Icons.Rounded.PlayArrow,
                        if (isThai) "ฟังจากอายะฮ์นี้ · $where" else "Play from here · $where"
                    ) { onPlayAyah(asked.surah, asked.ayah) }
                }
            }
            items(found, key = { it.number }) { surah ->
                SearchRow(Icons.Rounded.PlayArrow, "${surah.number}. ${surah.nameSimple} · ${surah.nameArabic}") {
                    onPlaySurah(surah.number)
                }
            }
            if (query.isNotBlank() && found.isEmpty() && asked?.ayah == null) {
                item {
                    Text(
                        text = if (isThai) "ไม่พบ ลองพิมพ์เลขซูเราะฮ์ หรือ 2:255" else "Nothing found. Try a number or 2:255",
                        color = MuslimAutoColors.TextSecondary,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun SearchRow(icon: androidx.compose.ui.graphics.vector.ImageVector, text: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick).padding(horizontal = 16.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = MuslimAutoColors.TextSecondary)
        Spacer(Modifier.width(16.dp))
        Text(text, style = MaterialTheme.typography.bodyLarge, color = MuslimAutoColors.TextPrimary)
    }
}
