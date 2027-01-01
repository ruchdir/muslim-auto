package com.ruchdir.muslimauto.car

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.view.View
import android.view.animation.LinearInterpolator
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

/**
 * The circle behind the voice window's microphone. Rings spread out while it listens and bars
 * move while it answers, so it is plain at a glance that voice control is running.
 */
internal class VoicePulseView(context: Context) : View(context) {

    enum class Mode { STILL, LISTENING, SPEAKING }

    var mode = Mode.STILL
        set(value) {
            field = value
            syncAnimation()
            invalidate()
        }

    /** How loud the speaker is, from 0 to 1. */
    var level = 0f

    var color = Color.parseColor("#B4B5BB")
        set(value) {
            field = value
            invalidate()
        }

    val isAnimating: Boolean
        get() = animator.isStarted

    private var phase = 0f
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeCap = Paint.Cap.ROUND }
    private val stroke = context.carDp(2).toFloat()
    private val animator = ValueAnimator.ofFloat(0f, 1f).apply {
        duration = 1_600L
        repeatCount = ValueAnimator.INFINITE
        interpolator = LinearInterpolator()
        addUpdateListener {
            phase = it.animatedValue as Float
            invalidate()
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        syncAnimation()
    }

    override fun onDetachedFromWindow() {
        animator.cancel()
        super.onDetachedFromWindow()
    }

    override fun onVisibilityAggregated(isVisible: Boolean) {
        super.onVisibilityAggregated(isVisible)
        syncAnimation()
    }

    /** Frames are only drawn while there is something on screen to move. */
    private fun syncAnimation() {
        val run = mode != Mode.STILL && isAttachedToWindow && isShown
        if (run && !animator.isStarted) animator.start()
        if (!run && animator.isStarted) animator.cancel()
    }

    override fun onDraw(canvas: Canvas) {
        val x = width / 2f
        val y = height / 2f
        val outer = minOf(width, height) / 2f - stroke
        val core = outer * 0.6f
        paint.color = color

        if (mode == Mode.LISTENING) {
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = stroke
            repeat(RINGS) { ring ->
                val spread = (phase + ring / RINGS.toFloat()) % 1f
                paint.alpha = ((1f - spread) * 190).toInt()
                canvas.drawCircle(x, y, core + (outer - core) * spread, paint)
            }
        }

        val swell = if (mode == Mode.LISTENING) 1f + level * 0.2f else 1f
        paint.style = Paint.Style.FILL
        paint.alpha = 38
        canvas.drawCircle(x, y, core * swell, paint)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = stroke
        paint.alpha = 255
        canvas.drawCircle(x, y, core * swell, paint)

        if (mode == Mode.SPEAKING) {
            paint.strokeWidth = core * 0.14f
            val gap = core * 0.28f
            repeat(BARS) { bar ->
                val wave = abs(sin(2.0 * PI * (phase + bar * 0.17))).toFloat()
                val half = core * (0.1f + 0.38f * wave)
                val barX = x + (bar - (BARS - 1) / 2f) * gap
                canvas.drawLine(barX, y - half, barX, y + half, paint)
            }
        }
    }

    private companion object {
        const val RINGS = 3
        const val BARS = 5
    }
}
