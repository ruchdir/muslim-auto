package com.ruchdir.muslimauto.car

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.InsetDrawable
import android.graphics.drawable.LayerDrawable
import android.util.TypedValue
import android.view.Gravity
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.Space
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.core.content.res.ResourcesCompat
import com.ruchdir.muslimauto.R

enum class CarRailItem(val iconRes: Int, val thLabel: String, val enLabel: String) {
    BACK(R.drawable.ic_car_back, "ย้อนกลับ", "Back"),
    KEYBOARD(R.drawable.ic_car_keyboard, "พิมพ์", "Type"),
    HOME(R.drawable.ic_nav_home, "หน้าแรก", "Home"),
    WEB(R.drawable.ic_nav_youtube, "YouTube", "YouTube");

    companion object {
        /** The menu on Home. */
        val MAIN = listOf(HOME, WEB)

        /** On a YouTube page Back and the keyboard are needed too. */
        val BROWSING = listOf(HOME, WEB, BACK, KEYBOARD)
    }
}

/**
 * Full-height menu beside the car screens. It sits on the driver's side by default and can be
 * moved across with one tap so a passenger can reach it.
 */
class CarSideRailView(
    context: Context,
    onMic: () -> Unit,
    onMicLongPress: () -> Unit,
    onSelect: (CarRailItem) -> Unit,
    onSwapSide: () -> Unit
) : LinearLayout(context) {

    private class Item(val view: LinearLayout, val icon: ImageView, val label: TextView)

    private val mediumFont: Typeface =
        ResourcesCompat.getFont(context, R.font.ibm_plex_sans_thai_medium) ?: Typeface.DEFAULT

    private val micButton: ImageButton
    private val items: Map<CarRailItem, Item>
    private var entries: List<CarRailItem> = emptyList()
    private val swapButton: Item
    // Fills the places a shorter menu leaves, so entries are the same size on every screen.
    private val spacer = Space(context)
    private val closeButton: Item
    private var closeAction: (() -> Unit)? = null
    private val edgePaint = Paint().apply { color = CarPalette.LINE }

    private var onLeft = false
    private var drawn: List<Any>? = null
    private var compact = false
    private var showLabels = false
    private var glass = false

    init {
        orientation = VERTICAL
        gravity = Gravity.CENTER_HORIZONTAL
        isClickable = true
        setBackgroundColor(CarPalette.BACKGROUND)
        setWillNotDraw(false)

        micButton = ImageButton(context).apply {
            setImageResource(R.drawable.ic_car_mic)
            scaleType = ImageView.ScaleType.FIT_CENTER
            contentDescription = "Voice Command"
            setOnClickListener { onMic() }
            setOnLongClickListener {
                onMicLongPress()
                true
            }
        }
        addView(micButton)

        items = CarRailItem.entries.associateWith { entry ->
            newItem(entry.iconRes).also { item ->
                item.view.setOnClickListener { onSelect(entry) }
            }
        }
        addView(spacer)
        swapButton = newItem(R.drawable.ic_car_swap).also { item ->
            item.view.setOnClickListener { onSwapSide() }
            addView(item.view)
        }
        closeButton = newItem(R.drawable.ic_car_back).also { item ->
            item.view.setOnClickListener { closeAction?.invoke() }
            item.view.visibility = GONE
            addView(item.view)
        }
        setEntries(CarRailItem.MAIN)
    }

    /** Chooses the entries between the microphone and the swap button; [render] has to follow. */
    fun setEntries(wanted: List<CarRailItem>) {
        if (wanted == entries) return
        entries.forEach { removeView(items.getValue(it).view) }
        entries = wanted
        val free = (CarRailItem.BROWSING.size - wanted.size).coerceAtLeast(0)
        spacer.layoutParams = LayoutParams(0, 0, free.toFloat())
        wanted.forEachIndexed { index, entry -> addView(items.getValue(entry).view, index + 1) }
        applyMetrics()
    }

    /** Shows Back at the foot of the menu while a page is open over the screen. */
    fun setCloseAction(action: (() -> Unit)?) {
        closeAction = action
        closeButton.view.visibility = if (action != null) VISIBLE else GONE
    }

    private fun newItem(iconRes: Int): Item {
        val icon = ImageView(context).apply {
            setImageDrawable(ContextCompat.getDrawable(context, iconRes)?.mutate())
            scaleType = ImageView.ScaleType.FIT_CENTER
        }
        val label = TextView(context).apply {
            typeface = mediumFont
            maxLines = 1
            gravity = Gravity.CENTER
            includeFontPadding = false
        }
        val view = LinearLayout(context).apply {
            orientation = VERTICAL
            gravity = Gravity.CENTER
            isClickable = true
            isFocusable = true
            addView(icon)
            addView(label)
        }
        return Item(view, icon, label)
    }

    fun widthPx(): Int = carDp(
        when {
            showLabels -> if (compact) 92 else 120
            else -> if (compact) 84 else 104
        }
    )

    fun setCompact(value: Boolean) {
        if (value == compact) return
        compact = value
        applyMetrics()
    }

    /** [render] has to follow, as the colours depend on the material. */
    fun setAppearance(labels: Boolean, liquidGlass: Boolean) {
        if (labels == showLabels && liquidGlass == glass) return
        showLabels = labels
        glass = liquidGlass
        applyMetrics()
    }

    private fun applyMetrics() {
        val itemWidth = when {
            showLabels -> carDp(if (compact) 78 else 96)
            else -> carDp(if (compact) 64 else 80)
        }
        val gap = carDp(if (compact) 2 else 8)
        applyPadding()

        // Over glass the circle has to sit inside the pane, which is narrower than the menu.
        val fullMic = carDp(if (compact) 56 else 72)
        val micSize = if (glass) {
            minOf(fullMic, widthPx() - 2 * glassInset() - carDp(10))
        } else {
            fullMic
        }
        val micPad = micSize * (if (compact) 14 else 19) / (if (compact) 56 else 72)
        micButton.setPadding(micPad, micPad, micPad, micPad)
        micButton.layoutParams = LayoutParams(micSize, micSize).apply {
            topMargin = carDp(if (compact) 0 else 8)
            bottomMargin = carDp(if (compact) 4 else 16)
        }

        val iconSize = when {
            showLabels -> carDp(if (compact) 26 else 36)
            else -> carDp(if (compact) 30 else 40)
        }
        fun style(item: Item, size: Int, textDp: Float) {
            item.icon.layoutParams = LayoutParams(size, size)
            item.label.visibility = if (showLabels) VISIBLE else GONE
            item.label.setTextSize(TypedValue.COMPLEX_UNIT_DIP, textDp)
            item.label.layoutParams = LayoutParams(
                LayoutParams.MATCH_PARENT,
                LayoutParams.WRAP_CONTENT
            ).apply { topMargin = carDp(if (compact) 2 else 6) }
        }
        items.values.forEach { item ->
            style(item, iconSize, if (compact) 16f else 18f)
            item.view.layoutParams = LayoutParams(itemWidth, 0, 1f).apply { topMargin = gap }
        }
        val swapIcon = if (showLabels) (if (compact) 20 else 26) else (if (compact) 24 else 32)
        style(swapButton, carDp(swapIcon), 16f)
        swapButton.view.layoutParams =
            LayoutParams(itemWidth, carDp(if (compact) 56 else 66)).apply { topMargin = gap }
        style(closeButton, carDp(swapIcon), 16f)
        closeButton.view.layoutParams =
            LayoutParams(itemWidth, carDp(if (compact) 56 else 66)).apply { topMargin = gap }
        requestLayout()
    }

    /** How far the glass pane is set in from the edges of the menu. */
    private fun glassInset(): Int = carDp(if (compact) 5 else 8)

    private fun applyPadding() {
        val extra = if (glass) 6 else 0
        setPadding(
            0,
            carDp((if (compact) 10 else 22) + extra),
            0,
            carDp((if (compact) 8 else 16) + extra)
        )
    }

    fun render(
        active: CarRailItem,
        onLeft: Boolean,
        isThai: Boolean,
        voiceListening: Boolean,
        wakeArmed: Boolean,
    ) {
        // Several things ask for this often; the menu is redrawn when something on it differs.
        val wanted = listOf(active, onLeft, isThai, voiceListening, wakeArmed, compact, glass)
        if (wanted == drawn) return
        drawn = wanted
        if (this.onLeft != onLeft) {
            this.onLeft = onLeft
            invalidate()
        }
        // Listening fills the button; an armed wake word only rings it.
        micButton.background = ovalFill(
            if (voiceListening) CarPalette.TEXT else CarPalette.HIGHLIGHT
        ).apply {
            if (wakeArmed && !voiceListening) setStroke(carDp(4), CarPalette.TEXT)
        }
        micButton.setColorFilter(CarPalette.ON_HIGHLIGHT)

        background = if (glass) {
            val edge = glassInset()
            LayerDrawable(
                arrayOf(
                    ColorDrawable(CarPalette.RAIL),
                    GlassBackdropDrawable(),
                    InsetDrawable(GlassDrawable(carDp(36).toFloat(), carDp(1) * 1.5f), edge)
                )
            )
        } else {
            ColorDrawable(CarPalette.RAIL)
        }
        // An InsetDrawable would otherwise turn its insets into padding.
        applyPadding()

        val restColor = if (glass) CarPalette.SELECTED_CONTENT else CarPalette.MUTED
        items.forEach { (entry, item) ->
            val selected = entry == active
            val color = when {
                !selected -> restColor
                glass -> CarPalette.SELECTED_CONTENT
                else -> CarPalette.HIGHLIGHT
            }
            // On the plain menu the one in use is told by its colour and its short brass rule.
            item.view.background = when {
                !selected -> null
                glass -> selectedPill(true)
                else -> selectedRule()
            }
            item.view.isSelected = selected
            // Back is red wherever it is, so the way out of a page stands out.
            val tint = if (entry == CarRailItem.BACK) CarPalette.BACK else color
            item.icon.setColorFilter(tint)
            item.label.setTextColor(tint)
            item.label.text = if (isThai) entry.thLabel else entry.enLabel
            item.view.contentDescription = item.label.text
        }

        swapButton.view.background =
            if (glass) null else roundedFill(CarPalette.RAIL, 8, CarPalette.LINE)
        swapButton.icon.setColorFilter(restColor)
        swapButton.label.setTextColor(restColor)
        swapButton.label.text = when {
            onLeft -> if (isThai) "ย้ายขวา" else "To right"
            else -> if (isThai) "ย้ายซ้าย" else "To left"
        }
        swapButton.view.contentDescription = "Move menu to the other side"

        closeButton.view.background = null
        closeButton.icon.setColorFilter(CarPalette.BACK)
        closeButton.label.setTextColor(CarPalette.BACK)
        closeButton.label.text = if (isThai) CarRailItem.BACK.thLabel else CarRailItem.BACK.enLabel
        closeButton.view.contentDescription = closeButton.label.text
    }

    /** A mark under the entry, so the one in use does not rest on colour alone. */
    private fun selectedRule() = LayerDrawable(
        arrayOf(ColorDrawable(CarPalette.HIGHLIGHT), ColorDrawable(CarPalette.RAIL))
    ).apply { setLayerInset(1, 0, 0, 0, carDp(2)) }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (glass) return
        // Hairline on the edge that faces the content.
        val x = if (onLeft) width - carDp(1).toFloat() else 0f
        canvas.drawRect(x, 0f, x + carDp(1), height.toFloat(), edgePaint)
    }
}
