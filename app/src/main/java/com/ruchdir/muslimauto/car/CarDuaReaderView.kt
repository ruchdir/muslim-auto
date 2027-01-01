package com.ruchdir.muslimauto.car

import android.content.Context
import android.graphics.Typeface
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

/**
 * The text of one Du'a, centred and as large as the space allows, so it can be read from the
 * driver's seat. A Du'a too long even at the smallest size scrolls.
 */
internal class CarDuaReaderView(
    context: Context,
    arabicFace: Typeface,
    textFace: Typeface
) : ScrollView(context) {

    private val arabic = line(arabicFace, CarPalette.TEXT, topGap = 0)
    private val transliteration = line(textFace, CarPalette.MUTED, topGap = 10)
    private val translation = line(textFace, CarPalette.TEXT, topGap = 16)
    private val column = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER_VERTICAL
        setPadding(carDp(24), carDp(14), carDp(24), carDp(14))
        addView(arabic)
        addView(transliteration)
        addView(translation)
    }
    private var fittedFor: List<Any>? = null

    /** The Arabic size last chosen, in sp. */
    var arabicSp = MIN_ARABIC_SP
        private set

    init {
        isFillViewport = true
        isVerticalScrollBarEnabled = false
        arabic.textDirection = View.TEXT_DIRECTION_RTL
        arabic.setLineSpacing(0f, 1.1f)
        translation.setLineSpacing(carDp(3).toFloat(), 1.12f)
        addView(column, LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
    }

    fun bind(arabicText: String, transliterationText: String, translationText: String) {
        if (arabic.text.toString() == arabicText && transliteration.text.toString() == transliterationText &&
            translation.text.toString() == translationText
        ) return
        if (arabic.text.toString() != arabicText) scrollTo(0, 0)
        arabic.text = arabicText
        transliteration.text = transliterationText
        translation.text = translationText
        requestLayout()
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val width = MeasureSpec.getSize(widthMeasureSpec) - paddingLeft - paddingRight
        val height = MeasureSpec.getSize(heightMeasureSpec) - paddingTop - paddingBottom
        val key = listOf(width, height, arabic.text.toString(), translation.text.toString())
        if (width > 0 && height > 0 && key != fittedFor) {
            var low = MIN_ARABIC_SP
            var high = MAX_ARABIC_SP
            while (low < high) {
                val mid = (low + high + 1) / 2
                if (heightAt(width, mid) <= height) low = mid else high = mid - 1
            }
            heightAt(width, low)
            arabicSp = low
            fittedFor = key
        }
        super.onMeasure(widthMeasureSpec, heightMeasureSpec)
    }

    /** Sizes all three texts from the Arabic size and returns how tall they are together. */
    private fun heightAt(width: Int, sp: Int): Int {
        arabic.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp.toFloat())
        translation.setTextSize(TypedValue.COMPLEX_UNIT_SP, (sp * 0.56f).coerceIn(19f, 42f))
        transliteration.setTextSize(TypedValue.COMPLEX_UNIT_SP, (sp * 0.42f).coerceIn(16f, 30f))
        column.measure(
            MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY),
            MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED)
        )
        return column.measuredHeight
    }

    private fun line(face: Typeface, color: Int, topGap: Int) = TextView(context).apply {
        typeface = face
        setTextColor(color)
        gravity = Gravity.CENTER_HORIZONTAL
        layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = carDp(topGap) }
    }

    private companion object {
        const val MIN_ARABIC_SP = 30
        const val MAX_ARABIC_SP = 100
    }
}
