package com.ruchdir.muslimauto.ui

import android.content.Context
import android.content.Intent
import android.os.SystemClock
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.ruchdir.muslimauto.ui.theme.MuslimAutoColors
import com.ruchdir.muslimauto.update.AppUpdateChecker
import com.ruchdir.muslimauto.update.ReleaseInfo
import com.ruchdir.muslimauto.update.UpdateCheckResult
import kotlinx.coroutines.launch

/** What the notice of a new version remembers for as long as the app's process lives. */
internal object UpdateNotice {
    private const val RECHECK_MS = 6 * 60 * 60 * 1000L

    /** A newer release that has not been downloaded: Home keeps an icon for it. */
    var available by mutableStateOf<ReleaseInfo?>(null)
        private set

    /** Whether the window about [available] is open. */
    var isAsking by mutableStateOf(false)
        private set

    var downloadedTag by mutableStateOf<String?>(null)
        private set

    private var checkedAt: Long? = null
    private var dismissedTag: String? = null
    private var checking = false

    fun isDue(now: Long): Boolean = !checking && checkedAt.let { it == null || now - it >= RECHECK_MS }

    fun started() {
        checking = true
    }

    /** A check that did not reach GitHub is tried again the next time the app comes up. */
    fun take(result: UpdateCheckResult, now: Long) {
        checking = false
        if (result is UpdateCheckResult.Error) return
        checkedAt = now
        available = (result as? UpdateCheckResult.UpdateAvailable)?.release?.takeIf { it.tagName != downloadedTag }
        // The window opens by itself only until it is put off; the icon stays.
        isAsking = available.let { it != null && it.tagName != dismissedTag }
    }

    fun ask() {
        isAsking = available != null
    }

    fun downloaded(tag: String) {
        downloadedTag = tag
    }

    fun dismiss() {
        val release = available
        isAsking = false
        dismissedTag = release?.tagName
        if (release?.tagName == downloadedTag) available = null
    }

    fun reset() {
        available = null
        isAsking = false
        downloadedTag = null
        checkedAt = null
        dismissedTag = null
        checking = false
    }
}

/** Shown beside the microphone on Home while a newer version waits to be downloaded. */
@Composable
internal fun UpdateButton(isThai: Boolean) {
    val release = UpdateNotice.available ?: return
    if (release.tagName == UpdateNotice.downloadedTag) return
    IconButton(onClick = UpdateNotice::ask, modifier = Modifier.size(48.dp)) {
        Icon(
            imageVector = Icons.Rounded.SystemUpdate,
            contentDescription = if (isThai) {
                "มีเวอร์ชันใหม่ ${release.tagName}"
            } else {
                "Version ${release.tagName} is out"
            },
            tint = MuslimAutoColors.StatusAmber,
            modifier = Modifier.size(24.dp)
        )
    }
}

private fun installedVersion(context: Context): String = runCatching {
    context.packageManager.getPackageInfo(context.packageName, 0).versionName
}.getOrNull().orEmpty()

/** Looks for a newer release each time the app is opened, and says so if there is one. */
@Composable
internal fun UpdatePrompt(isThai: Boolean) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    LifecycleEventEffect(Lifecycle.Event.ON_START) {
        if (UpdateNotice.isDue(SystemClock.elapsedRealtime())) {
            UpdateNotice.started()
            scope.launch {
                var result: UpdateCheckResult = UpdateCheckResult.Error("Cancelled")
                try {
                    result = AppUpdateChecker.checkLatestRelease(installedVersion(context))
                } finally {
                    UpdateNotice.take(result, SystemClock.elapsedRealtime())
                }
            }
        }
    }

    val release = UpdateNotice.available ?: return
    if (!UpdateNotice.isAsking) return
    UpdateDialog(
        release = release,
        currentVersion = installedVersion(context),
        isThai = isThai,
        downloading = UpdateNotice.downloadedTag == release.tagName,
        onDownload = {
            AppUpdateChecker.enqueueApkDownload(context, release)?.also {
                UpdateNotice.downloaded(release.tagName)
            } != null
        },
        onOpenPage = {
            runCatching {
                context.startActivity(
                    Intent(Intent.ACTION_VIEW, AppUpdateChecker.RELEASES_PAGE.toUri())
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            }
        },
        onDismiss = UpdateNotice::dismiss
    )
}

@Composable
internal fun UpdateDialog(
    release: ReleaseInfo,
    currentVersion: String,
    isThai: Boolean,
    downloading: Boolean,
    onDownload: () -> Boolean,
    onOpenPage: () -> Unit,
    onDismiss: () -> Unit
) {
    val size = AppUpdateChecker.formatSizeMb(release.apkSizeBytes)
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MuslimAutoColors.SurfaceElevated,
        title = {
            Text(if (isThai) "มีเวอร์ชันใหม่ ${release.tagName}" else "Version ${release.tagName} is out")
        },
        text = {
            Text(
                if (downloading) {
                    if (isThai) {
                        "กำลังดาวน์โหลดลงโฟลเดอร์ Downloads\n\nเสร็จแล้วติดตั้งด้วย KingInstaller อย่ากดเปิดไฟล์ " +
                            "ไม่อย่างนั้นจอรถจะไม่เห็นแอพ"
                    } else {
                        "Downloading to your Downloads folder.\n\nThen install it with KingInstaller. Do not tap the " +
                            "file, or the car will stop showing the app."
                    }
                } else {
                    if (isThai) {
                        "ตอนนี้ใช้ v$currentVersion" + (if (size.isBlank()) "" else " ไฟล์ใหม่ขนาด $size") +
                            "\n\nติดตั้งทับได้ การตั้งค่าไม่หาย"
                    } else {
                        "You have v$currentVersion." + (if (size.isBlank()) "" else " The new file is $size.") +
                            "\n\nInstall it over this one: your settings are kept."
                    }
                }
            )
        },
        confirmButton = {
            if (downloading) {
                TextButton(onClick = onDismiss) { Text(if (isThai) "เข้าใจแล้ว" else "OK") }
            } else {
                TextButton(
                    onClick = {
                        // With no file to fetch, or no download manager, the release page has it.
                        if (release.apkDownloadUrl == null || !onDownload()) {
                            onOpenPage()
                            onDismiss()
                        }
                    }
                ) { Text(if (isThai) "ดาวน์โหลด" else "Download") }
            }
        },
        dismissButton = {
            if (!downloading) {
                TextButton(onClick = onDismiss) { Text(if (isThai) "ไว้ก่อน" else "Not now") }
            }
        }
    )
}
