package com.ruchdir.muslimauto.car

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import com.ruchdir.muslimauto.R
import com.ruchdir.muslimauto.home.DayDial
import com.ruchdir.muslimauto.home.PrayerKey
import com.ruchdir.muslimauto.home.PrayerTimeEntry
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * The 24-hour dial on Home, after the astrolabe: hour marks round the rim, a brass arc for how far
 * the day or night has gone, a mark for each prayer and the next one named in the middle.
 */
internal class CarDayDialView(context: Context) : FrameLayout(context) {

    data class Model(
        val entries: List<PrayerTimeEntry>,
        val nextKey: PrayerKey?,
        val nowMinutes: Int,
        val isThai: Boolean
    )

    private val nameText = line(R.font.taviraj_extralight, CarPalette.TEXT)
    private val timeText = line(R.font.cormorant_garamond_medium, CarPalette.TEXT).apply {
        fontFeatureSettings = "lnum"
    }
    private val countdownText = line(R.font.ibm_plex_sans_thai_regular, CarPalette.HIGHLIGHT)
    private val centre = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER_HORIZONTAL
        addView(nameText)
        addView(timeText)
        addView(countdownText)
    }

    private var model: Model? = null

    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = context.carFont(R.font.ibm_plex_sans_thai_regular)
        textSize = TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP, CarPage.SECONDARY_SP, resources.displayMetrics
        )
    }
    private val diamond = Path()
    private val ring = RectF()

    init {
        setWillNotDraw(false)
        isClickable = true
        isFocusable = true
        addView(centre, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT, Gravity.CENTER))
    }

    private fun line(font: Int, color: Int) = TextView(context).apply {
        typeface = context.carFont(font)
        setTextColor(color)
        maxLines = 1
        gravity = Gravity.CENTER
    }

    /** [name] stands alone, such as while the times load, when [time] is empty. */
    fun bind(name: String, time: String, countdown: String, next: Model?) {
        nameText.showText(name)
        timeText.showText(time)
        countdownText.showText(countdown)
        timeText.visibility = if (time.isEmpty()) View.GONE else View.VISIBLE
        countdownText.visibility = if (countdown.isEmpty()) View.GONE else View.VISIBLE
        if (model != next) {
            model = next
            invalidate()
        }
    }

    private fun radius(width: Int, height: Int): Float = min(width, height) / 2f - carDp(2)

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        // The words in the middle grow with the dial, and never fall below the smallest car text.
        val r = radius(MeasureSpec.getSize(widthMeasureSpec), MeasureSpec.getSize(heightMeasureSpec))
        val density = resources.displayMetrics.density
        fun size(view: TextView, share: Float, least: Float) {
            val dp = maxOf(least, r * share / density).roundToInt().toFloat()
            val px = dp * density
            if (view.textSize != px) view.setTextSize(TypedValue.COMPLEX_UNIT_DIP, dp)
        }
        size(nameText, 0.18f, 24f)
        size(timeText, 0.34f, 40f)
        size(countdownText, 0.08f, CarPage.SECONDARY_SP)
        super.onMeasure(widthMeasureSpec, heightMeasureSpec)
    }

    override fun onDraw(canvas: Canvas) {
        val r = radius(width, height)
        if (r <= 0f) return
        val cx = width / 2f
        val cy = height / 2f
        val inner = r * INNER

        // Every quarter hour on the rim, the hours longer and in brass.
        for (quarter in 0 until 96) {
            val hour = quarter % 4 == 0
            stroke.color = if (hour) CarPalette.HIGHLIGHT else CarPalette.OUTLINE
            stroke.strokeWidth = r * 0.006f
            val angle = Math.toRadians(quarter * 3.75)
            val from = r - r * (if (hour) 0.062f else 0.034f)
            val ux = cos(angle).toFloat()
            val uy = sin(angle).toFloat()
            canvas.drawLine(cx + from * ux, cy + from * uy, cx + r * ux, cy + r * uy, stroke)
        }

        ring.set(cx - inner, cy - inner, cx + inner, cy + inner)
        stroke.color = CarPalette.LINE
        stroke.strokeWidth = carDp(1).toFloat()
        canvas.drawCircle(cx, cy, inner, stroke)

        val model = model ?: return
        val period = DayDial.period(model.entries, model.nowMinutes)
        if (period != null) {
            stroke.color = CarPalette.TRACE
            stroke.strokeWidth = r * 0.011f
            canvas.drawArc(
                ring,
                DayDial.angle(period.fromMinutes),
                DayDial.sweep(period.fromMinutes, period.toMinutes),
                false,
                stroke
            )
            stroke.color = CarPalette.HIGHLIGHT
            stroke.strokeWidth = r * 0.022f
            canvas.drawArc(
                ring,
                DayDial.angle(period.fromMinutes),
                DayDial.sweep(period.fromMinutes, model.nowMinutes),
                false,
                stroke
            )
        }

        val prayers = DayDial.prayers(model.entries)
        prayers.forEach { entry ->
            val next = entry.key == model.nextKey
            val angle = Math.toRadians(DayDial.angle(entry.minutesOfDay).toDouble())
            val x = cx + inner * cos(angle).toFloat()
            val y = cy + inner * sin(angle).toFloat()
            val half = r * if (next) 0.042f else 0.028f
            diamond.reset()
            diamond.moveTo(x, y - half)
            diamond.lineTo(x + half, y)
            diamond.lineTo(x, y + half)
            diamond.lineTo(x - half, y)
            diamond.close()
            // The next one is told apart by shape: larger and hollow.
            fill.color = if (next) CarPalette.BACKGROUND else CarPalette.TEXT
            canvas.drawPath(diamond, fill)
            if (next) {
                stroke.color = CarPalette.TEXT
                stroke.strokeWidth = carDp(2).toFloat()
                canvas.drawPath(diamond, stroke)
            }
        }

        // Where the present is.
        val now = Math.toRadians(DayDial.angle(model.nowMinutes).toDouble())
        fill.color = CarPalette.HIGHLIGHT
        canvas.drawCircle(
            cx + inner * cos(now).toFloat(),
            cy + inner * sin(now).toFloat(),
            r * 0.052f,
            fill
        )

        drawLabels(canvas, model, prayers, cx, cy, inner - r * 0.075f)
    }

    /**
     * Names the marks, just inside the ring. A small dial has no room for them all: one that would
     * run into the middle or into another is left out, the next prayer being placed first.
     */
    private fun drawLabels(
        canvas: Canvas,
        model: Model,
        prayers: List<PrayerTimeEntry>,
        cx: Float,
        cy: Float,
        reach: Float
    ) {
        val taken = mutableListOf<Rect>()
        (0 until centre.childCount).map { centre.getChildAt(it) as TextView }
            .filter { it.visibility == View.VISIBLE }
            .forEach { view ->
                val half = (view.paint.measureText(view.text.toString()) / 2f).roundToInt() + carDp(4)
                val middle = centre.left + view.left + view.width / 2
                taken += Rect(middle - half, centre.top + view.top, middle + half, centre.top + view.bottom)
            }
        val metrics = labelPaint.fontMetrics
        val height = metrics.descent - metrics.ascent
        prayers.sortedByDescending { it.key == model.nextKey }.forEach { entry ->
            val next = entry.key == model.nextKey
            val name = if (model.isThai) entry.key.thLabel else entry.key.enLabel
            val text = if (next) name else "$name ${entry.timeText}"
            val width = labelPaint.measureText(text)
            val angle = Math.toRadians(DayDial.angle(entry.minutesOfDay).toDouble())
            val ux = cos(angle).toFloat()
            val uy = sin(angle).toFloat()
            val x = cx + reach * ux
            val y = cy + reach * uy
            val left = x - width * ((ux + 1f) / 2f)
            val top = y - height * ((uy + 1f) / 2f)
            val rect = Rect(left.toInt(), top.toInt(), (left + width).toInt(), (top + height).toInt())
            if (taken.none { Rect.intersects(it, rect) }) {
                taken += rect
                labelPaint.color = if (next) CarPalette.TEXT else CarPalette.MUTED
                canvas.drawText(text, left, top - metrics.ascent, labelPaint)
            }
        }
    }

    private companion object {
        /** The ring the arc and the marks sit on, as a share of the rim. */
        const val INNER = 0.9f
    }
}
