package com.ruchdir.muslimauto.car

import android.content.Context
import android.graphics.Typeface
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.core.content.res.ResourcesCompat
import com.ruchdir.muslimauto.R
import kotlin.math.max

/**
 * The one frame every page on the car screen is built from: the same edges, header, buttons,
 * row of choices and player along the bottom. A page adds only its own content.
 */
internal object CarPage {
    const val EDGE = 16
    const val TOP = 10
    const val BOTTOM = 8
    const val GAP = 8
    /** The smallest control in the car. */
    const val TOUCH = 56
    const val TITLE_SP = 26f
    /** Corners are barely rounded: lines and space do the grouping. */
    const val CORNER = 8
    const val LABEL_SP = 17f
    /** The smallest text on a page. */
    const val SECONDARY_SP = 16f

    /** The height of a player along the bottom, which pages leave room for. */
    fun barHeight(compact: Boolean): Int = if (compact) 72 else 96
}

internal fun Context.carFont(res: Int): Typeface = ResourcesCompat.getFont(this, res) ?: Typeface.DEFAULT

internal fun Context.pageTitle(): TextView = TextView(this).apply {
    typeface = carFont(R.font.taviraj_light)
    setTextColor(CarPalette.TEXT)
    setTextSize(TypedValue.COMPLEX_UNIT_SP, CarPage.TITLE_SP)
    maxLines = 1
    isAccessibilityHeading = true
    ellipsize = TextUtils.TruncateAt.END
    includeFontPadding = false
}

internal fun Context.pageSubtitle(): TextView = TextView(this).apply {
    typeface = carFont(R.font.ibm_plex_sans_thai_regular)
    setTextColor(CarPalette.MUTED)
    setTextSize(TypedValue.COMPLEX_UNIT_SP, CarPage.SECONDARY_SP)
    maxLines = 2
    ellipsize = TextUtils.TruncateAt.END
    includeFontPadding = false
}

/** The edges of a page. A page that reaches the bottom of the screen passes no [bottom]. */
internal fun View.pagePadding(bottom: Int = CarPage.BOTTOM, top: Int = CarPage.TOP) {
    setPadding(carDp(CarPage.EDGE), carDp(top), carDp(CarPage.EDGE), carDp(bottom))
}

/** A full-width block of a page, with the page's gap above it. [height] is in pixels. */
internal fun Context.pageBlock(
    height: Int = ViewGroup.LayoutParams.WRAP_CONTENT,
    weight: Float = 0f,
    top: Int = CarPage.GAP,
    bottom: Int = 0
): LinearLayout.LayoutParams =
    LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, height, weight).apply {
        topMargin = carDp(top)
        bottomMargin = carDp(bottom)
    }

/** The gap after a control that stands in a row. */
internal fun View.gapAfter() {
    (layoutParams as LinearLayout.LayoutParams).marginEnd = carDp(CarPage.GAP)
}

/** Sets plain text only when it differs, as every set asks for a new layout. */
internal fun TextView.showText(value: CharSequence) {
    if (text.toString() != value.toString()) text = value
}

/** Title at the top left, the page's own buttons at the top right. */
internal fun Context.pageHeader(title: TextView, actions: List<View>, subtitle: TextView? = null): LinearLayout =
    LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        minimumHeight = carDp(CarPage.TOUCH)
        val words = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(carDp(4), 0, 0, 0)
            addView(title)
            subtitle?.let { addView(it) }
        }
        addView(words, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        actions.forEach { action ->
            val params = action.layoutParams as? LinearLayout.LayoutParams
                ?: LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, carDp(CarPage.TOUCH))
            params.marginStart = carDp(CarPage.GAP)
            params.marginEnd = 0
            addView(action, params)
        }
    }

/** A button. A choice that is on is filled brass, everywhere. */
internal fun Context.carButton(label: String, onClick: () -> Unit): Button = Button(this).apply {
    text = label
    isAllCaps = false
    stateListAnimator = null
    typeface = carFont(R.font.ibm_plex_sans_thai_medium)
    setTextSize(TypedValue.COMPLEX_UNIT_SP, CarPage.LABEL_SP)
    gravity = Gravity.CENTER
    maxLines = 1
    ellipsize = TextUtils.TruncateAt.END
    minWidth = carDp(CarPage.TOUCH)
    minimumWidth = carDp(CarPage.TOUCH)
    minHeight = carDp(CarPage.TOUCH)
    minimumHeight = carDp(CarPage.TOUCH)
    setPadding(carDp(18), 0, carDp(18), 0)
    styleChoice(this, false)
    setOnClickListener { onClick() }
    layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, carDp(CarPage.TOUCH))
}

/** A choice that is on is filled brass; one that is off is outlined. Redrawn only on change. */
internal fun styleChoice(button: TextView, selected: Boolean) {
    if (button.getTag(R.id.car_choice) == selected) return
    button.setTag(R.id.car_choice, selected)
    button.setTextColor(if (selected) CarPalette.ON_HIGHLIGHT else CarPalette.TEXT)
    button.background = button.roundedFill(
        if (selected) CarPalette.HIGHLIGHT else CarPalette.KEY,
        CarPage.CORNER,
        if (selected) null else CarPalette.OUTLINE
    )
    button.isSelected = selected
}

/** The one thing a card is there to do, filled like a choice that is on. */
internal fun stylePrimary(button: TextView) = styleChoice(button, true)

/** The same for a round icon key. [idle] is its fill while off. */
internal fun styleKey(key: ImageButton, selected: Boolean, idle: Int = CarPalette.KEY) {
    if (key.getTag(R.id.car_choice) == selected) return
    key.setTag(R.id.car_choice, selected)
    key.background = ovalFill(if (selected) CarPalette.HIGHLIGHT else idle)
    key.setColorFilter(if (selected) CarPalette.ON_HIGHLIGHT else CarPalette.TEXT)
    key.isSelected = selected
}

/** A round icon button. */
internal fun Context.carKey(icon: Int, description: String, onClick: () -> Unit): ImageButton =
    ImageButton(this).apply {
        setImageDrawable(ContextCompat.getDrawable(context, icon)?.mutate())
        contentDescription = description
        setColorFilter(CarPalette.TEXT)
        scaleType = ImageView.ScaleType.FIT_CENTER
        setPadding(carDp(15), carDp(15), carDp(15), carDp(15))
        background = ovalFill(CarPalette.KEY)
        layoutParams = LinearLayout.LayoutParams(carDp(CarPage.TOUCH), carDp(CarPage.TOUCH))
        setOnClickListener { onClick() }
    }

/** A round key with a sign on it, such as plus and minus. */
internal fun Context.carTextKey(label: String, description: String, onClick: () -> Unit): TextView =
    TextView(this).apply {
        text = label
        contentDescription = description
        typeface = carFont(R.font.ibm_plex_sans_thai_semibold)
        setTextSize(TypedValue.COMPLEX_UNIT_SP, CarPage.TITLE_SP)
        setTextColor(CarPalette.TEXT)
        gravity = Gravity.CENTER
        includeFontPadding = false
        isClickable = true
        isFocusable = true
        background = outlinedOvalFill(CarPalette.KEY, CarPalette.OUTLINE)
        layoutParams = LinearLayout.LayoutParams(carDp(CarPage.TOUCH), carDp(CarPage.TOUCH))
        setOnClickListener { onClick() }
    }

/**
 * Choices side by side at one width. Where they do not fit, they take more rows rather than
 * running off the edge.
 */
internal class CarChoiceRow(
    context: Context,
    /** Long labels may take two lines before the row takes another. */
    private val twoLines: Boolean = false
) : ViewGroup(context) {

    private var columns = 1
    private var cellWidth = 0

    override fun onViewAdded(child: View) {
        super.onViewAdded(child)
        if (twoLines && child is Button) {
            child.maxLines = 2
            child.setTextSize(TypedValue.COMPLEX_UNIT_SP, CarPage.SECONDARY_SP)
            child.setPadding(carDp(8), 0, carDp(8), 0)
        }
    }

    private fun shown(): List<View> = (0 until childCount).map { getChildAt(it) }.filter { it.visibility != GONE }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val width = MeasureSpec.getSize(widthMeasureSpec)
        val children = shown()
        if (children.isEmpty()) {
            setMeasuredDimension(width, 0)
            return
        }
        val gap = carDp(CarPage.GAP)
        val height = carDp(CarPage.TOUCH)
        val exactHeight = MeasureSpec.makeMeasureSpec(height, MeasureSpec.EXACTLY)
        val unbounded = MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED)
        var widest = 0
        children.forEach {
            it.measure(unbounded, exactHeight)
            widest = max(widest, if (twoLines && it is Button) widthInTwoLines(it) else it.measuredWidth)
        }
        // The fewest rows in which the longest label is whole, the rows kept even.
        columns = (1..children.size).map { rows -> (children.size + rows - 1) / rows }
            .firstOrNull { widest * it + gap * (it - 1) <= width } ?: 1
        cellWidth = (width - gap * (columns - 1)) / columns
        children.forEach { it.measure(MeasureSpec.makeMeasureSpec(cellWidth, MeasureSpec.EXACTLY), exactHeight) }
        val rows = (children.size + columns - 1) / columns
        setMeasuredDimension(width, rows * height + (rows - 1) * gap)
    }

    /** A label breaks only at a space; a single word needs its whole width. */
    private fun widthInTwoLines(button: Button): Int {
        val words = button.text.toString().split(' ').filter { it.isNotBlank() }
        if (words.size < 2) return button.measuredWidth
        val longest = words.maxOf { button.paint.measureText(it) }.toInt() + button.paddingLeft + button.paddingRight
        return max(longest, button.measuredWidth * 3 / 5)
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        val gap = carDp(CarPage.GAP)
        val height = carDp(CarPage.TOUCH)
        shown().forEachIndexed { index, child ->
            val x = (index % columns) * (cellWidth + gap)
            val y = (index / columns) * (height + gap)
            child.layout(x, y, x + cellWidth, y + height)
        }
    }
}
