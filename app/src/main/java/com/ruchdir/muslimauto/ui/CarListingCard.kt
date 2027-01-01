package com.ruchdir.muslimauto.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.ruchdir.muslimauto.ui.theme.MuslimAutoColors
import com.ruchdir.muslimauto.update.CarListing
import kotlinx.coroutines.launch

private enum class Step { NONE, PREPARING, ALLOW_FIRST, FAILED }

/**
 * The "show on the car screen" button. On the home screen it appears only while the car cannot see
 * the app; the Android Auto guide passes [always] to show what Android has recorded as well.
 */
@Composable
internal fun CarListingCard(isThai: Boolean, always: Boolean = false) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var source by remember { mutableStateOf(CarListing.source(context)) }
    var step by remember { mutableStateOf(Step.NONE) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        source = CarListing.source(context)
        if (source.shownOnCar) CarListing.clearCopy(context)
    }
    if (source.shownOnCar && !always) return

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(8.dp),
        color = MuslimAutoColors.SurfaceBase,
        border = BorderStroke(1.dp, MuslimAutoColors.BorderSubtle)
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = when {
                    source.shownOnCar -> if (isThai) "พร้อมแสดงบนจอรถ" else "Ready for the car screen"
                    else -> if (isThai) "จอรถยังมองไม่เห็นแอพนี้" else "The car can't see this app yet"
                },
                modifier = Modifier.semantics { heading() },
                style = MaterialTheme.typography.titleMedium,
                color = MuslimAutoColors.TextPrimary
            )
            Text(
                text = if (isThai) {
                    "กดปุ่ม แล้วกด “ติดตั้ง” อีกครั้ง การตั้งค่าของคุณยังอยู่ แอพจะปิดเอง ให้เปิดใหม่"
                } else {
                    "Press the button, then tap Install again. Your settings are kept. The app closes; open it again."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MuslimAutoColors.TextPrimary
            )
            Button(
                enabled = step != Step.PREPARING,
                onClick = {
                    if (!CarListing.mayInstall(context)) {
                        step = Step.ALLOW_FIRST
                        runCatching { context.startActivity(CarListing.allowInstallIntent(context)) }
                    } else {
                        step = Step.PREPARING
                        scope.launch {
                            val request = CarListing.reinstallIntent(context)
                            val opened = request != null && runCatching { context.startActivity(request) }.isSuccess
                            step = if (opened) Step.NONE else Step.FAILED
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                shape = RoundedCornerShape(8.dp)
            ) {
                Text(
                    if (step == Step.PREPARING) {
                        if (isThai) "กำลังเตรียม…" else "Preparing…"
                    } else {
                        if (isThai) "แสดงบนจอรถ" else "Show on the car screen"
                    }
                )
            }
            val note = when (step) {
                Step.ALLOW_FIRST -> if (isThai) {
                    "เปิด “อนุญาตจากแหล่งนี้” แล้วกลับมากดปุ่มอีกครั้ง"
                } else {
                    "Turn on “Allow from this source”, then come back and press again."
                }
                Step.FAILED -> if (isThai) {
                    "เปิดตัวติดตั้งของมือถือไม่ได้ ให้ใช้ KingInstaller แทน"
                } else {
                    "Couldn't open the phone's installer. Use KingInstaller instead."
                }
                else -> null
            }
            if (note != null) {
                Text(
                    text = note,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MuslimAutoColors.TextPrimary
                )
            }
            val unknown = if (isThai) "ไม่ทราบ" else "unknown"
            Text(
                text = if (isThai) {
                    "ติดตั้งโดย: ${source.installer ?: unknown}\nขอติดตั้งโดย: ${source.requester ?: unknown}"
                } else {
                    "Installed by: ${source.installer ?: unknown}\nRequested by: ${source.requester ?: unknown}"
                },
                style = MaterialTheme.typography.bodySmall,
                color = MuslimAutoColors.TextSecondary
            )
        }
    }
}
