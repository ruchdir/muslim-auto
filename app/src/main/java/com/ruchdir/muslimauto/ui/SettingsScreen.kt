package com.ruchdir.muslimauto.ui

import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Mosque
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ruchdir.muslimauto.state.CarAppearance
import com.ruchdir.muslimauto.ui.theme.MuslimAutoColors

/** One screen of settings. The list on the first screen follows [group] and then this order. */
internal enum class SettingsPage(
    val thTitle: String,
    val enTitle: String,
    val thAbout: String,
    val enAbout: String,
    val icon: ImageVector,
    val group: Int
) {
    LOOK("ภาษาและธีม", "Language & theme", "ภาษา มืดหรือสว่าง ชื่อเมนู", "Language, dark or light, menu names", Icons.Rounded.Language, 0),
    CAR("เมนูและหน้าจอรถ", "Car menus & screen", "กระจกใส หรี่แสงกลางคืน", "Glass menus, night dimmer", Icons.Rounded.DirectionsCar, 0),
    DRIVING("การขับขี่", "Driving", "ความเร็ว ล็อกภาพขณะรถวิ่ง", "Speed, picture lock while moving", Icons.Rounded.Speed, 1),
    VOICE("คำสั่งเสียง", "Voice", "คำปลุกและการฟังคำสั่ง", "Wake word and listening", Icons.Rounded.Mic, 1),
    WEB("YouTube", "YouTube", "บล็อกโฆษณา วิดีโอจอเล็ก", "Ad block, floating video", Icons.Rounded.Public, 1),
    PRAYER("ละหมาดและดุอาอ์", "Prayer & Du'a", "อะซาน เสียงอ่าน แจ้งเตือนบนจอรถ", "Adhan, voices, alerts on the car", Icons.Rounded.Mosque, 2),
    SYSTEM("สำรองข้อมูลและอัปเดต", "Backup & updates", "ย้ายข้อมูล และตรวจเวอร์ชันใหม่", "Move your data, check for a new version", Icons.Rounded.Backup, 3);

    fun title(isThai: Boolean) = if (isThai) thTitle else enTitle
}

/**
 * Settings as a short list of topics, each opening its own screen, instead of one long sheet.
 * [content] draws the cards of the topic that is open.
 */
@Composable
internal fun SettingsScreen(
    title: String,
    isThai: Boolean,
    onOpenAndroidAutoGuide: () -> Unit,
    onDismiss: () -> Unit,
    content: @Composable (SettingsPage) -> Unit
) {
    var openPage by rememberSaveable { mutableStateOf<SettingsPage?>(null) }
    Dialog(
        onDismissRequest = { if (openPage == null) onDismiss() else openPage = null },
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        SettingsFrame(
            title = title,
            isThai = isThai,
            page = openPage,
            onOpen = { openPage = it },
            onBack = { if (openPage == null) onDismiss() else openPage = null },
            onOpenAndroidAutoGuide = onOpenAndroidAutoGuide,
            content = content
        )
    }
}

@Composable
internal fun SettingsFrame(
    title: String,
    isThai: Boolean,
    page: SettingsPage?,
    onOpen: (SettingsPage) -> Unit,
    onBack: () -> Unit,
    onOpenAndroidAutoGuide: () -> Unit,
    content: @Composable (SettingsPage) -> Unit
) {
    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(modifier = Modifier.safeDrawingPadding()) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = if (isThai) "กลับ" else "Back"
                    )
                }
                Text(
                    text = page?.title(isThai) ?: title,
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.semantics { heading() }.padding(start = 4.dp)
                )
            }
            // A fresh scroll position for every screen.
            val scroll = remember(page) { androidx.compose.foundation.ScrollState(0) }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(scroll)
                    .padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                if (page == null) {
                    SettingsPage.entries.groupBy { it.group }.values.forEach { pages ->
                        SettingsGroup {
                            pages.forEachIndexed { index, entry ->
                                if (index > 0) SettingsDivider()
                                SettingsLink(
                                    icon = entry.icon,
                                    title = entry.title(isThai),
                                    about = if (isThai) entry.thAbout else entry.enAbout,
                                    onClick = { onOpen(entry) }
                                )
                            }
                        }
                    }
                    SettingsGroup {
                        SettingsLink(
                            icon = Icons.AutoMirrored.Rounded.HelpOutline,
                            title = if (isThai) "แอปไม่ขึ้นใน Android Auto" else "App missing from Android Auto",
                            about = if (isThai) "วิธีติดตั้งให้แสดงบนจอรถ" else "How to install so the car shows it",
                            onClick = onOpenAndroidAutoGuide
                        )
                    }
                } else {
                    content(page)
                }
            }
        }
    }
}

@Composable
private fun SettingsGroup(content: @Composable () -> Unit) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MuslimAutoColors.SurfaceBase,
        border = BorderStroke(1.dp, MuslimAutoColors.BorderSubtle)
    ) {
        Column { content() }
    }
}

@Composable
private fun SettingsDivider() {
    HorizontalDivider(color = MuslimAutoColors.BorderSubtle, modifier = Modifier.padding(start = 54.dp))
}

@Composable
private fun SettingsLink(icon: ImageVector, title: String, about: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 68.dp)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(24.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(
                about,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Icon(
            Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun SettingsToggle(title: String, about: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(value = checked, role = Role.Switch, onValueChange = onChange)
            .heightIn(min = 68.dp)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(
                about,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        // The row is the switch, so it is read and focused once.
        Switch(checked = checked, onCheckedChange = null)
    }
}

/** One choice for the bottom bar of the phone and the side menu of the car. */
@Composable
internal fun MenuNameSetting(isThai: Boolean) {
    val appearance by CarAppearance.state.collectAsStateWithLifecycle()
    SettingsGroup {
        SettingsToggle(
            title = if (isThai) "แสดงชื่อใต้ไอคอนเมนู" else "Names under menu icons",
            about = if (isThai) "ใช้ทั้งบนมือถือและจอรถ ปิดไว้จะเห็นเฉพาะไอคอน" else "On the phone and the car. Off shows icons only",
            checked = appearance.showMenuLabels,
            onChange = CarAppearance::setShowMenuLabels
        )
    }
}

/** Switches for the look of the car menus. */
@Composable
internal fun CarMenuSettings(isThai: Boolean) {
    val appearance by CarAppearance.state.collectAsStateWithLifecycle()
    SettingsGroup {
        SettingsToggle(
            title = if (isThai) "เมนูกระจกใส (Liquid Glass)" else "Liquid glass menus",
            about = if (isThai) "เมนูบนจอรถโปร่งแสง มีขอบสะท้อนแบบ iOS" else "See-through car menus with a light-catching rim",
            checked = appearance.liquidGlass,
            onChange = CarAppearance::setLiquidGlass
        )
    }
}
