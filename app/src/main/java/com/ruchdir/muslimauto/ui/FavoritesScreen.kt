package com.ruchdir.muslimauto.ui

import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ruchdir.muslimauto.R
import com.ruchdir.muslimauto.home.FavoritesPlayer
import com.ruchdir.muslimauto.home.QuranRepository
import com.ruchdir.muslimauto.ui.theme.MuslimAutoColors

private val FavoriteArabic = FontFamily(Font(R.font.amiri_quran_regular))

/** The hearted Ayahs: tap one to hear the list from there. */
@Composable
internal fun FavoritesScreen(isThai: Boolean, onClose: () -> Unit) {
    val context = LocalContext.current
    val quran by QuranRepository.state.collectAsState()
    val playback by FavoritesPlayer.state.collectAsState()
    val ayahs = remember(quran.bookmarks) { QuranRepository.favorites(context) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onClose) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "ปิด", tint = MuslimAutoColors.TextPrimary)
            }
            Text(
                text = (if (isThai) "อายะฮ์ที่ชอบ" else "Favourite ayahs") + " (${ayahs.size})",
                modifier = Modifier.semantics { heading() },
                style = MaterialTheme.typography.titleLarge,
                color = MuslimAutoColors.TextPrimary
            )
        }
        if (ayahs.isEmpty()) {
            Text(
                text = if (isThai) {
                    "ยังไม่มีอายะฮ์ที่ชอบ กดรูปหัวใจในหน้าอ่านเพื่อเพิ่ม"
                } else {
                    "No favourites yet. Press the heart on the reading page."
                },
                color = MuslimAutoColors.TextSecondary,
                modifier = Modifier.weight(1f).padding(16.dp)
            )
        } else {
            LazyColumn(modifier = Modifier.weight(1f)) {
                itemsIndexed(ayahs, key = { _, ayah -> ayah.verseKey }) { index, ayah ->
                    val current = ayah.verseKey == playback.verseKey
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(role = Role.Button) { FavoritesPlayer.play(context, ayahs, index) }
                            .padding(vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "${ayah.surahNameEn} ${ayah.verseKey}",
                                style = MaterialTheme.typography.labelLarge,
                                color = if (current) MuslimAutoColors.Gold else MuslimAutoColors.TextSecondary,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(onClick = {
                                if (current) FavoritesPlayer.stop()
                                QuranRepository.toggleBookmark(context, ayah)
                            }) {
                                Icon(
                                    Icons.Rounded.Favorite,
                                    contentDescription = if (isThai) "เอาออก" else "Remove",
                                    tint = MuslimAutoColors.StatusRed
                                )
                            }
                        }
                        Text(
                            text = ayah.arabicUthmani,
                            style = TextStyle(
                                fontFamily = FavoriteArabic,
                                fontSize = 26.sp,
                                lineHeight = 50.sp,
                                textAlign = TextAlign.Right,
                                textDirection = TextDirection.Rtl
                            ),
                            color = if (current) MuslimAutoColors.Gold else MuslimAutoColors.TextPrimary,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Text(
                            text = if (isThai) ayah.translationTh.ifBlank { ayah.translationEn }
                            else ayah.translationEn.ifBlank { ayah.translationTh },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MuslimAutoColors.TextPrimary
                        )
                    }
                    HorizontalDivider(color = MuslimAutoColors.BorderSubtle)
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                IconButton(onClick = { FavoritesPlayer.previous() }) {
                    Icon(Icons.Rounded.SkipPrevious, contentDescription = if (isThai) "ก่อนหน้า" else "Previous", tint = MuslimAutoColors.TextPrimary)
                }
                IconButton(onClick = {
                    if (playback.verseKey != null) FavoritesPlayer.togglePause()
                    else FavoritesPlayer.play(context, ayahs)
                }) {
                    Icon(
                        if (playback.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (isThai) "เล่นรายการที่ชอบ" else "Play favourites",
                        tint = MuslimAutoColors.TextPrimary
                    )
                }
                IconButton(onClick = { FavoritesPlayer.next() }) {
                    Icon(Icons.Rounded.SkipNext, contentDescription = if (isThai) "ถัดไป" else "Next", tint = MuslimAutoColors.TextPrimary)
                }
            }
        }
    }
}
