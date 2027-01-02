package com.ruchdir.muslimauto.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ruchdir.muslimauto.home.AllahName
import com.ruchdir.muslimauto.home.AsmaulHusnaRepository
import com.ruchdir.muslimauto.home.AsmaulHusnaThai
import com.ruchdir.muslimauto.ui.theme.AmiriFontFamily
import com.ruchdir.muslimauto.ui.theme.MuslimAutoColors

/** The 99 names of Allah, each with its Thai and English meaning; a press shows the longer one. */
@Composable
internal fun AsmaulHusnaPage(isThai: Boolean, onClose: () -> Unit) {
    fun t(th: String, en: String) = if (isThai) th else en
    val context = LocalContext.current
    val state by AsmaulHusnaRepository.state.collectAsState()
    LaunchedEffect(Unit) { AsmaulHusnaRepository.load(context) }

    Column(modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onClose) {
                Icon(
                    Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = t("กลับ", "Back"),
                    tint = MuslimAutoColors.TextPrimary
                )
            }
            Text(
                text = t("99 พระนามของอัลลอฮ์", "99 Names of Allah"),
                modifier = Modifier.weight(1f).semantics { heading() }.padding(vertical = 12.dp, horizontal = 4.dp),
                style = MaterialTheme.typography.titleLarge,
                color = MuslimAutoColors.TextPrimary
            )
        }
        HorizontalDivider(color = MuslimAutoColors.BorderSubtle)

        when {
            state.names.isNotEmpty() -> LazyColumn(modifier = Modifier.weight(1f).fillMaxWidth()) {
                item {
                    Text(
                        text = t(
                            "อาหรับและอังกฤษจาก UmmahAPI (ummahapi.com) ความหมายไทยแปลโดย AI ยังไม่ได้ตรวจ",
                            "Arabic and English from UmmahAPI (ummahapi.com). Thai meanings translated by AI, not reviewed."
                        ),
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                        style = MaterialTheme.typography.bodySmall,
                        color = MuslimAutoColors.TextSecondary
                    )
                    HorizontalDivider(color = MuslimAutoColors.BorderSubtle)
                }
                items(state.names, key = { it.number }) { name -> NameRow(name, isThai) }
            }

            else -> Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                if (state.failed) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = t(
                                "โหลดไม่ได้ ครั้งแรกต้องต่ออินเทอร์เน็ต",
                                "Could not load. The first time needs the internet."
                            ),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MuslimAutoColors.TextPrimary,
                            textAlign = TextAlign.Center
                        )
                        Button(onClick = { AsmaulHusnaRepository.load(context) }) {
                            Text(t("ลองใหม่", "Try again"))
                        }
                    }
                } else {
                    CircularProgressIndicator()
                }
            }
        }
    }
}

@Composable
private fun NameRow(name: AllahName, isThai: Boolean) {
    var open by rememberSaveable(name.number) { mutableStateOf(false) }
    val longer = name.meaning.isNotBlank()
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(
                enabled = longer,
                onClickLabel = if (isThai) "คำอธิบายภาษาอังกฤษ" else "Longer meaning"
            ) { open = !open }
            .semantics {
                if (longer) {
                    stateDescription = when {
                        open -> if (isThai) "เปิดอยู่" else "Expanded"
                        else -> if (isThai) "ปิดอยู่" else "Collapsed"
                    }
                }
            }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = name.number.toString(),
                modifier = Modifier.widthIn(min = 28.dp),
                style = MaterialTheme.typography.titleMedium,
                color = MuslimAutoColors.TextSecondary
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = name.transliteration,
                    style = MaterialTheme.typography.titleMedium,
                    color = MuslimAutoColors.TextPrimary
                )
                // Both languages, the one the person chose first and brighter.
                val thai = AsmaulHusnaThai.meaning(name.number, name.arabic)
                val meanings = if (isThai) listOfNotNull(thai, name.english) else listOfNotNull(name.english, thai)
                meanings.forEachIndexed { index, text ->
                    Text(
                        text = text,
                        style = if (index == 0) MaterialTheme.typography.bodyLarge else MaterialTheme.typography.bodySmall,
                        color = if (index == 0) MuslimAutoColors.TextPrimary else MuslimAutoColors.TextSecondary
                    )
                }
            }
            Text(
                text = name.arabic,
                modifier = Modifier.widthIn(max = 140.dp),
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontFamily = AmiriFontFamily,
                    lineHeight = 44.sp,
                    textDirection = TextDirection.Rtl
                ),
                color = MuslimAutoColors.TextPrimary,
                textAlign = TextAlign.End
            )
        }
        if (open) {
            Text(
                text = name.meaning,
                modifier = Modifier.padding(start = 60.dp, end = 20.dp, bottom = 12.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = MuslimAutoColors.TextSecondary
            )
        }
        HorizontalDivider(color = MuslimAutoColors.BorderSubtle)
    }
}
