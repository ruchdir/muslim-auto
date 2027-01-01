package com.ruchdir.muslimauto.car

import android.content.Context
import android.graphics.Typeface
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.TextView
import com.ruchdir.muslimauto.R
import com.ruchdir.muslimauto.home.PrayerKey
import com.ruchdir.muslimauto.home.PrayerTimeEntry

/** All of today's times in large cards, opened from the next-prayer capsule. */
class CarPrayerTimesView(
    context: Context,
    onOpenQibla: () -> Unit
) : LinearLayout(context) {

    private class Cell(val view: LinearLayout, val name: TextView, val time: TextView, val status: TextView)

    private val regular = context.carFont(R.font.ibm_plex_sans_thai_regular)
    private val semiBold = context.carFont(R.font.ibm_plex_sans_thai_semibold)

    private val titleText = context.pageTitle()
    private val subtitleText = context.pageSubtitle().apply { maxLines = 1 }
    private val clockText = text(regular, CarPalette.TEXT)
    private val qiblaButton = context.carButton("") { onOpenQibla() }
    private val rows = List(2) { LinearLayout(context) }
    private val cells: List<Cell>
    private var compact: Boolean? = null

    init {
        orientation = VERTICAL
        isClickable = true
        isFocusable = true
        setBackgroundColor(CarPalette.BACKGROUND)
        pagePadding()

        clockText.layoutParams =
            LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT)
        val header = context.pageHeader(titleText, listOf(qiblaButton, clockText))
        addView(header, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
        // The date and place get the whole width: beside the clock they are cut on a small screen.
        subtitleText.setPadding(carDp(4), 0, 0, 0)
        addView(subtitleText)

        cells = List(PrayerKey.entries.size) { index ->
            val name = text(semiBold, CarPalette.TEXT)
            val time = text(regular, CarPalette.TEXT)
            val status = text(regular, CarPalette.MUTED)
            val view = LinearLayout(context).apply {
                orientation = VERTICAL
                gravity = Gravity.CENTER_VERTICAL
                addView(name)
                addView(time)
                addView(status)
            }
            rows[index / 3].addView(view)
            Cell(view, name, time, status)
        }
        rows.forEach { row ->
            row.orientation = HORIZONTAL
            addView(row)
        }
        setCompact(false)
    }

    private fun text(face: Typeface, color: Int): TextView = TextView(context).apply {
        typeface = face
        setTextColor(color)
        maxLines = 1
        includeFontPadding = false
        ellipsize = TextUtils.TruncateAt.END
    }

    private fun TextView.size(dp: Float) = setTextSize(TypedValue.COMPLEX_UNIT_DIP, dp)

    fun setCompact(value: Boolean) {
        if (compact == value) return
        compact = value
        clockText.size(if (value) 30f else 44f)
        val gap = carDp(if (value) 8 else 14)
        rows.forEach { row ->
            row.layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f).apply { topMargin = gap }
        }
        cells.forEachIndexed { index, cell ->
            cell.view.setPadding(carDp(if (value) 14 else 30), 0, carDp(8), 0)
            cell.view.layoutParams = LayoutParams(0, LayoutParams.MATCH_PARENT, 1f).apply {
                if (index % 3 > 0) marginStart = gap
            }
            cell.name.size(if (value) 17f else 30f)
            cell.time.size(if (value) 38f else 78f)
            cell.status.size(if (value) 16f else 20f)
        }
    }

    fun bind(
        entries: List<PrayerTimeEntry>,
        nextKey: PrayerKey?,
        nowMinutes: Int,
        isThai: Boolean,
        subtitle: String,
        clock: String,
        qibla: String
    ) {
        titleText.text = if (isThai) "เวลาละหมาด" else "Prayer Times"
        subtitleText.text = subtitle
        clockText.text = clock
        qiblaButton.text = qibla
        cells.forEachIndexed { index, cell ->
            val key = PrayerKey.entries[index]
            val entry = entries.firstOrNull { it.key == key }
            val next = entry != null && key == nextKey
            val minutesLeft = entry?.let { (it.minutesOfDay - nowMinutes + MINUTES_PER_DAY) % MINUTES_PER_DAY }
            val passed = !next && entry != null && entry.minutesOfDay <= nowMinutes
            cell.name.text = if (isThai) key.thLabel else key.enLabel
            cell.time.text = entry?.timeText ?: "--:--"
            cell.status.text = when {
                entry == null || minutesLeft == null -> ""
                passed -> if (isThai) "ผ่านแล้ว" else "Passed"
                else -> countdown(minutesLeft, isThai)
            }
            cell.view.background = roundedFill(
                if (next) CarPalette.HIGHLIGHT else CarPalette.CARD,
                if (compact == true) 18 else 28,
                if (next) null else CarPalette.LINE
            )
            val main = when {
                next -> CarPalette.ON_HIGHLIGHT
                passed -> CarPalette.PASSED
                else -> CarPalette.TEXT
            }
            cell.name.setTextColor(main)
            cell.time.setTextColor(main)
            cell.status.setTextColor(
                when {
                    next -> CarPalette.ON_HIGHLIGHT_MUTED
                    passed -> CarPalette.PASSED
                    else -> CarPalette.MUTED
                }
            )
        }
    }

    companion object {
        private const val MINUTES_PER_DAY = 24 * 60

        fun countdown(minutes: Int, isThai: Boolean): String {
            val h = minutes / 60
            val m = minutes % 60
            return if (isThai) {
                if (h > 0) "อีก $h ชม. $m นาที" else "อีก $m นาที"
            } else {
                if (h > 0) "in ${h}h ${m}m" else "in ${m}m"
            }
        }
    }
}
