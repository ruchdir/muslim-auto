package com.ruchdir.muslimauto.playback

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.ruchdir.muslimauto.R
import com.ruchdir.muslimauto.home.QuranSurahRepository
import com.ruchdir.muslimauto.state.AppLanguage
import com.ruchdir.muslimauto.state.DashBridgeController
import com.ruchdir.muslimauto.ui.MainActivity

/**
 * Media foreground service: its only job is to keep the process (and therefore the Qur'an
 * player and the web page) running after the app is swiped away, with a notification to
 * control it. Lifecycle is driven by [BackgroundPlayback].
 */
class PlaybackKeepAliveService : Service() {

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // Must go foreground first: a started foreground service that skips this crashes the app.
        val started = runCatching {
            ServiceCompat.startForeground(
                this,
                NOTIFICATION_ID,
                buildNotification(this),
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
            )
        }.isSuccess
        if (!started) {
            stopSelf()
            return START_NOT_STICKY
        }
        isRunning = true
        when (intent?.action) {
            ACTION_TOGGLE -> BackgroundPlayback.toggle()
            ACTION_STOP -> {
                BackgroundPlayback.stopAll()
                stopSelf()
            }
            else -> if (!BackgroundPlayback.snapshot().needsService(running = true)) stopSelf()
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        isRunning = false
        super.onDestroy()
    }

    companion object {
        private const val CHANNEL_ID = "muslimauto_playback"
        private const val NOTIFICATION_ID = 4120
        private const val ACTION_TOGGLE = "com.ruchdir.muslimauto.action.PLAYBACK_TOGGLE"
        private const val ACTION_STOP = "com.ruchdir.muslimauto.action.PLAYBACK_STOP"

        @Volatile
        var isRunning: Boolean = false
            private set

        fun refresh(context: Context) {
            val manager = context.getSystemService(NotificationManager::class.java) ?: return
            runCatching { manager.notify(NOTIFICATION_ID, buildNotification(context)) }
        }

        private fun buildNotification(context: Context): Notification {
            val isThai = DashBridgeController.uiState.value.language == AppLanguage.TH
            context.getSystemService(NotificationManager::class.java)?.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "Muslim Auto Playback", NotificationManager.IMPORTANCE_LOW)
            )
            val now = BackgroundPlayback.snapshot()
            val surah = QuranSurahRepository.state.value.surahs
                .firstOrNull { it.number == now.surahNumber }
            val title = when {
                surah != null && (!now.surahPaused || !now.webPlaying) -> "${surah.number}. ${surah.nameSimple}"
                else -> DashBridgeController.uiState.value.currentUrl
                    .substringAfter("://").substringBefore('/')
            }
            val text = if (now.anythingPlaying) {
                if (isThai) "กำลังเล่น" else "Playing"
            } else {
                if (isThai) "พักไว้" else "Paused"
            }
            fun action(code: Int, name: String) = PendingIntent.getService(
                context,
                code,
                Intent(context, PlaybackKeepAliveService::class.java).setAction(name),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val open = PendingIntent.getActivity(
                context,
                120,
                Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            return NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_car_play_pause)
                .setContentTitle(title.ifBlank { "Muslim Auto" })
                .setContentText(text)
                .setContentIntent(open)
                .setOngoing(true)
                .setSilent(true)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .addAction(
                    0,
                    if (now.anythingPlaying) {
                        if (isThai) "พัก" else "Pause"
                    } else {
                        if (isThai) "เล่นต่อ" else "Play"
                    },
                    action(121, ACTION_TOGGLE)
                )
                .addAction(0, if (isThai) "หยุด" else "Stop", action(122, ACTION_STOP))
                .build()
        }
    }
}
