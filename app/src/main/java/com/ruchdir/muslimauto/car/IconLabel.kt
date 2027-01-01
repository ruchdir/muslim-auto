package com.ruchdir.muslimauto.car

import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.ImageSpan
import android.widget.TextView
import androidx.core.content.ContextCompat

/**
 * Builds a label with a vector icon inline before (or after) the text, so buttons never rely on
 * emoji / symbol glyphs that each phone font renders differently.
 *
 * The icon follows the view's current text size and color, so set those before calling this.
 */
internal fun TextView.iconLabel(
    iconRes: Int,
    label: CharSequence,
    trailing: Boolean = false
): CharSequence {
    val drawable = ContextCompat.getDrawable(context, iconRes)?.mutate() ?: return label
    val size = (textSize * 1.15f).toInt()
    drawable.setBounds(0, 0, size, size)
    drawable.setTint(currentTextColor)

    val text = SpannableStringBuilder()
    val iconStart: Int
    if (trailing) {
        text.append(label)
        if (label.isNotEmpty()) text.append(' ')
        iconStart = text.length
        text.append(' ')
    } else {
        iconStart = 0
        text.append(' ')
        if (label.isNotEmpty()) text.append(' ').append(label)
    }
    text.setSpan(
        ImageSpan(drawable, ImageSpan.ALIGN_CENTER),
        iconStart,
        iconStart + 1,
        Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
    )
    return text
}
