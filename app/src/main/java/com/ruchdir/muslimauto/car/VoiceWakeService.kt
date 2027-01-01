package com.ruchdir.muslimauto.car

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.ruchdir.muslimauto.R
import com.ruchdir.muslimauto.state.AppLanguage
import com.ruchdir.muslimauto.state.DashBridgeController
import com.ruchdir.muslimauto.ui.MainActivity

/**
 * Lightweight microphone ForegroundService that keeps Always-On Wake Word detection alive
 * on Android 14-17 even when the phone screen is locked while driving with Android Auto.
 */
class VoiceWakeService : Service() {

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            CarVoiceCommandManager.setWakeWordEnabled(applicationContext, enabled = false)
            stopSelf()
            return START_NOT_STICKY
        }

        if (ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.RECORD_AUDIO
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            CarVoiceCommandManager.onWakeServiceStopped()
            stopSelf()
            return START_NOT_STICKY
        }

        ensureNotificationChannel()
        val notification = buildNotification()
        val started = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                ServiceCompat.startForeground(
                    this,
                    NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
                )
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
        }.isSuccess

        if (!started) {
            CarVoiceCommandManager.onWakeServiceUnavailable(applicationContext)
            stopSelf()
            return START_NOT_STICKY
        }

        CarVoiceCommandManager.onWakeServiceStarted(applicationContext)
        return START_STICKY
    }

    override fun onDestroy() {
        CarVoiceCommandManager.onWakeServiceStopped()
        super.onDestroy()
    }

    private fun ensureNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(NotificationManager::class.java) ?: return
            if (nm.getNotificationChannel(CHANNEL_ID) == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    "Muslim Auto Voice Wake Word",
                    NotificationManager.IMPORTANCE_LOW
                ).apply {
                    description = "Hands-free custom wake word listener for Muslim Auto"
                    setSound(null, null)
                    enableVibration(false)
                }
                nm.createNotificationChannel(channel)
            }
        }
    }

    private fun buildNotification(): Notification {
        val isThai = DashBridgeController.uiState.value.language == AppLanguage.TH
        val primaryName = CarVoiceCommandManager.wakeState.value.primaryDisplayName()
        val openIntent = PendingIntent.getActivity(
            this,
            101,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val stopIntent = PendingIntent.getService(
            this,
            102,
            Intent(this, VoiceWakeService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val title = if (isThai) {
            "Muslim Auto กำลังรอฟังคำปลุก"
        } else {
            "Muslim Auto Wake Word Active"
        }
        val body = if (isThai) {
            "พูด \"สวัสดี $primaryName\" หรือ \"Hello $primaryName\" ตามด้วยคำสั่ง"
        } else {
            "Say \"Hello $primaryName\" or \"Hey $primaryName\" followed by a command"
        }
        val stopLabel = if (isThai) "ปิดฟังเสียง" else "Stop"

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_car_mic)
            .setContentTitle(title)
            .setContentText(body)
            .setOngoing(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(openIntent)
            .addAction(0, stopLabel, stopIntent)
            .build()
    }

    companion object {
        private const val CHANNEL_ID = "muslimauto_voice_wake"
        private const val NOTIFICATION_ID = 4108
        private const val ACTION_STOP = "com.ruchdir.muslimauto.action.STOP_VOICE_WAKE"

        fun start(context: Context): Boolean {
            val app = context.applicationContext
            if (ContextCompat.checkSelfPermission(
                    app,
                    Manifest.permission.RECORD_AUDIO
                ) != PackageManager.PERMISSION_GRANTED
            ) {
                return false
            }
            val intent = Intent(app, VoiceWakeService::class.java)
            return runCatching {
                ContextCompat.startForegroundService(app, intent)
                true
            }.getOrDefault(false)
        }

        fun stop(context: Context) {
            val app = context.applicationContext
            runCatching {
                app.stopService(Intent(app, VoiceWakeService::class.java))
            }
        }
    }
}
