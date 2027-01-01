package com.ruchdir.muslimauto.car

import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable

/**
 * The "liquid glass" material: a see-through pane with a soft sheen and a rim that catches light
 * from the top left. Android cannot blur the video or web page behind a view, so what is behind
 * stays visible rather than frosted.
 */
internal class GlassDrawable(
    private val radiusPx: Float,
    private val rimPx: Float
) : Drawable() {

    private val box = RectF()
    private val body = Paint(Paint.ANTI_ALIAS_FLAG)
    private val sheen = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rim = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = rimPx
    }

    override fun onBoundsChange(bounds: Rect) {
        box.set(bounds)
        box.inset(rimPx / 2f, rimPx / 2f)
        val top = box.top
        val bottom = box.bottom
        body.shader = LinearGradient(
            0f, top, 0f, bottom,
            intArrayOf(0xD1414145.toInt(), 0xD13B3B3F.toInt()),
            null, Shader.TileMode.CLAMP
        )
        sheen.shader = LinearGradient(
            0f, top, 0f, top + box.height() * 0.45f,
            0x12FFFFFF, 0x00FFFFFF, Shader.TileMode.CLAMP
        )
        rim.shader = LinearGradient(
            box.left, top, box.right, bottom,
            intArrayOf(0x80FFFFFF.toInt(), 0x1AFFFFFF, 0x14FFFFFF, 0x4DFFFFFF),
            floatArrayOf(0f, 0.35f, 0.7f, 1f), Shader.TileMode.CLAMP
        )
    }

    override fun draw(canvas: Canvas) {
        val radius = radiusPx.coerceAtMost(minOf(box.width(), box.height()) / 2f)
        canvas.drawRoundRect(box, radius, radius, body)
        canvas.drawRoundRect(box, radius, radius, sheen)
        canvas.drawRoundRect(box, radius, radius, rim)
    }

    override fun setAlpha(alpha: Int) {
        body.alpha = alpha
        sheen.alpha = alpha
        rim.alpha = alpha
    }

    override fun setColorFilter(colorFilter: ColorFilter?) {
        body.colorFilter = colorFilter
    }

    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
}

/**
 * Marks the menu entry in use with a capsule: darker than the glass around it, or grey on the
 * plain black menu. Its icon and name stay white.
 */
internal fun selectedPill(glass: Boolean): GradientDrawable = GradientDrawable().apply {
    // Drawn no rounder than half the shorter side.
    cornerRadius = 10_000f
    setColor(if (glass) 0x80000000.toInt() else CarPalette.SELECTED)
}

/** Soft grey light behind a glass pane, so the glass has something to show through on black. */
internal class GlassBackdropDrawable : Drawable() {

    private val upper = Paint()
    private val lower = Paint()

    override fun onBoundsChange(bounds: Rect) {
        fun glow(x: Float, y: Float, radius: Float, color: Int) =
            RadialGradient(x, y, radius.coerceAtLeast(1f), color, 0x00000000, Shader.TileMode.CLAMP)
        val w = bounds.width().toFloat()
        val h = bounds.height().toFloat()
        upper.shader = glow(bounds.left + w * 0.15f, bounds.top + h * 0.18f, h * 0.4f, 0x66A9ADBA)
        lower.shader = glow(bounds.left + w * 0.9f, bounds.top + h * 0.75f, h * 0.45f, 0x4D7E8494)
    }

    override fun draw(canvas: Canvas) {
        canvas.drawRect(bounds, upper)
        canvas.drawRect(bounds, lower)
    }

    override fun setAlpha(alpha: Int) {
        upper.alpha = alpha
        lower.alpha = alpha
    }

    override fun setColorFilter(colorFilter: ColorFilter?) {
        upper.colorFilter = colorFilter
    }

    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
}
