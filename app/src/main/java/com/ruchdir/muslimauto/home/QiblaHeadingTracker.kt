package com.ruchdir.muslimauto.home

import android.annotation.SuppressLint
import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import android.os.Looper
import android.view.Surface
import android.view.WindowManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.abs
import kotlin.math.roundToInt

enum class HeadingSource {
    GPS_CAR_COURSE,
    COMPASS_SENSOR,
    MANUAL_CAR_HEADING
}

data class QiblaHeadingState(
    val headingDegrees: Float = 0f,
    val source: HeadingSource = HeadingSource.COMPASS_SENSOR,
    val speedKmh: Float = 0f,
    val lastGpsBearingDegrees: Float? = null,
    val manualHeadingDegrees: Float? = null,
    val hasCompassSensor: Boolean = true
)

/**
 * Tracks live vehicle/screen heading like Google Maps (Heading-Up):
 * - Prefers GPS travel bearing while driving (>= 3.6 km/h) so dashboard magnets or phone angle never skew the car direction.
 * - Falls back to smoothed SensorManager rotation vector (display-rotation adjusted) when stationary.
 * - Supports optional manual offset/heading for parked cars where interior steel affects the magnetometer.
 */
object QiblaHeadingTracker {

    private val _state = MutableStateFlow(QiblaHeadingState())
    val state: StateFlow<QiblaHeadingState> = _state.asStateFlow()

    private var activeConsumers = 0
    private var appContext: Context? = null
    private var sensorManager: SensorManager? = null
    private var locationManager: LocationManager? = null
    private var smoothedCompassDeg: Float? = null
    private var lastGpsBearingMs: Long = 0L

    private val rotationMatrix = FloatArray(9)
    private val remappedMatrix = FloatArray(9)
    private val orientationAngles = FloatArray(3)

    private val sensorListener = object : SensorEventListener {
        override fun onSensorChanged(event: SensorEvent) {
            if (event.sensor.type != Sensor.TYPE_ROTATION_VECTOR) return
            SensorManager.getRotationMatrixFromVector(rotationMatrix, event.values)

            val displayRotation = resolveDisplayRotation()
            val (axisX, axisY) = when (displayRotation) {
                Surface.ROTATION_90 -> SensorManager.AXIS_Y to SensorManager.AXIS_MINUS_X
                Surface.ROTATION_180 -> SensorManager.AXIS_MINUS_X to SensorManager.AXIS_MINUS_Y
                Surface.ROTATION_270 -> SensorManager.AXIS_MINUS_Y to SensorManager.AXIS_X
                else -> SensorManager.AXIS_X to SensorManager.AXIS_Y
            }
            SensorManager.remapCoordinateSystem(rotationMatrix, axisX, axisY, remappedMatrix)
            SensorManager.getOrientation(remappedMatrix, orientationAngles)

            val rawDeg = (((Math.toDegrees(orientationAngles[0].toDouble()).toFloat()) % 360f) + 360f) % 360f
            val prev = smoothedCompassDeg
            val next = if (prev == null) {
                rawDeg
            } else {
                val delta = shortestSignedAngle(prev, rawDeg)
                (((prev + delta * 0.18f) % 360f) + 360f) % 360f
            }
            smoothedCompassDeg = next

            val cur = _state.value
            val nowMs = System.currentTimeMillis()
            val gpsRecent = cur.lastGpsBearingDegrees != null && (nowMs - lastGpsBearingMs) <= 45_000L && cur.speedKmh >= 2.0f
            if (cur.manualHeadingDegrees == null && !gpsRecent) {
                _state.value = cur.copy(
                    headingDegrees = next,
                    source = HeadingSource.COMPASS_SENSOR
                )
            }
        }

        override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
    }

    private val locationListener = object : LocationListener {
        override fun onLocationChanged(location: Location) {
            val speedKmh = if (location.hasSpeed()) (location.speed * 3.6f) else 0f
            val cur = _state.value
            val hasValidCourse = location.hasBearing() && location.speed >= 1.0f
            val newGpsBearing = if (hasValidCourse) {
                lastGpsBearingMs = System.currentTimeMillis()
                ((location.bearing % 360f) + 360f) % 360f
            } else {
                cur.lastGpsBearingDegrees
            }

            if (cur.manualHeadingDegrees == null && hasValidCourse && newGpsBearing != null) {
                _state.value = cur.copy(
                    headingDegrees = newGpsBearing,
                    source = HeadingSource.GPS_CAR_COURSE,
                    speedKmh = speedKmh,
                    lastGpsBearingDegrees = newGpsBearing
                )
            } else {
                _state.value = cur.copy(
                    speedKmh = speedKmh,
                    lastGpsBearingDegrees = newGpsBearing
                )
            }
        }

        @Deprecated("Deprecated in Android API 29")
        override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) = Unit
    }

    @SuppressLint("MissingPermission")
    fun start(context: Context) {
        val ctx = context.applicationContext
        appContext = ctx
        activeConsumers++
        if (activeConsumers > 1) return

        val sm = ctx.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        sensorManager = sm
        val rotSensor = sm?.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
        if (rotSensor != null) {
            sm.registerListener(sensorListener, rotSensor, SensorManager.SENSOR_DELAY_UI)
            _state.value = _state.value.copy(hasCompassSensor = true)
        } else {
            _state.value = _state.value.copy(hasCompassSensor = false)
        }

        if (AmbientDashboardRepository.hasLocationPermission(ctx)) {
            val lm = ctx.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
            locationManager = lm
            if (lm != null) {
                runCatching {
                    if (lm.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
                        lm.requestLocationUpdates(
                            LocationManager.GPS_PROVIDER,
                            1000L,
                            1.5f,
                            locationListener,
                            Looper.getMainLooper()
                        )
                    }
                }
            }
        }
    }

    fun stop() {
        activeConsumers = (activeConsumers - 1).coerceAtLeast(0)
        if (activeConsumers > 0) return

        runCatching { sensorManager?.unregisterListener(sensorListener) }
        runCatching { locationManager?.removeUpdates(locationListener) }
        sensorManager = null
        locationManager = null
    }

    fun setManualHeading(degrees: Float?) {
        if (degrees == null) {
            val cur = _state.value
            val autoDeg = cur.lastGpsBearingDegrees?.takeIf {
                (System.currentTimeMillis() - lastGpsBearingMs) <= 45_000L
            } ?: smoothedCompassDeg ?: 0f
            val autoSrc = if (cur.lastGpsBearingDegrees != null &&
                (System.currentTimeMillis() - lastGpsBearingMs) <= 45_000L
            ) {
                HeadingSource.GPS_CAR_COURSE
            } else {
                HeadingSource.COMPASS_SENSOR
            }
            _state.value = cur.copy(
                manualHeadingDegrees = null,
                headingDegrees = autoDeg,
                source = autoSrc
            )
        } else {
            val norm = ((degrees % 360f) + 360f) % 360f
            _state.value = _state.value.copy(
                manualHeadingDegrees = norm,
                headingDegrees = norm,
                source = HeadingSource.MANUAL_CAR_HEADING
            )
        }
    }

    fun nudgeManualHeading(deltaDeg: Float) {
        val base = _state.value.manualHeadingDegrees ?: _state.value.headingDegrees
        setManualHeading(base + deltaDeg)
    }

    fun signedTurnAngle(qiblaTrueDeg: Int, headingDeg: Float): Int {
        val raw = ((((qiblaTrueDeg.toFloat() - headingDeg) % 360f) + 540f) % 360f) - 180f
        return raw.roundToInt()
    }

    fun distanceToKaabaKm(latitude: Double, longitude: Double): Int {
        val results = FloatArray(1)
        Location.distanceBetween(latitude, longitude, 21.4225, 39.8262, results)
        return (results[0] / 1000f).roundToInt().coerceAtLeast(1)
    }

    fun formatTurnGuidance(turnDeg: Int, isThai: Boolean): String {
        val absDeg = abs(turnDeg)
        return when {
            absDeg <= 8 -> if (isThai) "ตรงไปด้านหน้า · ตรงทิศกิบลัตแล้ว" else "Aligned · Straight Ahead"
            absDeg >= 170 -> if (isThai) "อยู่ด้านหลังรถ $absDeg° (กลับรถ)" else "Behind Car $absDeg°"
            turnDeg < 0 -> if (isThai) "หันซ้ายจากหน้ารถ $absDeg°" else "Turn Left $absDeg° from Front"
            else -> if (isThai) "หันขวาจากหน้ารถ $absDeg°" else "Turn Right $absDeg° from Front"
        }
    }

    private fun shortestSignedAngle(fromDeg: Float, toDeg: Float): Float {
        return (((toDeg - fromDeg) % 360f + 540f) % 360f) - 180f
    }

    @Suppress("DEPRECATION")
    private fun resolveDisplayRotation(): Int {
        val ctx = appContext ?: return Surface.ROTATION_0
        val wm = ctx.getSystemService(Context.WINDOW_SERVICE) as? WindowManager
        return runCatching { wm?.defaultDisplay?.rotation ?: Surface.ROTATION_0 }.getOrDefault(Surface.ROTATION_0)
    }
}
