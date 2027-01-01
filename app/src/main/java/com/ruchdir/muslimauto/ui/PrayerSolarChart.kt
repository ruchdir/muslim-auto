package com.ruchdir.muslimauto.ui

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.res.ResourcesCompat
import com.ruchdir.muslimauto.R
import com.ruchdir.muslimauto.home.PrayerKey
import com.ruchdir.muslimauto.home.PrayerTimeEntry

/**
 * Shared canvas painter rendering Islamic prayer times as a solar arc line chart
 * aligned with sunrise and sunset across Fajr -> Sunrise -> Dhuhr -> Asr -> Maghrib -> Isha.
 */
class PrayerSolarChartPainter(
    private val density: Float,
    private val regularTypeface: Typeface = Typeface.DEFAULT,
    private val boldTypeface: Typeface = Typeface.DEFAULT_BOLD
) {
    private val linePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val horizonPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val guidePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val timePaint = Paint(Paint.ANTI_ALIAS_FLAG)

    private val curvePath = Path()
    private val fillPath = Path()

    private fun dp(v: Float): Float = v * density
    private fun sp(v: Float): Float = v * density

    private fun solarNormalizedY(key: PrayerKey): Float = when (key) {
        PrayerKey.FAJR -> 0.84f
        PrayerKey.SUNRISE -> 0.56f
        PrayerKey.DHUHR -> 0.14f
        PrayerKey.ASR -> 0.34f
        PrayerKey.MAGHRIB -> 0.58f
        PrayerKey.ISHA -> 0.86f
    }

    fun draw(
        canvas: Canvas,
        width: Int,
        height: Int,
        entries: List<PrayerTimeEntry>,
        nextKey: PrayerKey?,
        nowMinutes: Int,
        isThai: Boolean
    ) {
        if (width <= 0 || height <= 0 || entries.isEmpty()) return

        val w = width.toFloat()
        val h = height.toFloat()
        val isWide = w >= dp(420f)
        val isLarge = h >= dp(165f)
        val isMedium = !isLarge && h >= dp(115f)

        val chartTop = dp(
            when {
                isLarge -> 14f
                isMedium -> 9f
                else -> 8f
            }
        )
        val labelZoneHeight = dp(
            when {
                isWide && isLarge -> 58f
                isWide -> 50f
                isLarge -> 48f
                isMedium -> 40f
                else -> 36f
            }
        )
        val chartBottom = (h - labelZoneHeight).coerceAtLeast(chartTop + dp(40f))
        val chartHeight = (chartBottom - chartTop).coerceAtLeast(1f)
        val padX = dp(
            when {
                isWide -> 34f
                isLarge -> 32f
                isMedium -> 26f
                else -> 22f
            }
        ).coerceAtMost(w * 0.09f)
        val usableW = (w - padX * 2f).coerceAtLeast(1f)
        val count = entries.size
        val stepX = if (count > 1) usableW / (count - 1).toFloat() else 0f

        val ptsX = FloatArray(count)
        val ptsY = FloatArray(count)
        for (i in 0 until count) {
            ptsX[i] = if (count > 1) padX + i * stepX else w / 2f
            ptsY[i] = chartTop + solarNormalizedY(entries[i].key) * chartHeight
        }

        // Horizon line (Sunrise <-> Maghrib boundary)
        val horizonY = chartTop + 0.57f * chartHeight
        horizonPaint.style = Paint.Style.STROKE
        horizonPaint.strokeWidth = dp(1f)
        horizonPaint.color = Color.argb(90, 245, 158, 11)
        horizonPaint.pathEffect = DashPathEffect(floatArrayOf(dp(5f), dp(4f)), 0f)
        canvas.drawLine(padX * 0.5f, horizonY, w - padX * 0.5f, horizonY, horizonPaint)
        horizonPaint.pathEffect = null

        // Build smooth cubic curve through the 6 solar nodes
        curvePath.reset()
        fillPath.reset()
        curvePath.moveTo(ptsX[0], ptsY[0])
        fillPath.moveTo(ptsX[0], chartBottom)
        fillPath.lineTo(ptsX[0], ptsY[0])

        for (i in 0 until count - 1) {
            val midX = (ptsX[i] + ptsX[i + 1]) / 2f
            curvePath.cubicTo(midX, ptsY[i], midX, ptsY[i + 1], ptsX[i + 1], ptsY[i + 1])
            fillPath.cubicTo(midX, ptsY[i], midX, ptsY[i + 1], ptsX[i + 1], ptsY[i + 1])
        }
        fillPath.lineTo(ptsX[count - 1], chartBottom)
        fillPath.close()

        // Gradient fill under solar arc
        fillPaint.style = Paint.Style.FILL
        fillPaint.shader = LinearGradient(
            0f,
            chartTop,
            0f,
            chartBottom,
            intArrayOf(
                Color.argb(56, 228, 228, 231),
                Color.argb(22, 161, 161, 170),
                Color.argb(4, 24, 24, 27)
            ),
            floatArrayOf(0f, 0.55f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawPath(fillPath, fillPaint)
        fillPaint.shader = null

        // Stroke the solar curve line
        linePaint.style = Paint.Style.STROKE
        linePaint.strokeWidth = dp(if (isLarge || isWide) 3.2f else 2.5f)
        linePaint.strokeCap = Paint.Cap.ROUND
        linePaint.shader = LinearGradient(
            ptsX.first(),
            0f,
            ptsX.last(),
            0f,
            intArrayOf(
                Color.parseColor("#71717A"),
                Color.parseColor("#F59E0B"),
                Color.parseColor("#FBBF24"),
                Color.parseColor("#71717A")
            ),
            floatArrayOf(0f, 0.30f, 0.70f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawPath(curvePath, linePaint)
        linePaint.shader = null

        // Subtle vertical guides + bottom labels & times
        guidePaint.style = Paint.Style.STROKE
        guidePaint.strokeWidth = dp(0.9f)

        labelPaint.textAlign = Paint.Align.CENTER
        labelPaint.textSize = sp(
            when {
                isWide && isLarge -> 16f
                isWide -> 14.5f
                isLarge -> 13f
                isMedium -> 12f
                else -> 11f
            }
        )
        labelPaint.typeface = regularTypeface

        timePaint.textAlign = Paint.Align.CENTER
        timePaint.textSize = sp(
            when {
                isWide && isLarge -> 19f
                isWide -> 17.5f
                isLarge -> 15f
                isMedium -> 13.5f
                else -> 12f
            }
        )
        timePaint.typeface = boldTypeface

        val nameBaselineY = chartBottom + dp(if (isWide) 19f else if (isLarge) 17f else 15f)
        val timeBaselineY = chartBottom + dp(if (isWide) 42f else if (isLarge) 37f else 33f)

        for (i in 0 until count) {
            val entry = entries[i]
            val x = ptsX[i]
            val y = ptsY[i]
            val isNext = entry.key == nextKey
            val isPassed = !isNext && entry.minutesOfDay <= nowMinutes
            val isSolarEdge = entry.key == PrayerKey.SUNRISE || entry.key == PrayerKey.MAGHRIB

            guidePaint.color = if (isNext) {
                Color.argb(145, 244, 244, 245)
            } else {
                Color.argb(40, 161, 161, 170)
            }
            canvas.drawLine(x, y + dp(5f), x, chartBottom, guidePaint)

            if (isNext) {
                dotPaint.style = Paint.Style.FILL
                dotPaint.color = Color.argb(68, 244, 244, 245)
                canvas.drawCircle(x, y, dp(if (isLarge) 11.5f else 9.5f), dotPaint)
            }

            dotPaint.style = Paint.Style.FILL
            dotPaint.color = when {
                isNext -> Color.parseColor("#FAFAFA")
                isSolarEdge -> Color.parseColor("#F59E0B")
                isPassed -> Color.parseColor("#52525B")
                else -> Color.parseColor("#A1A1AA")
            }
            val dotRadius = dp(
                when {
                    isNext && isLarge -> 5.6f
                    isNext -> 4.6f
                    isLarge -> 4.2f
                    else -> 3.4f
                }
            )
            canvas.drawCircle(x, y, dotRadius, dotPaint)

            if (isNext) {
                dotPaint.style = Paint.Style.STROKE
                dotPaint.strokeWidth = dp(1.6f)
                dotPaint.color = Color.WHITE
                canvas.drawCircle(x, y, dotRadius, dotPaint)
                dotPaint.style = Paint.Style.FILL
            }

            labelPaint.color = when {
                isNext -> Color.parseColor("#FAFAFA")
                isPassed -> Color.argb(145, 161, 161, 170)
                else -> Color.parseColor("#D4D4D8")
            }
            labelPaint.typeface = if (isNext) boldTypeface else regularTypeface
            val title = if (isThai) entry.key.thLabel else entry.key.enLabel
            canvas.drawText(title, x, nameBaselineY, labelPaint)

            timePaint.color = when {
                isNext -> Color.WHITE
                isPassed -> Color.argb(150, 203, 213, 225)
                else -> Color.parseColor("#F1F5F9")
            }
            timePaint.typeface = boldTypeface
            canvas.drawText(entry.timeText, x, timeBaselineY, timePaint)
        }

        // Current time marker (Sun during daylight, Moon/cyan dot at night)
        drawNowMarker(canvas, entries, ptsX, ptsY, nowMinutes)
    }

    private fun drawNowMarker(
        canvas: Canvas,
        entries: List<PrayerTimeEntry>,
        ptsX: FloatArray,
        ptsY: FloatArray,
        nowMinutes: Int
    ) {
        if (entries.size < 2) return
        val firstMin = entries.first().minutesOfDay
        val lastMin = entries.last().minutesOfDay

        var markerX = ptsX.first()
        var markerY = ptsY.first()

        when {
            nowMinutes <= firstMin -> {
                markerX = ptsX.first()
                markerY = ptsY.first()
            }
            nowMinutes >= lastMin -> {
                markerX = ptsX.last()
                markerY = ptsY.last()
            }
            else -> {
                for (i in 0 until entries.size - 1) {
                    val m0 = entries[i].minutesOfDay
                    val m1 = entries[i + 1].minutesOfDay
                    if (nowMinutes in m0..m1 && m1 > m0) {
                        val t = (nowMinutes - m0).toFloat() / (m1 - m0).toFloat()
                        val midX = (ptsX[i] + ptsX[i + 1]) / 2f
                        markerX = cubicEval(t, ptsX[i], midX, midX, ptsX[i + 1])
                        markerY = cubicEval(t, ptsY[i], ptsY[i], ptsY[i + 1], ptsY[i + 1])
                        break
                    }
                }
            }
        }

        val sunriseMin = entries.firstOrNull { it.key == PrayerKey.SUNRISE }?.minutesOfDay ?: 360
        val maghribMin = entries.firstOrNull { it.key == PrayerKey.MAGHRIB }?.minutesOfDay ?: 1080
        val isDaylight = nowMinutes in sunriseMin..maghribMin
        val orbColor = if (isDaylight) Color.parseColor("#FBBF24") else Color.parseColor("#E4E4E7")

        dotPaint.style = Paint.Style.FILL
        dotPaint.shader = RadialGradient(
            markerX,
            markerY,
            dp(12f),
            intArrayOf(
                Color.argb(140, Color.red(orbColor), Color.green(orbColor), Color.blue(orbColor)),
                Color.TRANSPARENT
            ),
            null,
            Shader.TileMode.CLAMP
        )
        canvas.drawCircle(markerX, markerY, dp(12f), dotPaint)
        dotPaint.shader = null

        dotPaint.color = orbColor
        canvas.drawCircle(markerX, markerY, dp(4.8f), dotPaint)
    }

    private fun cubicEval(t: Float, p0: Float, p1: Float, p2: Float, p3: Float): Float {
        val u = 1f - t
        return (u * u * u * p0) +
            (3f * u * u * t * p1) +
            (3f * u * t * t * p2) +
            (t * t * t * p3)
    }
}

@Composable
fun PrayerSolarChartCanvas(
    entries: List<PrayerTimeEntry>,
    nextKey: PrayerKey?,
    nowMinutes: Int,
    isThai: Boolean,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val density = androidx.compose.ui.platform.LocalDensity.current.density
    val painter = remember(density) {
        PrayerSolarChartPainter(
            density = density,
            regularTypeface = ResourcesCompat.getFont(context, R.font.ibm_plex_sans_thai_regular) ?: Typeface.DEFAULT,
            boldTypeface = ResourcesCompat.getFont(context, R.font.ibm_plex_sans_thai_bold) ?: Typeface.DEFAULT_BOLD
        )
    }

    Canvas(modifier = modifier) {
        drawIntoCanvas { canvas ->
            painter.draw(
                canvas = canvas.nativeCanvas,
                width = size.width.toInt(),
                height = size.height.toInt(),
                entries = entries,
                nextKey = nextKey,
                nowMinutes = nowMinutes,
                isThai = isThai
            )
        }
    }
}
