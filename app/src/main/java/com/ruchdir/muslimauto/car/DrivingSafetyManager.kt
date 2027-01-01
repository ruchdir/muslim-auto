package com.ruchdir.muslimauto.car

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Snapshot of live GPS speed + Driving Safety Audio-Only Video Lock state.
 */
data class DrivingSafetyState(
    val showSpeedometer: Boolean = true,
    val videoLockWhileDriving: Boolean = true,
    val lockThresholdKmh: Int = 5,
    val speedLimitAlertEnabled: Boolean = false,
    val speedLimitKmh: Int = 120,
    val speedKmh: Int = 0,
    val hasGpsFix: Boolean = false,
    val isMoving: Boolean = false,
    val hasLocationPermission: Boolean = false
) {
    /**
     * True when the YouTube picture must be covered with the Driving Audio-Only curtain.
     */
    val shouldLockVideo: Boolean
        get() = videoLockWhileDriving && isMoving

    /**
     * True when live GPS speed meets or exceeds the user's configured speed limit alert.
     */
    val isOverSpeedLimit: Boolean
        get() = speedLimitAlertEnabled && hasGpsFix && speedKmh >= speedLimitKmh
}

/**
 * Tracks real-time vehicle speed from GPS (like Google Maps speedometer) with smoothing and
 * hysteresis so GPS jitter at traffic lights never flickers the Driving Audio-Only video lock.
 */
object DrivingSafetyManager {

    private const val PREFS_NAME = "muslimauto_driving_safety"
    private const val KEY_SHOW_SPEEDOMETER = "show_speedometer"
    private const val KEY_VIDEO_LOCK = "video_lock_while_driving"
    private const val KEY_LOCK_THRESHOLD = "lock_threshold_kmh"
    private const val KEY_SPEED_LIMIT_ENABLED = "speed_limit_alert_enabled"
    private const val KEY_SPEED_LIMIT_KMH = "speed_limit_kmh"

    private const val MOVE_SUSTAIN_MS = 1_800L
    private const val PARK_SUSTAIN_MS = 3_000L
    private const val GPS_STALE_TIMEOUT_MS = 6_500L
    private const val SPEED_ALERT_COOLDOWN_MS = 20_000L

    private val _state = MutableStateFlow(DrivingSafetyState())
    val state: StateFlow<DrivingSafetyState> = _state.asStateFlow()

    private val mainHandler = Handler(Looper.getMainLooper())
    private var appContext: Context? = null
    private var locationManager: LocationManager? = null
    private var isTracking = false

    private var smoothedSpeedKmh = 0f
    private var aboveThresholdSinceMs = 0L
    private var belowThresholdSinceMs = 0L
    private var lastValidFixMs = 0L
    private var lastLocationForFallback: Location? = null
    private var lastSpeedAlertChimeMs = 0L
    private var speedAlertArmed = true

    private val staleCheckRunnable = object : Runnable {
        override fun run() {
            if (!isTracking) return
            val now = System.currentTimeMillis()
            if (lastValidFixMs > 0L && now - lastValidFixMs > GPS_STALE_TIMEOUT_MS) {
                // If GPS signal stops updating (e.g. underground parking), decay cleanly to 0 km/h
                // so the user is never stuck permanently locked after parking.
                smoothedSpeedKmh = 0f
                aboveThresholdSinceMs = 0L
                _state.update {
                    it.copy(
                        speedKmh = 0,
                        isMoving = false,
                        hasGpsFix = false
                    )
                }
            }
            mainHandler.postDelayed(this, 2_000L)
        }
    }

    private val gpsListener = object : LocationListener {
        override fun onLocationChanged(location: Location) {
            handleLocation(location)
        }

        @Deprecated("Deprecated in Android API 29")
        override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) = Unit

        override fun onProviderEnabled(provider: String) = Unit

        override fun onProviderDisabled(provider: String) {
            if (provider == LocationManager.GPS_PROVIDER) {
                smoothedSpeedKmh = 0f
                aboveThresholdSinceMs = 0L
                _state.update { it.copy(speedKmh = 0, hasGpsFix = false, isMoving = false) }
            }
        }
    }

    fun init(context: Context) {
        val app = context.applicationContext
        appContext = app
        val prefs = app.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val showSpeed = prefs.getBoolean(KEY_SHOW_SPEEDOMETER, true)
        val videoLock = prefs.getBoolean(KEY_VIDEO_LOCK, true)
        val threshold = prefs.getInt(KEY_LOCK_THRESHOLD, 5).coerceIn(5, 30)
        val limitEnabled = prefs.getBoolean(KEY_SPEED_LIMIT_ENABLED, false)
        val limitKmh = prefs.getInt(KEY_SPEED_LIMIT_KMH, 120).coerceIn(60, 160)

        _state.value = DrivingSafetyState(
            showSpeedometer = showSpeed,
            videoLockWhileDriving = videoLock,
            lockThresholdKmh = threshold,
            speedLimitAlertEnabled = limitEnabled,
            speedLimitKmh = limitKmh,
            hasLocationPermission = hasLocationPermission(app)
        )
    }

    fun hasLocationPermission(context: Context): Boolean {
        val fine = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    fun refreshPermissionState(context: Context) {
        val granted = hasLocationPermission(context)
        _state.update { it.copy(hasLocationPermission = granted) }
        if (granted && isTracking) {
            // Re-register location listeners now that permission was granted.
            stopTracking()
            startTracking(context)
        }
    }

    fun setShowSpeedometer(enabled: Boolean) {
        _state.update { it.copy(showSpeedometer = enabled) }
        savePrefs()
    }

    fun setVideoLockWhileDriving(enabled: Boolean) {
        _state.update { it.copy(videoLockWhileDriving = enabled) }
        savePrefs()
    }

    fun setLockThresholdKmh(kmh: Int) {
        val clamped = kmh.coerceIn(5, 30)
        _state.update { it.copy(lockThresholdKmh = clamped) }
        savePrefs()
    }

    fun setSpeedLimitAlertEnabled(enabled: Boolean) {
        _state.update { it.copy(speedLimitAlertEnabled = enabled) }
        speedAlertArmed = true
        savePrefs()
    }

    fun setSpeedLimitKmh(kmh: Int) {
        val clamped = kmh.coerceIn(60, 160)
        _state.update { it.copy(speedLimitKmh = clamped) }
        speedAlertArmed = true
        savePrefs()
    }

    @SuppressLint("MissingPermission")
    fun startTracking(context: Context) {
        val app = context.applicationContext
        appContext = app
        val granted = hasLocationPermission(app)
        _state.update { it.copy(hasLocationPermission = granted) }
        if (!granted) {
            isTracking = true // Remember desire to track once permission is granted
            return
        }
        if (isTracking && locationManager != null) return

        val lm = app.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return
        locationManager = lm
        isTracking = true
        smoothedSpeedKmh = 0f
        aboveThresholdSinceMs = 0L
        belowThresholdSinceMs = 0L
        lastLocationForFallback = null

        val providers = buildList {
            if (lm.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
                add(LocationManager.GPS_PROVIDER)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                lm.allProviders.contains(LocationManager.FUSED_PROVIDER)
            ) {
                add(LocationManager.FUSED_PROVIDER)
            }
        }

        if (providers.isEmpty()) {
            // Always register GPS_PROVIDER even if currently toggled off, so it resumes automatically.
            runCatching {
                lm.requestLocationUpdates(
                    LocationManager.GPS_PROVIDER,
                    700L,
                    0f,
                    gpsListener,
                    Looper.getMainLooper()
                )
            }
        } else {
            providers.forEach { provider ->
                runCatching {
                    lm.requestLocationUpdates(
                        provider,
                        700L,
                        0f,
                        gpsListener,
                        Looper.getMainLooper()
                    )
                }
            }
        }

        mainHandler.removeCallbacks(staleCheckRunnable)
        mainHandler.postDelayed(staleCheckRunnable, 2_000L)
    }

    fun stopTracking() {
        isTracking = false
        mainHandler.removeCallbacks(staleCheckRunnable)
        runCatching { locationManager?.removeUpdates(gpsListener) }
        locationManager = null
        smoothedSpeedKmh = 0f
        aboveThresholdSinceMs = 0L
        belowThresholdSinceMs = 0L
        lastLocationForFallback = null
        lastValidFixMs = 0L
        _state.update {
            it.copy(
                speedKmh = 0,
                hasGpsFix = false,
                isMoving = false
            )
        }
    }

    private fun handleLocation(location: Location) {
        // Ignore noisy network/cell fixes with poor horizontal accuracy
        if (location.hasAccuracy() && location.accuracy > 55f) return

        val now = System.currentTimeMillis()
        lastValidFixMs = now

        val rawSpeedMps = when {
            location.hasSpeed() && location.speed.isFinite() && location.speed >= 0f -> {
                location.speed
            }
            else -> {
                val prev = lastLocationForFallback
                if (prev != null) {
                    val dtSec = (location.time - prev.time) / 1000f
                    if (dtSec in 0.4f..8f) {
                        val dist = prev.distanceTo(location)
                        if (dist.isFinite() && dist >= 0f) dist / dtSec else 0f
                    } else {
                        0f
                    }
                } else {
                    0f
                }
            }
        }
        lastLocationForFallback = location

        val rawKmh = (rawSpeedMps * 3.6f).coerceIn(0f, 320f)
        // Smooth GPS speed to eliminate micro-jitter while staying responsive like Google Maps
        smoothedSpeedKmh = if (rawKmh < 1.5f) {
            0f
        } else {
            (smoothedSpeedKmh * 0.35f) + (rawKmh * 0.65f)
        }
        val displayKmh = if (smoothedSpeedKmh < 1.5f) 0 else smoothedSpeedKmh.roundToInt()

        val current = _state.value
        val lockThreshold = current.lockThresholdKmh
        val unlockThreshold = max(2, lockThreshold - 3)

        val nextMoving = if (!current.isMoving) {
            if (displayKmh >= lockThreshold) {
                if (aboveThresholdSinceMs == 0L) aboveThresholdSinceMs = now
                belowThresholdSinceMs = 0L
                val immediateHighSpeed = displayKmh >= lockThreshold + 8
                immediateHighSpeed || (now - aboveThresholdSinceMs >= MOVE_SUSTAIN_MS)
            } else {
                aboveThresholdSinceMs = 0L
                false
            }
        } else {
            if (displayKmh <= unlockThreshold) {
                if (belowThresholdSinceMs == 0L) belowThresholdSinceMs = now
                aboveThresholdSinceMs = 0L
                (now - belowThresholdSinceMs) < PARK_SUSTAIN_MS
            } else {
                belowThresholdSinceMs = 0L
                true
            }
        }

        if (current.speedLimitAlertEnabled) {
            if (displayKmh >= current.speedLimitKmh) {
                if (speedAlertArmed && now - lastSpeedAlertChimeMs >= SPEED_ALERT_COOLDOWN_MS) {
                    lastSpeedAlertChimeMs = now
                    speedAlertArmed = false
                    playSpeedLimitChime()
                }
            } else if (displayKmh <= current.speedLimitKmh - 5) {
                speedAlertArmed = true
            }
        }

        _state.update {
            it.copy(
                speedKmh = displayKmh,
                hasGpsFix = true,
                isMoving = nextMoving,
                hasLocationPermission = true
            )
        }
    }

    private fun playSpeedLimitChime() {
        runCatching {
            val tg = android.media.ToneGenerator(android.media.AudioManager.STREAM_MUSIC, 60)
            tg.startTone(android.media.ToneGenerator.TONE_PROP_BEEP2, 260)
            mainHandler.postDelayed({ runCatching { tg.release() } }, 400L)
        }
    }

    private fun savePrefs() {
        val ctx = appContext ?: return
        val s = _state.value
        ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_SHOW_SPEEDOMETER, s.showSpeedometer)
            .putBoolean(KEY_VIDEO_LOCK, s.videoLockWhileDriving)
            .putInt(KEY_LOCK_THRESHOLD, s.lockThresholdKmh)
            .putBoolean(KEY_SPEED_LIMIT_ENABLED, s.speedLimitAlertEnabled)
            .putInt(KEY_SPEED_LIMIT_KMH, s.speedLimitKmh)
            .apply()
    }
}
