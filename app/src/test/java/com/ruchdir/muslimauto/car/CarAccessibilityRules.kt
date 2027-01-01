package com.ruchdir.muslimauto.car

import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.InsetDrawable
import android.graphics.drawable.LayerDrawable
import android.graphics.drawable.StateListDrawable
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import kotlin.math.pow

/**
 * What every car scene has to meet for someone glancing at it (WCAG 2.1 AA, and the project's
 * larger touch targets): each control has a name and is at least 56dp, and text is 16sp or more and
 * stands out from the fill behind it. The preview screens are mdpi, so a pixel is a dp.
 *
 * Keyboard keys may be narrower, as a row of a dozen has to fit a split screen. Another app's
 * widget, marked [THIRD_PARTY], draws itself and is left alone.
 */
internal object CarAccessibilityRules {

    const val THIRD_PARTY = "third-party"

    fun issues(root: View): List<String> = buildList { visit(root, this) }

    private fun visit(view: View, issues: MutableList<String>) {
        if (view.visibility != View.VISIBLE || view.alpha < 0.05f || view.tag == THIRD_PARTY) return
        if (view.hasOnClickListeners() && view.isEnabled && view.width > 0 && view.height > 0) {
            val name = nameOf(view)
            if (name.isBlank()) issues += "no name: ${describe(view)}"
            val key = generateSequence(view.parent as? View) { it.parent as? View }.any { it is CarKeyboardView }
            if (view.width < (if (key) MIN_KEY_WIDTH else MIN_TARGET) || view.height < MIN_TARGET) {
                issues += "target ${view.width}x${view.height}: ${describe(view)} '$name'"
            }
        }
        if (view is TextView && view.text.isNotBlank() && view.isEnabled && view.width > 0) {
            val size = view.textSize
            val behind = backgroundBehind(view)
            val ratio = contrast(over(view.currentTextColor, behind), behind)
            val large = size >= 24f || (size >= 18.66f && (view.typeface?.weight ?: 400) >= 600)
            val needed = if (large) 3.0 else 4.5
            val sample = view.text.toString().replace('\n', ' ').take(30)
            if (ratio < needed) {
                issues += "contrast %.2f<%.1f: #%06X on #%06X '%s'".format(
                    ratio, needed, view.currentTextColor and 0xFFFFFF, behind and 0xFFFFFF, sample
                )
            }
            if (size < MIN_TEXT) issues += "text ${size}sp: '$sample'"
        }
        if (view is ViewGroup) for (index in 0 until view.childCount) visit(view.getChildAt(index), issues)
    }

    private fun nameOf(view: View): String {
        view.contentDescription?.toString()?.takeIf { it.isNotBlank() }?.let { return it }
        if (view is TextView && view.text.isNotBlank()) return view.text.toString()
        if (view is ViewGroup) {
            return (0 until view.childCount).map { view.getChildAt(it) }
                .filter { it.visibility == View.VISIBLE }
                .joinToString(" ") { nameOf(it) }.trim()
        }
        return ""
    }

    private fun describe(view: View): String {
        val path = generateSequence(view.parent as? View) { it.parent as? View }
            .map { it.javaClass.simpleName }
            .firstOrNull { it.startsWith("Car") || it.startsWith("Multi") || it.startsWith("Dash") }
        return "${view.javaClass.simpleName} in $path"
    }

    private fun backgroundBehind(view: View): Int {
        val fills = generateSequence(view) { it.parent as? View }
            .mapNotNull { fillOf(it.background) }
            .toList()
        val solid = fills.indexOfFirst { Color.alpha(it) == 255 }
        val stack = if (solid >= 0) fills.take(solid + 1) else fills + Color.BLACK
        return stack.reversed().reduce { under, top -> over(top, under) }
    }

    private fun fillOf(drawable: Drawable?): Int? = when (drawable) {
        is ColorDrawable -> drawable.color.takeIf { Color.alpha(it) > 0 }
        is GradientDrawable -> drawable.color?.defaultColor?.takeIf { Color.alpha(it) > 0 }
        is InsetDrawable -> fillOf(drawable.drawable)
        is StateListDrawable -> fillOf(drawable.current)
        is LayerDrawable -> (drawable.numberOfLayers - 1 downTo 0).firstNotNullOfOrNull { fillOf(drawable.getDrawable(it)) }
        else -> null
    }

    private fun over(top: Int, under: Int): Int {
        val a = Color.alpha(top) / 255f
        fun mix(t: Int, u: Int) = (t * a + u * (1 - a)).toInt()
        return Color.rgb(
            mix(Color.red(top), Color.red(under)),
            mix(Color.green(top), Color.green(under)),
            mix(Color.blue(top), Color.blue(under))
        )
    }

    private fun contrast(a: Int, b: Int): Double {
        fun light(color: Int): Double {
            fun channel(v: Int): Double {
                val c = v / 255.0
                return if (c <= 0.03928) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
            }
            return 0.2126 * channel(Color.red(color)) + 0.7152 * channel(Color.green(color)) +
                0.0722 * channel(Color.blue(color))
        }
        val (high, low) = light(a) to light(b)
        return (maxOf(high, low) + 0.05) / (minOf(high, low) + 0.05)
    }

    private const val MIN_TARGET = 56
    private const val MIN_KEY_WIDTH = 44
    private const val MIN_TEXT = 16f
}
