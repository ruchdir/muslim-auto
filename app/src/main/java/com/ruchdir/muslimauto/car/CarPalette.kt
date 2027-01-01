package com.ruchdir.muslimauto.car

import android.content.Context
import android.graphics.drawable.GradientDrawable
import android.util.TypedValue
import android.view.View
import kotlin.math.roundToInt

/**
 * The astrolabe look of the car screen: deep petrol surfaces, warm ivory ink, hairlines instead of
 * cards, and brass for what is on, next or being recited.
 */
internal object CarPalette {
    val BACKGROUND = 0xFF0B2526.toInt()
    /** The side menu, a step darker than the page beside it. */
    val RAIL = 0xFF071A1B.toInt()
    val CARD = 0xFF0F2D2E.toInt()
    val KEY = 0xFF143637.toInt()
    val LINE = 0xFF2F5250.toInt()
    val OUTLINE = 0xFF3F6561.toInt()
    val TEXT = 0xFFE8E4D8.toInt()
    val ITEM = 0xFFCFD6CD.toInt()
    val MUTED = 0xFFAFC3BD.toInt()
    val PASSED = 0xFF93ACA5.toInt()
    val HIGHLIGHT = 0xFFC2A56D.toInt()
    val ON_HIGHLIGHT = 0xFF071A1B.toInt()
    /** Marks on the highlight that matter less than dark ones, still 3:1 against it. */
    val ON_HIGHLIGHT_SOFT = 0xFF3F4A33.toInt()
    /** The menu entry in use, behind glass. */
    val SELECTED = 0xFF17393A.toInt()
    val SELECTED_CONTENT = 0xFFFFFFFF.toInt()
    val ON_HIGHLIGHT_MUTED = 0xFF10292A.toInt()
    val BACK = 0xFFF87171.toInt()
    val GOLD_CURRENT = 0xFFE6C47E.toInt()
    /** Brass that has been passed on the dial. */
    val TRACE = 0xFF8C7B55.toInt()
}

internal fun Context.carDp(value: Int): Int = TypedValue.applyDimension(
    TypedValue.COMPLEX_UNIT_DIP,
    value.toFloat(),
    resources.displayMetrics
).roundToInt()

internal fun View.carDp(value: Int): Int = context.carDp(value)

internal fun View.roundedFill(color: Int, radiusDp: Int, strokeColor: Int? = null): GradientDrawable =
    GradientDrawable().apply {
        setColor(color)
        cornerRadius = carDp(radiusDp).toFloat()
        if (strokeColor != null) setStroke(carDp(1), strokeColor)
    }

internal fun ovalFill(color: Int): GradientDrawable =
    GradientDrawable().apply {
        shape = GradientDrawable.OVAL
        setColor(color)
    }

internal fun View.outlinedOvalFill(color: Int, strokeColor: Int): GradientDrawable =
    ovalFill(color).apply { setStroke(carDp(1), strokeColor) }
