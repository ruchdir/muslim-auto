package com.ruchdir.muslimauto.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ruchdir.muslimauto.R
import com.ruchdir.muslimauto.ui.theme.MuslimAutoColors

/** The bar at the top of a phone tab: its name, and what can be done on that tab. */
@Composable
internal fun PhoneTopBar(
    title: String,
    subtitle: String? = null,
    leading: @Composable () -> Unit = {},
    actions: @Composable () -> Unit = {}
) {
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        leading()
        Column(modifier = Modifier.weight(1f).padding(start = 2.dp)) {
            Text(
                text = title,
                modifier = Modifier.semantics { heading() },
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MuslimAutoColors.TextSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        actions()
    }
}

/** Starts a voice command. A dot shows that the app is also listening for its wake word. */
@Composable
internal fun VoiceMicButton(
    isListening: Boolean,
    isWakeArmed: Boolean,
    isThai: Boolean,
    onClick: () -> Unit
) {
    val armed = isWakeArmed && !isListening
    IconButton(
        onClick = onClick,
        modifier = Modifier.size(48.dp).semantics {
            if (armed) stateDescription = if (isThai) "กำลังฟังคำปลุก" else "Listening for the wake word"
        }
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(
                    when {
                        isListening -> MuslimAutoColors.AccentCyan
                        isWakeArmed -> MuslimAutoColors.StatusGreen.copy(alpha = 0.18f)
                        else -> Color.Transparent
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(id = R.drawable.ic_car_mic),
                contentDescription = if (isThai) "สั่งงานด้วยเสียง" else "Voice command",
                tint = when {
                    isListening -> MuslimAutoColors.OnAccent
                    isWakeArmed -> MuslimAutoColors.StatusGreen
                    else -> MuslimAutoColors.AccentCyan
                },
                modifier = Modifier.size(22.dp)
            )
            if (armed) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(MuslimAutoColors.StatusGreen)
                )
            }
        }
    }
}
