package com.ruchdir.muslimauto.car

import android.content.Context
import android.graphics.drawable.GradientDrawable
import android.util.TypedValue
import android.view.View
import kotlin.math.roundToInt

/**
 * Monochrome look of the car screen: black and grey surfaces with one soft grey highlight
 * (pure white glares at night). Gold is reserved for the Qur'an word being recited.
 */
internal object CarPalette {
    val BACKGROUND = 0xFF000000.toInt()
    val CARD = 0xFF0E0E10.toInt()
    val KEY = 0xFF1B1B1F.toInt()
    val LINE = 0xFF222226.toInt()
    val OUTLINE = 0xFF3A3A41.toInt()
    val TEXT = 0xFFE4E4E8.toInt()
    val ITEM = 0xFFC9C9CF.toInt()
    val MUTED = 0xFFA1A1A8.toInt()
    val PASSED = 0xFF85858D.toInt()
    val HIGHLIGHT = 0xFFB4B5BB.toInt()
    val ON_HIGHLIGHT = 0xFF000000.toInt()
    /** Marks on the highlight that matter less than black ones, still 3:1 against it. */
    val ON_HIGHLIGHT_SOFT = 0xFF55565C.toInt()
    /** The menu entry in use, on the plain black menu. */
    val SELECTED = 0xFF2C2C30.toInt()
    val SELECTED_CONTENT = 0xFFFFFFFF.toInt()
    val ON_HIGHLIGHT_MUTED = 0xFF1F2024.toInt()
    val BACK = 0xFFF87171.toInt()
    val GOLD_CURRENT = 0xFFF2C75C.toInt()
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
