package com.ruchdir.muslimauto.car

import android.content.Context
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.LayerDrawable
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import com.ruchdir.muslimauto.R
import com.ruchdir.muslimauto.home.DayDial
import com.ruchdir.muslimauto.home.PrayerKey
import com.ruchdir.muslimauto.home.PrayerTimeEntry

enum class CarHomeTile(val thLabel: String, val enLabel: String) {
    DUA("ดุอาอ์", "Du'a"),
    TAFSIR("ตัฟซีร", "Tafsir"),
    MOSQUE("มัสยิดใกล้ฉัน", "Mosques"),
    YOUTUBE("YouTube", "YouTube")
}

/** The next prayer as shown on the dial, with the day's times round it. */
data class CarNextPrayer(
    val name: String,
    val countdown: String,
    val time: String,
    val nextKey: PrayerKey?,
    val entries: List<PrayerTimeEntry>,
    val nowMinutes: Int
)

/**
 * Car Home: clock and weather on top, the 24-hour prayer dial on one side, and beside it the daily
 * ayah over the shortcuts. The column stays on the side of the menu, nearer the driver.
 */
class CarHomeView(
    context: Context,
    private val onOpenPrayerTimes: () -> Unit,
    onOpenAyah: () -> Unit,
    onToggleAyahAudio: () -> Unit,
    onRefreshWeather: () -> Unit,
    onTile: (CarHomeTile) -> Unit
) : LinearLayout(context) {

    private val regular = context.carFont(R.font.ibm_plex_sans_thai_regular)
    private val medium = context.carFont(R.font.ibm_plex_sans_thai_medium)
    private val display = context.carFont(R.font.taviraj_light)
    private val numerals = context.carFont(R.font.cormorant_garamond_medium)
    private val amiri = context.carFont(R.font.amiri_quran_regular)

    val header = LinearLayout(context)
    val speedBadge = CarSpeedometerBadgeView(context).apply {
        setCompactInline(true)
        visibility = View.GONE
    }

    private val clockText = text(numerals, CarPalette.TEXT).apply { fontFeatureSettings = "lnum" }
    private val infoColumn = LinearLayout(context)
    private val dateText = text(medium, CarPalette.TEXT)
    private val placeText = text(regular, CarPalette.MUTED)

    private val weatherColumn = LinearLayout(context)
    private val tempText = text(numerals, CarPalette.TEXT).apply { fontFeatureSettings = "lnum" }
    private val airText = text(regular, CarPalette.MUTED)

    private val body = LinearLayout(context)
    private val dial = CarDayDialView(context)
    private val side = LinearLayout(context)

    private val ayahBlock = LinearLayout(context)
    private val ayahTitle = text(regular, CarPalette.MUTED)
    private val ayahAudioButton = ImageButton(context)
    private val ayahArabic = TextView(context)
    private val ayahTranslation = text(regular, CarPalette.MUTED)

    private val tileList = LinearLayout(context)
    private val tiles: List<Triple<CarHomeTile, LinearLayout, TextView>>

    private var compact: Boolean? = null
    private var mirrored = false
    /** Whether the shortcuts are in pairs, for want of height. */
    private var paired: Boolean? = null

    init {
        orientation = VERTICAL

        header.orientation = HORIZONTAL
        header.gravity = Gravity.CENTER_VERTICAL

        infoColumn.orientation = VERTICAL
        infoColumn.gravity = Gravity.CENTER_VERTICAL
        infoColumn.addView(dateText)
        infoColumn.addView(placeText)
        infoColumn.setOnClickListener { onRefreshWeather() }

        weatherColumn.orientation = VERTICAL
        weatherColumn.gravity = Gravity.END
        weatherColumn.addView(tempText)
        weatherColumn.addView(airText)
        weatherColumn.setOnClickListener { onRefreshWeather() }
        // Both refresh the weather, so both are tall enough to hit.
        weatherColumn.minimumHeight = carDp(56)
        infoColumn.minimumHeight = carDp(56)

        header.addView(clockText)
        header.addView(infoColumn)
        header.addView(speedBadge)
        header.addView(weatherColumn)

        dial.contentDescription = "All prayer times"
        dial.setOnClickListener { onOpenPrayerTimes() }

        ayahBlock.orientation = VERTICAL
        ayahBlock.isClickable = true
        ayahBlock.isFocusable = true
        ayahBlock.setOnClickListener { onOpenAyah() }
        val ayahHeader = LinearLayout(context).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        ayahHeader.addView(ayahTitle, LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f))
        ayahAudioButton.scaleType = ImageView.ScaleType.FIT_CENTER
        ayahAudioButton.contentDescription = "Play Quran Audio"
        ayahAudioButton.setOnClickListener { onToggleAyahAudio() }
        ayahHeader.addView(ayahAudioButton)

        ayahArabic.typeface = amiri
        ayahArabic.layoutDirection = View.LAYOUT_DIRECTION_LTR
        ayahArabic.textAlignment = View.TEXT_ALIGNMENT_GRAVITY
        ayahArabic.gravity = Gravity.RIGHT or Gravity.CENTER_VERTICAL
        ayahArabic.textDirection = View.TEXT_DIRECTION_RTL
        ayahArabic.setTextColor(CarPalette.TEXT)
        ayahArabic.maxLines = 3
        ayahArabic.ellipsize = TextUtils.TruncateAt.END
        ayahArabic.setAutoSizeTextTypeUniformWithConfiguration(20, 64, 2, TypedValue.COMPLEX_UNIT_DIP)

        ayahTranslation.maxLines = 2
        ayahTranslation.textAlignment = View.TEXT_ALIGNMENT_GRAVITY
        ayahTranslation.gravity = Gravity.RIGHT

        ayahBlock.addView(ayahHeader)
        ayahBlock.addView(ayahArabic, LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f))
        ayahBlock.addView(ayahTranslation, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))

        tileList.orientation = VERTICAL
        tiles = CarHomeTile.entries.map { tile ->
            val label = text(display, CarPalette.TEXT)
            val button = LinearLayout(context).apply {
                gravity = Gravity.CENTER_VERTICAL
                isClickable = true
                isFocusable = true
                addView(label)
                setOnClickListener { onTile(tile) }
            }
            Triple(tile, button, label)
        }

        side.orientation = VERTICAL
        side.addView(ayahBlock, LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f))
        side.addView(tileList, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))

        body.orientation = HORIZONTAL
        body.isBaselineAligned = false
        body.addView(dial)
        body.addView(side)

        addView(header)
        addView(body)
        setCompact(false)
    }

    private fun text(face: Typeface, color: Int): TextView = TextView(context).apply {
        typeface = face
        setTextColor(color)
        // Not isSingleLine: that scrolls horizontally and loses centred text on an offscreen draw.
        maxLines = 1
        ellipsize = TextUtils.TruncateAt.END
        includeFontPadding = false
    }

    private fun TextView.size(dp: Float) = setTextSize(TypedValue.COMPLEX_UNIT_DIP, dp)

    /** Narrow or split screens give the dial less of the width and shrink every block. */
    fun setCompact(value: Boolean) {
        if (compact == value) return
        compact = value
        val gap = carDp(if (value) 10 else 16)

        header.layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, carDp(if (value) 72 else 80))
        clockText.size(if (value) 40f else 56f)
        clockText.layoutParams = LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT)
        infoColumn.layoutParams = LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f).apply { marginStart = gap }
        dateText.size(if (value) 16f else 20f)
        placeText.size(if (value) 16f else 18f)
        speedBadge.layoutParams =
            LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply { marginStart = gap }
        weatherColumn.layoutParams =
            LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply { marginStart = gap }
        tempText.size(if (value) 30f else 40f)
        airText.size(16f)

        ayahTitle.size(if (value) 16f else 18f)
        ayahTranslation.size(if (value) 16f else 20f)
        val audio = carDp(if (value) 56 else 60)
        val audioPad = carDp(if (value) 15 else 14)
        ayahAudioButton.setPadding(audioPad, audioPad, audioPad, audioPad)
        ayahAudioButton.layoutParams = LayoutParams(audio, audio)

        paired = null
        placeBody()
    }

    /** Puts the column on the side the menu is on. */
    fun setMirrored(value: Boolean) {
        if (mirrored == value) return
        mirrored = value
        body.removeAllViews()
        (if (value) listOf(side, dial) else listOf(dial, side)).forEach { body.addView(it) }
        placeBody()
    }

    private fun placeBody() {
        val small = compact == true
        val between = carDp(if (small) 10 else 28)
        body.layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f).apply {
            topMargin = carDp(if (small) 4 else 8)
        }
        dial.layoutParams = LayoutParams(0, LayoutParams.MATCH_PARENT, if (small) 0.9f else 1.3f)
        side.layoutParams = LayoutParams(0, LayoutParams.MATCH_PARENT, if (small) 1.1f else 1f).apply {
            if (mirrored) marginEnd = between else marginStart = between
        }
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        // One shortcut under another while the ayah still has room above them, two abreast if not.
        val room = MeasureSpec.getSize(heightMeasureSpec) - paddingTop - paddingBottom -
            header.layoutParams.height
        placeTiles(pairs = room < carDp(LIST_NEEDS))
        super.onMeasure(widthMeasureSpec, heightMeasureSpec)
    }

    private fun placeTiles(pairs: Boolean) {
        if (paired == pairs) return
        paired = pairs
        val small = compact == true
        val height = carDp(if (small || pairs) 56 else 68)
        tileList.removeAllViews()
        tiles.forEach { (_, button, label) ->
            (button.parent as? ViewGroup)?.removeView(button)
            button.background = topRule()
            button.setPadding(0, carDp(1), 0, 0)
            label.size(if (small) 22f else 28f)
            label.includeFontPadding = true
        }
        if (pairs) {
            tiles.chunked(2).forEach { pair ->
                val row = LinearLayout(context)
                pair.forEachIndexed { index, (_, button, _) ->
                    row.addView(
                        button,
                        LayoutParams(0, height, 1f).apply { if (index > 0) marginStart = carDp(8) }
                    )
                }
                tileList.addView(row, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
            }
        } else {
            tiles.forEach { (_, button, _) ->
                tileList.addView(button, LayoutParams(LayoutParams.MATCH_PARENT, height))
            }
        }
    }

    /** A hairline above, in place of a card round the row. */
    private fun topRule() = LayerDrawable(
        arrayOf(ColorDrawable(CarPalette.LINE), ColorDrawable(CarPalette.BACKGROUND))
    ).apply { setLayerInset(1, 0, carDp(1), 0, 0) }

    fun bindClock(clock: String, date: String) {
        clockText.text = clock
        dateText.text = date
    }

    fun bindPlace(place: String, temperature: String, air: String) {
        placeText.text = place
        tempText.text = temperature
        airText.text = air
    }

    fun bindPrayer(state: CarNextPrayer?, loadingLabel: String, isThai: Boolean) {
        if (state == null) {
            dial.bind(loadingLabel, "", "", null)
            dial.contentDescription = "All prayer times"
            return
        }
        dial.bind(
            state.name,
            state.time,
            state.countdown,
            CarDayDialView.Model(state.entries, state.nextKey, state.nowMinutes, isThai)
        )
        val times = DayDial.prayers(state.entries).joinToString(", ") {
            "${if (isThai) it.key.thLabel else it.key.enLabel} ${it.timeText}"
        }
        dial.contentDescription = "All prayer times. ${state.name} ${state.time} ${state.countdown}. $times"
    }

    fun bindAyah(title: String, arabic: String, translation: String, playing: Boolean) {
        ayahTitle.showText(title)
        ayahArabic.showText(arabic)
        ayahTranslation.showText(translation)
        ayahAudioButton.setImageResource(
            if (playing) R.drawable.ic_car_stop_audio else R.drawable.ic_car_speak
        )
        styleKey(ayahAudioButton, playing)
    }

    fun bindTiles(isThai: Boolean) {
        tiles.forEach { (tile, button, label) ->
            label.text = if (isThai) tile.thLabel else tile.enLabel
            button.contentDescription = label.text
        }
    }

    private companion object {
        /** Height under the header, in dp, from which the shortcuts are a single list. */
        const val LIST_NEEDS = 450
    }
}
