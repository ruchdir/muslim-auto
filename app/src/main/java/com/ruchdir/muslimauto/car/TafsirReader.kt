package com.ruchdir.muslimauto.car

import android.content.Context
import android.graphics.Typeface
import android.text.Spannable
import android.text.SpannableStringBuilder
import android.text.style.ForegroundColorSpan
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

/**
 * The piece being read on the car screen: the Ayah with the recited word lit, its meaning under
 * it, or a part of the commentary. The text is as large as fits, so it can be read from the seat.
 */
internal class TafsirReader(context: Context, arabicFace: Typeface, textFace: Typeface) : ScrollView(context) {

    private val arabic = line(arabicFace).apply {
        textDirection = View.TEXT_DIRECTION_RTL
        setLineSpacing(0f, 1.1f)
    }
    private val body = line(textFace).apply { setLineSpacing(carDp(4).toFloat(), 1.12f) }
    private val column = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER_VERTICAL
        setPadding(carDp(24), carDp(12), carDp(24), carDp(12))
        addView(arabic)
        addView(body)
    }
    private var words: List<String> = emptyList()
    private var lit = -1
    private var fittedFor: List<Any>? = null

    /** The size last chosen for the Thai text, in sp. */
    var bodySp = MIN_SP
        private set

    init {
        isFillViewport = true
        isVerticalScrollBarEnabled = false
        addView(column, LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
    }

    fun show(arabic: List<String>, activeWord: Int, body: String) {
        val changed = arabic != words || body != this.body.text.toString()
        if (!changed && activeWord == lit) return
        words = arabic
        lit = activeWord
        val text = SpannableStringBuilder()
        arabic.forEachIndexed { index, word ->
            if (index > 0) text.append(" ")
            val start = text.length
            text.append(word)
            if (index == activeWord) {
                text.setSpan(
                    ForegroundColorSpan(CarPalette.GOLD_CURRENT),
                    start,
                    text.length,
                    Spannable.SPAN_EXCLUSIVE_EXCLUSIVE
                )
            }
        }
        this.arabic.text = text
        this.arabic.visibility = if (arabic.isEmpty()) View.GONE else View.VISIBLE
        this.body.text = body
        this.body.visibility = if (body.isEmpty()) View.GONE else View.VISIBLE
        if (changed) {
            scrollTo(0, 0)
            requestLayout()
        }
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val width = MeasureSpec.getSize(widthMeasureSpec)
        val height = MeasureSpec.getSize(heightMeasureSpec)
        val key = listOf(width, height, arabic.text.toString(), body.text.toString())
        if (width > 0 && height > 0 && key != fittedFor) {
            var low = MIN_SP
            var high = MAX_SP
            while (low < high) {
                val mid = (low + high + 1) / 2
                if (heightAt(width, mid) <= height) low = mid else high = mid - 1
            }
            heightAt(width, low)
            bodySp = low
            fittedFor = key
        }
        super.onMeasure(widthMeasureSpec, heightMeasureSpec)
    }

    private fun heightAt(width: Int, sp: Int): Int {
        arabic.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp * 1.35f)
        body.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp.toFloat())
        column.measure(
            MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY),
            MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED)
        )
        return column.measuredHeight
    }

    private fun line(face: Typeface) = TextView(context).apply {
        typeface = face
        setTextColor(CarPalette.TEXT)
        gravity = Gravity.CENTER_HORIZONTAL
    }

    private companion object {
        /** Below this the text scrolls rather than shrink. */
        const val MIN_SP = 34
        const val MAX_SP = 60
    }
}
