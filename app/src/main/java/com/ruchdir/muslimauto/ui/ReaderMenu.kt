package com.ruchdir.muslimauto.ui

import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.selection.selectable
import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.ruchdir.muslimauto.home.QuranReciter
import com.ruchdir.muslimauto.ui.theme.MuslimAutoColors

/** What the reading page shows, kept from one opening to the next. */
internal data class ReaderView(
    val arabic: Boolean = true,
    val wordByWord: Boolean = true,
    val translation: Boolean = true,
    val tafsir: Boolean = false,
    val textScale: Float = 1f
) {
    fun save(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putBoolean("arabic", arabic)
            .putBoolean("words", wordByWord)
            .putBoolean("translation", translation)
            .putBoolean("tafsir", tafsir)
            .putFloat("scale", textScale)
            .apply()
    }

    companion object {
        private const val PREFS = "reader_view"

        fun load(context: Context): ReaderView {
            val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            return ReaderView(
                arabic = prefs.getBoolean("arabic", true),
                wordByWord = prefs.getBoolean("words", true),
                translation = prefs.getBoolean("translation", true),
                tafsir = prefs.getBoolean("tafsir", false),
                textScale = prefs.getFloat("scale", 1f)
            )
        }
    }
}

/** The menu at the side of the reading page: what to show, how large, and who recites. */
@Composable
internal fun ReaderMenu(
    view: ReaderView,
    isThai: Boolean,
    hasTafsir: Boolean,
    reciters: List<QuranReciter>,
    selectedReciterId: String,
    onChange: (ReaderView) -> Unit,
    onSelectReciter: (String) -> Unit,
    onTafsirAudio: () -> Unit,
    onClose: () -> Unit
) {
    BackHandler(onBack = onClose)
    Box(modifier = Modifier.fillMaxSize()) {
        // Tapping beside the menu closes it, and nothing underneath is touched.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0x99000000))
                .semantics { contentDescription = if (isThai) "ปิดเมนู" else "Close menu" }
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    role = Role.Button,
                    onClick = onClose
                )
        )
        Surface(
            color = MuslimAutoColors.SurfaceBase,
            modifier = Modifier.align(Alignment.CenterEnd).width(300.dp).fillMaxHeight()
        ) {
            Column(
                modifier = Modifier
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                Heading(if (isThai) "แสดง" else "Show")
                Check(if (isThai) "ภาษาอาหรับ" else "Arabic", view.arabic) { onChange(view.copy(arabic = it)) }
                Check(
                    if (isThai) "ความหมายทีละคำ (อังกฤษ)" else "Word by word",
                    view.wordByWord,
                    enabled = view.arabic
                ) { onChange(view.copy(wordByWord = it)) }
                Check(if (isThai) "คำแปล" else "Translation", view.translation) { onChange(view.copy(translation = it)) }
                Check(
                    if (isThai) "ตัฟซีร อิบนุกะษีร" else "Tafsir Ibn Kathir",
                    view.tafsir && hasTafsir,
                    enabled = hasTafsir
                ) { onChange(view.copy(tafsir = it)) }
                if (!hasTafsir) {
                    Text(
                        text = if (isThai) "ตัฟซีรมีเฉพาะซูเราะฮ์ 78–114" else "Tafsir covers Surahs 78–114 only",
                        style = MaterialTheme.typography.bodySmall,
                        color = MuslimAutoColors.TextSecondary
                    )
                }
                TextButton(onClick = onTafsirAudio) {
                    Text(if (isThai) "ดาวน์โหลดเสียงตัฟซีร" else "Download Tafsir audio")
                }
                HorizontalDivider(color = MuslimAutoColors.BorderSubtle)

                Heading(if (isThai) "ขนาดอักษร" else "Text size")
                Slider(
                    modifier = Modifier.semantics { contentDescription = if (isThai) "ขนาดอักษร" else "Text size" },
                    value = view.textScale,
                    onValueChange = { onChange(view.copy(textScale = it)) },
                    valueRange = 0.8f..1.6f,
                    steps = 7
                )
                HorizontalDivider(color = MuslimAutoColors.BorderSubtle)

                Heading(if (isThai) "ผู้อ่าน" else "Reciter")
                reciters.forEach { reciter ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .selectable(selected = reciter.id == selectedReciterId, role = Role.RadioButton) {
                                onSelectReciter(reciter.id)
                            }
                            .heightIn(min = 48.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = reciter.id == selectedReciterId,
                            onClick = null,
                            modifier = Modifier.padding(horizontal = 12.dp)
                        )
                        Text(if (isThai) reciter.nameTh else reciter.nameEn, color = MuslimAutoColors.TextPrimary)
                    }
                }
            }
        }
    }
}

@Composable
private fun Heading(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        color = MuslimAutoColors.TextSecondary,
        modifier = Modifier.semantics { heading() }.padding(vertical = 8.dp)
    )
}

@Composable
private fun Check(label: String, checked: Boolean, enabled: Boolean = true, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(value = checked, enabled = enabled, role = Role.Checkbox, onValueChange = onChange)
            .heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Checkbox(
            checked = checked,
            onCheckedChange = null,
            enabled = enabled,
            modifier = Modifier.padding(horizontal = 12.dp)
        )
        Text(label, color = if (enabled) MuslimAutoColors.TextPrimary else MuslimAutoColors.TextSecondary)
    }
}
