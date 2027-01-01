package com.ruchdir.muslimauto.car

import android.content.Context
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.LayerDrawable
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.TextView
import com.ruchdir.muslimauto.R

/**
 * The bar along the bottom of the screen that plays something: what it is on one side, then its
 * keys, which move across with the menu. A subclass says which keys it has.
 */
abstract class CarPlayerBar(context: Context) : LinearLayout(context) {

    protected var compact = false
    protected var mirrored = false

    protected val titleText = context.pageTitle()
    /** The title and anything a subclass puts under it. */
    protected val titles = LinearLayout(context).apply {
        orientation = VERTICAL
        addView(titleText)
    }
    protected val playKey = TextView(context).apply {
        typeface = context.carFont(R.font.ibm_plex_sans_thai_semibold)
        gravity = Gravity.CENTER
        maxLines = 1
        isClickable = true
        isFocusable = true
        setTextColor(CarPalette.ON_HIGHLIGHT)
    }
    /** Whether it is playing and what the key says, once drawn. */
    private var play: Pair<Boolean, String>? = null

    init {
        orientation = HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
    }

    /** Lays the bar out again, with [arrange]. A subclass calls it once it is built. */
    protected abstract fun place()

    fun setShape(compact: Boolean, mirrored: Boolean) {
        if (this.compact == compact && this.mirrored == mirrored) return
        this.compact = compact
        this.mirrored = mirrored
        place()
    }

    /**
     * Puts the words and [controls] in the bar. [beside] goes between them. Controls in [sharing]
     * take the place of the words and share the room evenly.
     */
    protected fun arrange(controls: List<View>, beside: View? = null, sharing: Set<View> = emptySet()) {
        val round = carDp(if (compact) CarPage.TOUCH else 72)
        val gap = carDp(if (compact) 8 else 12)
        val pad = carDp(if (compact) 15 else 20)

        removeAllViews()
        setPadding(carDp(if (compact) 6 else 14), 0, carDp(if (compact) 8 else 14), 0)
        // A hairline above, in place of a card round the bar.
        background = LayerDrawable(
            arrayOf(ColorDrawable(CarPalette.LINE), ColorDrawable(CarPalette.BACKGROUND))
        ).apply { setLayerInset(1, 0, carDp(1), 0, 0) }
        minimumHeight = carDp(CarPage.barHeight(compact))

        titleText.setTextSize(TypedValue.COMPLEX_UNIT_DIP, if (compact) 17f else 26f)
        titleText.gravity = if (mirrored) Gravity.END else Gravity.START
        titles.layoutParams = LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f).apply {
            marginStart = gap
            marginEnd = gap
        }
        // The words can be tapped, so they are as tall as any other target.
        titles.minimumHeight = carDp(CarPage.TOUCH)
        titles.gravity = Gravity.CENTER_VERTICAL
        val words = if (sharing.isEmpty()) listOfNotNull(titles, beside) else emptyList()

        if (!mirrored) words.forEach { addView(it) }
        controls.forEach { control ->
            (control.parent as? ViewGroup)?.removeView(control)
            val shared = control in sharing
            val width = when {
                shared -> 0
                control === playKey -> carDp(if (compact) 108 else 168)
                control is ImageButton -> round
                // A button with words is as wide as they are.
                else -> LayoutParams.WRAP_CONTENT
            }
            if (control is ImageButton) control.setPadding(pad, pad, pad, pad)
            addView(
                control,
                LayoutParams(width, round).apply {
                    marginStart = gap
                    if (shared) weight = 1f
                }
            )
        }
        if (mirrored) words.asReversed().forEach { addView(it) }

        playKey.setTextSize(TypedValue.COMPLEX_UNIT_DIP, if (compact) 17f else 24f)
        playKey.background = roundedFill(CarPalette.HIGHLIGHT, CarPage.CORNER)
        drawPlayKey()
    }

    /** Players report many times a second, so the key is drawn only when it changes. */
    protected fun showPlay(playing: Boolean, label: String) {
        if (play == playing to label) return
        play = playing to label
        drawPlayKey()
    }

    private fun drawPlayKey() {
        val (playing, label) = play ?: return
        playKey.text = playKey.iconLabel(if (playing) R.drawable.ic_car_pause else R.drawable.ic_car_play, label)
        playKey.contentDescription = label
    }
}

/** The player of a page that has something to play: back, play and on. */
internal class CarTransportBar(
    context: Context,
    previousDescription: String,
    nextDescription: String,
    onPrevious: () -> Unit,
    onPlay: () -> Unit,
    onNext: () -> Unit
) : CarPlayerBar(context) {

    private val previousKey = context.carKey(R.drawable.ic_car_prev, previousDescription, onPrevious)
    private val nextKey = context.carKey(R.drawable.ic_car_skip_next, nextDescription, onNext)

    /** Buttons only this page needs, between the words and the player keys. */
    private var extras: List<View> = emptyList()
    private var extrasFill = false

    init {
        playKey.setOnClickListener { onPlay() }
        place()
    }

    /** With [fill] they take the place of the words. */
    fun setExtras(views: List<View>, fill: Boolean = false) {
        extras = views
        extrasFill = fill
        place()
    }

    override fun place() {
        val keys = listOf(previousKey, playKey, nextKey)
        arrange(
            controls = if (mirrored) keys + extras else extras + keys,
            sharing = if (extrasFill) extras.toSet() else emptySet()
        )
    }

    fun render(title: String, playing: Boolean, playLabel: String, stopLabel: String) {
        titleText.showText(title)
        showPlay(playing, if (playing) stopLabel else playLabel)
    }
}
