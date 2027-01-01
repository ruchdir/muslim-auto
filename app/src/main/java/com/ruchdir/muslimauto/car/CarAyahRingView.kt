package com.ruchdir.muslimauto.car

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import kotlin.math.min

/**
 * The ring round the play key: how far through the surah the recitation is. A short surah has one
 * segment for each ayah; a long one, a plain arc.
 */
internal class CarAyahRingView(context: Context, private val key: View) : FrameLayout(context) {

    private var ayah = 0
    private var total = 0

    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val bounds = RectF()

    init {
        setWillNotDraw(false)
        addView(key, LayoutParams(0, 0, Gravity.CENTER))
    }

    fun bind(ayah: Int, total: Int) {
        if (this.ayah == ayah && this.total == total) return
        this.ayah = ayah
        this.total = total
        invalidate()
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val size = min(MeasureSpec.getSize(widthMeasureSpec), MeasureSpec.getSize(heightMeasureSpec))
        // The key fills the middle, and is never smaller than a car target.
        val inside = maxOf((size * KEY_SHARE).toInt(), carDp(CarPage.TOUCH))
        key.layoutParams.width = inside
        key.layoutParams.height = inside
        super.onMeasure(widthMeasureSpec, heightMeasureSpec)
    }

    override fun onDraw(canvas: Canvas) {
        val size = min(width, height).toFloat()
        val thick = size * 0.03f
        val radius = size / 2f - thick
        if (radius <= 0f) return
        bounds.set(width / 2f - radius, height / 2f - radius, width / 2f + radius, height / 2f + radius)

        if (total in 1..MAX_SEGMENTS) {
            val step = 360f / total
            val gap = if (total == 1) 0f else min(3f, step * 0.2f)
            for (index in 1..total) {
                val from = (index - 1) * step + gap / 2f
                when {
                    index < ayah -> arc(canvas, thick, from, step - gap, CarPalette.TRACE, 0.55f)
                    index == ayah -> arc(canvas, thick, from, step - gap, CarPalette.HIGHLIGHT, 1f)
                    else -> arc(canvas, thick, from, step - gap, CarPalette.LINE, 0.4f)
                }
            }
        } else {
            arc(canvas, thick, 0f, 360f, CarPalette.LINE, 0.4f)
            if (total > 0 && ayah > 0) arc(canvas, thick, 0f, 360f * ayah.coerceAtMost(total) / total, CarPalette.HIGHLIGHT, 0.8f)
        }
    }

    /** One stretch of the ring, from twelve o'clock. */
    private fun arc(canvas: Canvas, thick: Float, from: Float, sweep: Float, color: Int, weight: Float) {
        stroke.color = color
        stroke.strokeWidth = thick * weight
        canvas.drawArc(bounds, from - 90f, sweep, false, stroke)
    }

    private companion object {
        const val MAX_SEGMENTS = 20
        const val KEY_SHARE = 0.68f
    }
}
