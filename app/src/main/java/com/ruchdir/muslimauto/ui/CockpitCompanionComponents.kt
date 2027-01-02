package com.ruchdir.muslimauto.ui

import androidx.compose.ui.semantics.contentDescription
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.Role
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ruchdir.muslimauto.browser.WebAdBlockManager
import com.ruchdir.muslimauto.car.CarAutomationManager
import com.ruchdir.muslimauto.car.NightDimmerManager
import com.ruchdir.muslimauto.car.NightDimmerMode
import com.ruchdir.muslimauto.home.AdhanAudioMode
import com.ruchdir.muslimauto.home.AdhanPlayerManager
import com.ruchdir.muslimauto.state.BackupRestoreManager
import com.ruchdir.muslimauto.ui.theme.MuslimAutoColors
import kotlinx.coroutines.launch
import java.time.LocalDate
import kotlin.math.roundToInt


/**
 * Settings Card: Offline Adhan Call to Prayer + Auto Media Duck/Pause & Resume.
 */
@Composable
fun AdhanSettingsCard(isThai: Boolean) {
    val context = LocalContext.current
    val autoState by CarAutomationManager.state.collectAsStateWithLifecycle()
    val adhanPlayState by AdhanPlayerManager.state.collectAsStateWithLifecycle()

    Surface(
        shape = RoundedCornerShape(14.dp),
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
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                    contentDescription = null,
                    tint = MuslimAutoColors.StatusGreen,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = if (isThai) "เสียงอะซานอัตโนมัติ (ออฟไลน์)" else "Offline Adhan Audio & Auto-Pause",
                    modifier = Modifier.semantics { heading() },
                    style = MaterialTheme.typography.titleSmall
                )
            }
            Text(
                text = if (isThai) {
                    "เล่นเสียงอะซานมักกะฮ์อัตโนมัติเมื่อถึงเวลาละหมาดฟัรฎูทั้ง 5 เวลา พร้อมหยุดเพลง/ซูเราะห์ชั่วคราวแล้วเล่นต่อให้อัตโนมัติ"
                } else {
                    "Plays offline Makkah Adhan at prayer times, automatically pausing active media and resuming afterward."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val modes = listOf(
                    AdhanAudioMode.OFF to (if (isThai) "ปิดเสียงอะซาน" else "Off"),
                    AdhanAudioMode.SHORT to (if (isThai) "อะซานสั้น (24 วิ)" else "Short (24s)"),
                    AdhanAudioMode.FULL to (if (isThai) "อะซานเต็มบท" else "Full Adhan")
                )
                modes.forEach { (mode, label) ->
                    FilterChip(
                        selected = autoState.adhanAudioMode == mode,
                        onClick = { CarAutomationManager.setAdhanAudioMode(mode) },
                        label = { Text(label, maxLines = 1) }
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .toggleable(
                        value = autoState.pauseMediaDuringAdhan,
                        role = Role.Switch,
                        onValueChange = { on -> CarAutomationManager.setPauseMediaDuringAdhan(on) }
                    )
                    .heightIn(min = 48.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isThai) "หยุดเพลง/วิดีโอชั่วคราวระหว่างอะซาน" else "Pause & Auto-Resume Media During Adhan",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        text = if (isThai) "เล่นสื่อเดิมต่อให้อัตโนมัติทันทีหลังอะซานจบ" else "Restores Surah or media playback once Adhan completes",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = autoState.pauseMediaDuringAdhan,
                    onCheckedChange = null)
            }

            FilledTonalButton(
                onClick = {
                    AdhanPlayerManager.togglePreview(context, autoState.adhanAudioMode)
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    imageVector = if (adhanPlayState.isPlaying) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    if (adhanPlayState.isPlaying) {
                        if (isThai) "หยุดทดสอบเสียงอะซาน" else "Stop Adhan Preview"
                    } else {
                        if (isThai) "ทดสอบฟังเสียงอะซาน" else "Preview Adhan Audio"
                    }
                )
            }
        }
    }
}

/**
 * Settings Card: Auto Night Dimmer (Maghrib-to-Fajr eye comfort on Car Display).
 */
@Composable
fun NightDimmerSettingsCard(isThai: Boolean) {
    val dimmerState by NightDimmerManager.state.collectAsStateWithLifecycle()

    Surface(
        shape = RoundedCornerShape(14.dp),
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
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.DarkMode,
                    contentDescription = null,
                    tint = MuslimAutoColors.AccentCyan,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = if (isThai) "โหมดลดแสงจอรถถนอมสายตากลางคืน" else "Auto Night Eye-Comfort Dimmer",
                    modifier = Modifier.semantics { heading() },
                    style = MaterialTheme.typography.titleSmall
                )
            }
            Text(
                text = if (isThai) {
                    "ลดแสงจ้าจากหน้าเว็บและวิดีโอบนจอ Android Auto อัตโนมัติตั้งแต่เวลามัฆริบจนถึงฟัจร์"
                } else {
                    "Automatically dims harsh web/video glare on Android Auto from Maghrib sunset until Fajr dawn."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val options = listOf(
                    NightDimmerMode.OFF to (if (isThai) "ปิด" else "Off"),
                    NightDimmerMode.AUTO_MAGHRIB to (if (isThai) "อัตโนมัติ (มัฆริบ–ฟัจร์)" else "Auto (Maghrib–Fajr)"),
                    NightDimmerMode.ALWAYS_ON to (if (isThai) "เปิดตลอด" else "Always On")
                )
                options.forEach { (mode, label) ->
                    FilterChip(
                        selected = dimmerState.mode == mode,
                        onClick = { NightDimmerManager.setMode(mode) },
                        label = { Text(label, maxLines = 1) }
                    )
                }
            }

            if (dimmerState.mode != NightDimmerMode.OFF) {
                Column {
                    Text(
                        text = if (isThai) "ระดับการลดแสง: ${dimmerState.dimPercent}%"
                        else "Dimming level: ${dimmerState.dimPercent}%",
                        style = MaterialTheme.typography.labelMedium
                    )
                    Slider(
                        modifier = Modifier.semantics { contentDescription = if (isThai) "หรี่แสงลง" else "Dimming" },
                        value = dimmerState.dimPercent.toFloat(),
                        onValueChange = { NightDimmerManager.setDimPercent(it.roundToInt()) },
                        valueRange = 10f..60f
                    )
                }
            }
        }
    }
}

/**
 * Settings Card: Web AdBlock + YouTube Auto-Skip Sponsor/Ads.
 */
@Composable
fun WebAdBlockSettingsCard(isThai: Boolean) {
    val adState by WebAdBlockManager.state.collectAsStateWithLifecycle()

    Surface(
        shape = RoundedCornerShape(14.dp),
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
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Shield,
                        contentDescription = null,
                        tint = MuslimAutoColors.StatusGreen,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = if (isThai) "บล็อกโฆษณาเว็บ & ข้ามโฆษณา YouTube" else "Web AdBlock & YouTube Auto-Skip",
                        modifier = Modifier.semantics { heading() },
                        style = MaterialTheme.typography.titleSmall
                    )
                }
                if (adState.blockedCountSession > 0) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = MuslimAutoColors.StatusGreen.copy(alpha = 0.14f)
                    ) {
                        Text(
                            text = if (isThai) "บล็อกแล้ว ${adState.blockedCountSession}" else "Blocked ${adState.blockedCountSession}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MuslimAutoColors.StatusGreen,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .toggleable(
                        value = adState.adBlockEnabled,
                        role = Role.Switch,
                        onValueChange = { on -> WebAdBlockManager.setAdBlockEnabled(on) }
                    )
                    .heightIn(min = 48.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isThai) "บล็อกแบนเนอร์และป๊อปอัปโฆษณาเว็บ" else "Block Ad & Tracker Networks",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        text = if (isThai) "ช่วยให้เว็บดูหนัง/ข่าวโหลดไวขึ้นและไม่เด้งหน้าแปลกปลอมขณะขับรถ" else "Blocks intrusive ad scripts, popups, and trackers in car & phone browser",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = adState.adBlockEnabled,
                    onCheckedChange = null)
            }

            HorizontalDivider(color = MuslimAutoColors.BorderSubtle)

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .toggleable(
                        value = adState.youtubeAutoSkipEnabled,
                        role = Role.Switch,
                        onValueChange = { on -> WebAdBlockManager.setYoutubeAutoSkipEnabled(on) }
                    )
                    .heightIn(min = 48.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isThai) "กดข้ามโฆษณา YouTube อัตโนมัติ" else "Auto-Skip YouTube Video Ads",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        text = if (isThai) "กดปุ่ม Skip Ads และเร่งผ่านโฆษณาต้นคลิปให้อัตโนมัติโดยไม่ต้องละมือจากพวงมาลัย" else "Clicks Skip Ad buttons and fast-forwards pre-roll ads hands-free",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = adState.youtubeAutoSkipEnabled,
                    onCheckedChange = null)
            }
        }
    }
}

/**
 * Settings Card: 1-Tap JSON Settings, Bookmarks, Playlists & Trip Log Backup / Restore.
 */
@Composable
fun BackupRestoreSettingsCard(isThai: Boolean) {
    val context = LocalContext.current
    var statusMsg by remember { mutableStateOf<String?>(null) }
    var isError by remember { mutableStateOf(false) }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            runCatching {
                val json = BackupRestoreManager.exportToJson(context)
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(json.toByteArray(Charsets.UTF_8))
                } ?: error("Cannot write file")
            }.onSuccess {
                isError = false
                statusMsg = if (isThai) "สำรองข้อมูลสำเร็จแล้ว" else "Backup exported successfully"
            }.onFailure { e ->
                isError = true
                statusMsg = e.message ?: "Export failed"
            }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                val raw = context.contentResolver.openInputStream(uri)?.use { inp ->
                    inp.readBytes().toString(Charsets.UTF_8)
                } ?: error("Cannot read file")
                BackupRestoreManager.importFromJson(context, raw).getOrThrow()
            }.onSuccess { count ->
                isError = false
                statusMsg = if (isThai) "กู้คืนการตั้งค่าสำเร็จ ($count รายการ)" else "Restored $count settings"
            }.onFailure { e ->
                isError = true
                statusMsg = if (isThai) "ไฟล์ไม่ถูกต้อง: ${e.message}" else "Restore failed: ${e.message}"
            }
        }
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MuslimAutoColors.SurfaceBase,
        border = BorderStroke(1.dp, MuslimAutoColors.BorderSubtle)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = if (isThai) "สำรองและกู้คืนการตั้งค่าทั้งหมด (Backup / Restore)" else "Backup & Restore All Settings",
                modifier = Modifier.semantics { heading() },
                style = MaterialTheme.typography.titleSmall
            )
            Text(
                text = if (isThai) {
                    "บันทึกการตั้งค่า อายะห์ที่ชอบ คำปลุกเสียง และระบบอัตโนมัติเป็นไฟล์ JSON เดียว (ไม่รวมโทเคนลับ)"
                } else {
                    "Export or restore settings, favourite Ayahs, wake words and automation rules as a single JSON file (secret tokens are left out)."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilledTonalButton(
                    onClick = {
                        val fileName = "muslimauto-backup-${LocalDate.now()}.json"
                        exportLauncher.launch(fileName)
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Upload,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (isThai) "สำรองไฟล์" else "Export JSON", maxLines = 1)
                }
                OutlinedButton(
                    onClick = {
                        importLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Download,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (isThai) "กู้คืนไฟล์" else "Import JSON", maxLines = 1)
                }
            }

            statusMsg?.let { msg ->
                Text(
                    text = msg,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isError) MaterialTheme.colorScheme.error else MuslimAutoColors.StatusGreen
                )
            }
        }
    }
}
