package com.ruchdir.muslimauto.car

import android.graphics.Color
import android.content.Context
import android.graphics.Typeface
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.core.content.res.ResourcesCompat
import com.ruchdir.muslimauto.R
import com.ruchdir.muslimauto.home.PrayerKey
import com.ruchdir.muslimauto.home.PrayerTimeEntry

enum class CarHomeTile(val iconRes: Int, val thLabel: String, val enLabel: String) {
    YOUTUBE(R.drawable.ic_car_youtube, "YouTube", "YouTube"),
    DUA(R.drawable.ic_car_dua, "ดุอาอ์", "Du'a"),
    TAFSIR(R.drawable.ic_car_tafsir, "ตัฟซีร", "Tafsir"),
    MOSQUE(R.drawable.ic_car_mosque, "มัสยิด", "Mosque")
}

/** The next prayer as shown in the header capsule. */
data class CarPrayerPill(
    val name: String,
    val countdown: String,
    val time: String,
    val nextKey: PrayerKey?,
    val entries: List<PrayerTimeEntry>,
    val nowMinutes: Int
)

/**
 * Car Home: clock and next-prayer capsule on top, the daily ayah in the middle and the shortcuts
 * underneath.
 */
class CarHomeView(
    context: Context,
    private val onOpenPrayerTimes: () -> Unit,
    onOpenAyah: () -> Unit,
    onToggleAyahAudio: () -> Unit,
    onRefreshWeather: () -> Unit,
    onTile: (CarHomeTile) -> Unit
) : LinearLayout(context) {

    private fun font(res: Int): Typeface = ResourcesCompat.getFont(context, res) ?: Typeface.DEFAULT

    private val regular = font(R.font.ibm_plex_sans_thai_regular)
    private val semiBold = font(R.font.ibm_plex_sans_thai_semibold)
    private val amiri = font(R.font.amiri_quran_regular)

    val header = LinearLayout(context)
    val speedBadge = CarSpeedometerBadgeView(context).apply {
        setCompactInline(true)
        visibility = View.GONE
    }

    private val clockBlock = LinearLayout(context)
    private val clockText = text(semiBold = false, color = CarPalette.TEXT)
    private val infoColumn = LinearLayout(context)
    private val dateText = text(semiBold = true, color = CarPalette.TEXT)
    private val placeText = text(semiBold = false, color = CarPalette.MUTED)
    private val weatherLineText = text(semiBold = false, color = CarPalette.MUTED)

    private val pill = LinearLayout(context)
    private val pillName = text(semiBold = true, color = CarPalette.ON_HIGHLIGHT)
    private val pillCountdown = text(semiBold = false, color = CarPalette.ON_HIGHLIGHT_MUTED)
    private val pillTicks = LinearLayout(context)
    private val pillTime = text(semiBold = false, color = CarPalette.ON_HIGHLIGHT)

    private val weatherColumn = LinearLayout(context)
    private val tempText = text(semiBold = false, color = CarPalette.TEXT)
    private val airText = text(semiBold = false, color = CarPalette.MUTED)

    private val middle = LinearLayout(context)

    private val ayahCard = LinearLayout(context)
    private val ayahTitle = text(semiBold = false, color = CarPalette.MUTED)
    private val ayahAudioButton = ImageButton(context)
    private val ayahArabic = TextView(context)
    private val ayahTranslation = text(semiBold = false, color = CarPalette.TEXT)

    private val tileRow = LinearLayout(context)
    private val tiles: List<Triple<CarHomeTile, LinearLayout, TextView>>

    private var compact: Boolean? = null
    private var tickSignature: Any? = null

    init {
        orientation = VERTICAL

        header.orientation = HORIZONTAL
        header.gravity = Gravity.CENTER_VERTICAL

        infoColumn.orientation = VERTICAL
        infoColumn.addView(dateText)
        infoColumn.addView(placeText)
        infoColumn.addView(weatherLineText)
        clockBlock.addView(clockText)
        clockBlock.addView(infoColumn)

        pill.orientation = HORIZONTAL
        pill.gravity = Gravity.CENTER_VERTICAL
        pill.isClickable = true
        pill.isFocusable = true
        pill.contentDescription = "All prayer times"
        pill.setOnClickListener { onOpenPrayerTimes() }
        val pillLeft = LinearLayout(context).apply {
            orientation = VERTICAL
            // Sized to their own text: stretched children would squeeze the longest label.
            val wrap = { LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT) }
            addView(pillName, wrap())
            addView(pillCountdown, wrap())
            pillTicks.orientation = HORIZONTAL
            addView(pillTicks, wrap())
        }
        pill.addView(pillLeft)
        pill.addView(pillTime)
        pill.addView(ImageView(context).apply {
            setImageResource(R.drawable.ic_car_chevron_right)
            setColorFilter(CarPalette.ON_HIGHLIGHT)
            layoutParams = LayoutParams(carDp(22), carDp(22))
        })

        weatherColumn.orientation = VERTICAL
        weatherColumn.gravity = Gravity.END
        weatherColumn.addView(tempText)
        weatherColumn.addView(airText)
        weatherColumn.setOnClickListener { onRefreshWeather() }
        infoColumn.setOnClickListener { onRefreshWeather() }
        // Both refresh the weather, so both are tall enough to hit.
        weatherColumn.minimumHeight = carDp(56)
        infoColumn.minimumHeight = carDp(56)
        infoColumn.gravity = Gravity.CENTER_VERTICAL

        header.addView(clockBlock)
        header.addView(pill)
        header.addView(speedBadge)
        header.addView(weatherColumn)

        middle.orientation = HORIZONTAL
        ayahCard.orientation = VERTICAL
        ayahCard.isClickable = true
        ayahCard.isFocusable = true
        ayahCard.setOnClickListener { onOpenAyah() }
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
        ayahArabic.setAutoSizeTextTypeUniformWithConfiguration(20, 76, 2, TypedValue.COMPLEX_UNIT_DIP)

        ayahTranslation.maxLines = 2

        ayahCard.addView(ayahHeader)
        ayahCard.addView(ayahArabic, LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f))
        ayahCard.addView(ayahTranslation, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))

        middle.addView(ayahCard, LayoutParams(0, LayoutParams.MATCH_PARENT, 1f))

        tileRow.orientation = HORIZONTAL
        tiles = CarHomeTile.entries.map { tile ->
            val label = text(semiBold = true, color = CarPalette.TEXT)
            val button = LinearLayout(context).apply {
                orientation = HORIZONTAL
                gravity = Gravity.CENTER
                isClickable = true
                isFocusable = true
                addView(ImageView(context).apply {
                    setImageDrawable(ContextCompat.getDrawable(context, tile.iconRes)?.mutate())
                    // A brand mark keeps its own colours: one tint would fill in its details.
                    if (tile != CarHomeTile.YOUTUBE) setColorFilter(CarPalette.TEXT)
                    layoutParams = LayoutParams(carDp(32), carDp(32)).apply { marginEnd = carDp(8) }
                })
                addView(label)
                setOnClickListener { onTile(tile) }
            }
            tileRow.addView(button)
            Triple(tile, button, label)
        }

        addView(header)
        addView(middle)
        addView(tileRow)
        setCompact(false)
    }

    private fun text(semiBold: Boolean, color: Int): TextView = TextView(context).apply {
        typeface = if (semiBold) this@CarHomeView.semiBold else regular
        setTextColor(color)
        // Not isSingleLine: that scrolls horizontally and loses centred text on an offscreen draw.
        maxLines = 1
        ellipsize = TextUtils.TruncateAt.END
        includeFontPadding = false
    }

    private fun TextView.size(dp: Float) = setTextSize(TypedValue.COMPLEX_UNIT_DIP, dp)

    /** Narrow or split screens stack the date under the clock and shrink every block. */
    fun setCompact(value: Boolean) {
        if (compact == value) return
        compact = value
        val gap = carDp(if (value) 10 else 16)

        header.layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, carDp(if (value) 136 else 112))
        clockBlock.orientation = if (value) VERTICAL else HORIZONTAL
        clockBlock.gravity = if (value) Gravity.START else Gravity.CENTER_VERTICAL
        clockBlock.layoutParams = LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f)
        clockText.size(if (value) 34f else 84f)
        clockText.layoutParams = LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT)
        infoColumn.layoutParams = LayoutParams(
            if (value) LayoutParams.MATCH_PARENT else 0,
            LayoutParams.WRAP_CONTENT,
            if (value) 0f else 1f
        ).apply { marginStart = if (value) 0 else gap }
        dateText.size(if (value) 16f else 22f)
        placeText.size(if (value) 16f else 18f)
        weatherLineText.size(if (value) 16f else 18f)

        pill.setPadding(carDp(if (value) 16 else 24), 0, carDp(if (value) 8 else 14), 0)
        pill.layoutParams = LayoutParams(LayoutParams.WRAP_CONTENT, carDp(if (value) 72 else 92))
            .apply { marginStart = gap }
        pillName.size(if (value) 17f else 22f)
        pillCountdown.size(16f)
        pillTime.size(if (value) 30f else 46f)
        pillTime.layoutParams = LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT)
            .apply {
                marginStart = gap
                marginEnd = carDp(4)
            }

        speedBadge.layoutParams =
            LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply { marginStart = gap }

        weatherColumn.layoutParams =
            LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply { marginStart = gap }
        weatherColumn.visibility = if (value) View.GONE else View.VISIBLE
        // Compact headers fold place and weather into one line under the date.
        placeText.visibility = if (value) View.GONE else View.VISIBLE
        weatherLineText.visibility = if (value) View.VISIBLE else View.GONE
        // Room for the place to wrap rather than be cut off.
        weatherLineText.maxLines = 2
        tempText.size(42f)
        airText.size(17f)

        middle.layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f).apply {
            topMargin = carDp(if (value) 8 else 16)
        }
        middle.minimumHeight = carDp(150)
        ayahCard.setPadding(
            carDp(if (value) 16 else 28),
            carDp(if (value) 10 else 16),
            carDp(if (value) 16 else 28),
            carDp(if (value) 12 else 20)
        )
        ayahTitle.size(if (value) 16f else 19f)
        ayahTranslation.size(if (value) 16f else 24f)
        val audio = carDp(if (value) 56 else 60)
        val audioPad = carDp(if (value) 15 else 14)
        ayahAudioButton.setPadding(audioPad, audioPad, audioPad, audioPad)
        ayahAudioButton.layoutParams = LayoutParams(audio, audio)

        val tileHeight = carDp(if (value) 56 else 72)
        tileRow.layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, tileHeight).apply {
            topMargin = carDp(if (value) 8 else 14)
        }
        tiles.forEachIndexed { index, (_, button, label) ->
            // Narrow screens put the word under the icon, so it gets the tile's whole width.
            button.orientation = if (value) VERTICAL else HORIZONTAL
            button.layoutParams = LayoutParams(0, LayoutParams.MATCH_PARENT, 1f).apply {
                if (index > 0) marginStart = carDp(if (value) 6 else 14)
            }
            // Compact icons are smaller, to leave the word its room.
            val icon = button.getChildAt(0)
            icon.layoutParams = LayoutParams(carDp(if (value) 24 else 32), carDp(if (value) 24 else 32)).apply {
                marginEnd = carDp(if (value) 0 else 8)
            }
            label.size(if (value) 16f else 20f)
        }
        applyBackgrounds()
    }

    private fun applyBackgrounds() {
        val radius = if (compact == true) 18 else 28
        ayahCard.background = roundedFill(CarPalette.CARD, radius, CarPalette.LINE)
        tiles.forEach { (_, button, _) ->
            button.background = roundedFill(CarPalette.CARD, if (compact == true) 16 else 22, CarPalette.LINE)
        }
        pill.background = roundedFill(CarPalette.HIGHLIGHT, 46)
    }

    fun bindClock(clock: String, date: String) {
        clockText.text = clock
        dateText.text = date
    }

    fun bindPlace(place: String, temperature: String, air: String) {
        placeText.text = place
        tempText.text = temperature
        airText.text = air
        weatherLineText.text = "$temperature · $air · $place"
    }

    fun bindPrayer(state: CarPrayerPill?, loadingLabel: String) {
        if (state == null) {
            pillName.text = loadingLabel
            pillCountdown.text = ""
            pillTime.visibility = View.GONE
            pillTicks.removeAllViews()
            tickSignature = null
            return
        }
        pillName.text = state.name
        pillCountdown.text = state.countdown
        pillTime.text = state.time
        pillTime.visibility = View.VISIBLE
        // Called every second by the clock; rebuild the ticks only when they would change.
        val signature = listOf(state.entries, state.nextKey, state.nowMinutes, compact)
        if (signature == tickSignature) return
        tickSignature = signature
        pillTicks.removeAllViews()
        state.entries.filter { it.key != PrayerKey.SUNRISE }.forEach { entry ->
            // Told apart by shape as well as shade: the next one is taller, a passed one is hollow.
            val next = entry.key == state.nextKey
            val passed = !next && entry.minutesOfDay < state.nowMinutes
            val shape = when {
                next -> roundedFill(CarPalette.ON_HIGHLIGHT, 2)
                passed -> roundedFill(Color.TRANSPARENT, 2, CarPalette.ON_HIGHLIGHT_SOFT)
                else -> roundedFill(CarPalette.ON_HIGHLIGHT_SOFT, 2)
            }
            pillTicks.addView(View(context).apply {
                background = shape
                layoutParams = LayoutParams(carDp(if (compact == true) 13 else 22), carDp(if (next) 9 else 5)).apply {
                    marginEnd = carDp(3)
                    topMargin = carDp(3)
                    gravity = Gravity.BOTTOM
                }
            })
        }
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

}
