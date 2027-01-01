package com.ruchdir.muslimauto.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.view.View
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.res.ResourcesCompat
import com.ruchdir.muslimauto.R
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Google Maps–style "Heading-Up" Qibla radar graphic:
 * - Top of screen (12 o'clock) ALWAYS represents the front of the car / screen.
 * - Outer compass ring rotates dynamically against the current car/screen heading.
 * - Golden/Emerald turn sector & Kaaba pointer show the exact angle to turn Left or Right from the car nose.
 */
class QiblaCompassPainter(
    private val density: Float,
    private val regularTypeface: Typeface = Typeface.DEFAULT,
    private val boldTypeface: Typeface = Typeface.DEFAULT_BOLD
) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val arcPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()
    private val arcRect = RectF()
    private val carRect = RectF()

    private fun dp(v: Float): Float = v * density
    private fun sp(v: Float): Float = v * density

    fun draw(
        canvas: Canvas,
        width: Int,
        height: Int,
        qiblaTrueDeg: Int,
        headingDeg: Float,
        turnDeg: Int,
        isThai: Boolean
    ) {
        if (width <= 0 || height <= 0) return

        val cx = width / 2f
        val cy = height / 2f
        val radius = (min(width, height) * 0.44f).coerceAtLeast(dp(56f))
        val aligned = abs(turnDeg) <= 8

        val accentColor = if (aligned) Color.parseColor("#22C55E") else Color.parseColor("#FBBF24")
        val dimRingColor = Color.parseColor("#2C2C36")

        // 1. Subtle radial radar backdrop
        paint.style = Paint.Style.FILL
        paint.shader = RadialGradient(
            cx,
            cy,
            radius * 1.15f,
            intArrayOf(
                Color.argb(if (aligned) 44 else 30, Color.red(accentColor), Color.green(accentColor), Color.blue(accentColor)),
                Color.argb(14, 24, 24, 30),
                Color.TRANSPARENT
            ),
            floatArrayOf(0f, 0.7f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawCircle(cx, cy, radius * 1.1f, paint)
        paint.shader = null

        // 2. Forward car beam cone pointing straight UP (12 o'clock = screen top)
        val beamRadius = radius * 0.90f
        path.reset()
        path.moveTo(cx, cy)
        val leftRad = Math.toRadians((-90.0 - 20.0))
        path.lineTo(cx + (beamRadius * cos(leftRad)).toFloat(), cy + (beamRadius * sin(leftRad)).toFloat())
        arcRect.set(cx - beamRadius, cy - beamRadius, cx + beamRadius, cy + beamRadius)
        path.arcTo(arcRect, -110f, 40f, false)
        path.close()
        paint.shader = LinearGradient(
            cx,
            cy,
            cx,
            cy - beamRadius,
            intArrayOf(
                Color.argb(54, 228, 228, 231),
                Color.argb(10, 228, 228, 231),
                Color.TRANSPARENT
            ),
            floatArrayOf(0f, 0.6f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawPath(path, paint)
        paint.shader = null

        // Dashed 12 o'clock car-forward axis line
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = dp(1.2f)
        paint.color = Color.argb(120, 228, 228, 231)
        paint.pathEffect = DashPathEffect(floatArrayOf(dp(4f), dp(4f)), 0f)
        canvas.drawLine(cx, cy - dp(24f), cx, cy - radius * 0.96f, paint)
        paint.pathEffect = null

        // 3. Outer compass circle + ticks + rotating N/E/S/W labels
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = dp(1.5f)
        paint.color = dimRingColor
        canvas.drawCircle(cx, cy, radius, paint)

        paint.strokeWidth = dp(1.0f)
        paint.color = Color.argb(70, 161, 161, 170)
        canvas.drawCircle(cx, cy, radius * 0.66f, paint)

        // Compass ticks every 15 deg, rotated by -headingDeg relative to 12 o'clock
        for (deg in 0 until 360 step 15) {
            val screenAngleDeg = -90.0 + deg - headingDeg
            val rad = Math.toRadians(screenAngleDeg)
            val isCardinal = deg % 90 == 0
            val innerFactor = if (isCardinal) 0.87f else if (deg % 45 == 0) 0.91f else 0.94f
            paint.color = when {
                deg == 0 -> Color.parseColor("#F87171")
                isCardinal -> Color.parseColor("#D4D4D8")
                else -> Color.parseColor("#52525B")
            }
            paint.strokeWidth = dp(if (isCardinal) 2.2f else 1.1f)
            canvas.drawLine(
                cx + (radius * innerFactor * cos(rad)).toFloat(),
                cy + (radius * innerFactor * sin(rad)).toFloat(),
                cx + (radius * 0.99f * cos(rad)).toFloat(),
                cy + (radius * 0.99f * sin(rad)).toFloat(),
                paint
            )
        }

        // Cardinal letters N / E / S / W outside/inside ring
        val cardinals = listOf(0 to "N", 90 to "E", 180 to "S", 270 to "W")
        textPaint.textAlign = Paint.Align.CENTER
        textPaint.typeface = boldTypeface
        textPaint.textSize = sp(12.5f)
        val cardinalRadius = radius * 0.77f
        cardinals.forEach { (deg, label) ->
            val rad = Math.toRadians(-90.0 + deg - headingDeg)
            val tx = cx + (cardinalRadius * cos(rad)).toFloat()
            val ty = cy + (cardinalRadius * sin(rad)).toFloat() + sp(4.5f)
            textPaint.color = if (deg == 0) Color.parseColor("#F87171") else Color.parseColor("#A1A1AA")
            canvas.drawText(label, tx, ty, textPaint)
        }

        // "FRONT" / "หน้ารถ" badge at 12 o'clock rim
        textPaint.textSize = sp(10.5f)
        textPaint.typeface = boldTypeface
        textPaint.color = Color.parseColor("#E4E4E7")
        canvas.drawText(if (isThai) "▲ หน้ารถ" else "▲ FRONT", cx, cy - radius - dp(7f), textPaint)

        // 4. Curved Turn Angle Arc from 12 o'clock (-90°) to turnDeg
        val sweep = turnDeg.toFloat()
        if (abs(turnDeg) > 2) {
            val sweepRadius = radius * 0.56f
            arcRect.set(cx - sweepRadius, cy - sweepRadius, cx + sweepRadius, cy + sweepRadius)
            arcPaint.style = Paint.Style.STROKE
            arcPaint.strokeWidth = dp(5f)
            arcPaint.strokeCap = Paint.Cap.ROUND
            arcPaint.color = Color.argb(185, Color.red(accentColor), Color.green(accentColor), Color.blue(accentColor))
            canvas.drawArc(arcRect, -90f, sweep, false, arcPaint)
        }

        // 5. Qibla Direction Line + Kaaba Badge at (-90 + turnDeg)
        val qiblaScreenDeg = -90.0 + turnDeg
        val qiblaRad = Math.toRadians(qiblaScreenDeg)
        val tipR = radius * 0.90f
        val qx = cx + (tipR * cos(qiblaRad)).toFloat()
        val qy = cy + (tipR * sin(qiblaRad)).toFloat()

        // Glowing shaft from car center toward Kaaba
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = dp(3.8f)
        paint.strokeCap = Paint.Cap.ROUND
        paint.color = accentColor
        canvas.drawLine(
            cx + (dp(22f) * cos(qiblaRad)).toFloat(),
            cy + (dp(22f) * sin(qiblaRad)).toFloat(),
            qx,
            qy,
            paint
        )

        // Kaaba gold-bordered square marker at Qibla tip
        val kaabaSize = dp(13f)
        canvas.save()
        canvas.translate(qx, qy)
        paint.style = Paint.Style.FILL
        paint.color = Color.parseColor("#09090B")
        carRect.set(-kaabaSize, -kaabaSize, kaabaSize, kaabaSize)
        canvas.drawRoundRect(carRect, dp(4f), dp(4f), paint)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = dp(2.2f)
        paint.color = accentColor
        canvas.drawRoundRect(carRect, dp(4f), dp(4f), paint)
        // Gold Kiswah band inside Kaaba icon
        paint.style = Paint.Style.FILL
        paint.color = Color.parseColor("#FBBF24")
        canvas.drawRect(-kaabaSize + dp(3f), -dp(4.5f), kaabaSize - dp(3f), -dp(1.8f), paint)
        canvas.restore()

        // 6. Top-Down Minimalist Car Icon at center facing 12 o'clock (UP)
        val carW = dp(13f)
        val carH = dp(21f)
        // Car body
        paint.style = Paint.Style.FILL
        paint.color = Color.parseColor("#27272F")
        carRect.set(cx - carW, cy - carH, cx + carW, cy + carH)
        canvas.drawRoundRect(carRect, dp(7f), dp(7f), paint)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = dp(1.8f)
        paint.color = Color.parseColor("#E4E4E7")
        canvas.drawRoundRect(carRect, dp(7f), dp(7f), paint)
        // Windshield (top half, indicating front = UP)
        paint.style = Paint.Style.FILL
        paint.color = Color.parseColor("#38BDF8")
        carRect.set(cx - carW * 0.68f, cy - carH * 0.56f, cx + carW * 0.68f, cy - carH * 0.14f)
        canvas.drawRoundRect(carRect, dp(3f), dp(3f), paint)
        // Headlight dots on top edge
        paint.color = Color.parseColor("#FAFAFA")
        canvas.drawCircle(cx - carW * 0.52f, cy - carH + dp(2.8f), dp(2.0f), paint)
        canvas.drawCircle(cx + carW * 0.52f, cy - carH + dp(2.8f), dp(2.0f), paint)

        // Bottom true-north degree badge inside/below ring
        textPaint.textSize = sp(10.5f)
        textPaint.typeface = regularTypeface
        textPaint.color = Color.parseColor("#A1A1AA")
        val hRounded = ((headingDeg % 360f) + 360f).roundToInt() % 360
        val footerText = if (isThai) {
            "หน้ารถ $hRounded° · กิบลัตจริง $qiblaTrueDeg°"
        } else {
            "Car $hRounded° · Qibla $qiblaTrueDeg°"
        }
        canvas.drawText(footerText, cx, cy + radius + dp(16f), textPaint)
    }
}

class QiblaCompassView(context: Context) : View(context) {
    private val painter = QiblaCompassPainter(
        density = context.resources.displayMetrics.density,
        regularTypeface = ResourcesCompat.getFont(context, R.font.ibm_plex_sans_thai_regular) ?: Typeface.DEFAULT,
        boldTypeface = ResourcesCompat.getFont(context, R.font.ibm_plex_sans_thai_bold) ?: Typeface.DEFAULT_BOLD
    )
    private var qiblaTrueDeg: Int = 287
    private var headingDeg: Float = 0f
    private var turnDeg: Int = -73
    private var isThai: Boolean = true

    fun bind(qiblaTrueDeg: Int, headingDeg: Float, turnDeg: Int, isThai: Boolean) {
        this.qiblaTrueDeg = qiblaTrueDeg
        this.headingDeg = headingDeg
        this.turnDeg = turnDeg
        this.isThai = isThai
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        painter.draw(canvas, width, height, qiblaTrueDeg, headingDeg, turnDeg, isThai)
    }
}

@Composable
fun QiblaCompassCanvas(
    qiblaTrueDeg: Int,
    headingDeg: Float,
    turnDeg: Int,
    isThai: Boolean,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val density = androidx.compose.ui.platform.LocalDensity.current.density
    val painter = remember(density) {
        QiblaCompassPainter(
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
                qiblaTrueDeg = qiblaTrueDeg,
                headingDeg = headingDeg,
                turnDeg = turnDeg,
                isThai = isThai
            )
        }
    }
}
