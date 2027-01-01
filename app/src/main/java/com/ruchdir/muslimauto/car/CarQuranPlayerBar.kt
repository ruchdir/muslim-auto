package com.ruchdir.muslimauto.car

import android.content.Context
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import com.ruchdir.muslimauto.R
import kotlin.math.roundToInt

/**
 * Qur'an controls on the bottom edge of the car screen. With a Surah loaded it plays, pauses and
 * skips; on Home it also stays visible while idle so a Surah can be started from there.
 */
class CarQuranPlayerBar(
    context: Context,
    private val actions: Actions
) : CarPlayerBar(context) {

    interface Actions {
        fun previous()
        fun playPause()
        fun next()
        fun fullscreen()
        fun close()
        fun openList()
        fun random()
        fun start()
        fun alKahf()
    }

    data class Model(
        val title: String,
        val subtitle: String,
        val hasSurah: Boolean,
        val paused: Boolean,
        /** 0..1, or null when the length is unknown. */
        val progress: Float?,
        val showKahf: Boolean,
        /** Controls on the left, for when the menu has been moved to that side. */
        val mirrored: Boolean,
        val compact: Boolean,
        val isThai: Boolean
    )

    private val subtitleText = context.pageSubtitle().apply { maxLines = 1 }

    private val progressFill = View(context).apply { background = roundedFill(CarPalette.HIGHLIGHT, 2) }
    private val progressRest = View(context).apply { setBackgroundColor(CarPalette.LINE) }
    private val progress = LinearLayout(context).apply {
        orientation = HORIZONTAL
        addView(progressFill, LayoutParams(0, LayoutParams.MATCH_PARENT, 0f))
        addView(progressRest, LayoutParams(0, LayoutParams.MATCH_PARENT, 1f))
    }

    private val prevButton = context.carKey(R.drawable.ic_car_prev, "Previous Surah") { actions.previous() }
    private val nextButton = context.carKey(R.drawable.ic_car_skip_next, "Next Surah") { actions.next() }
    private val fullButton =
        context.carKey(R.drawable.ic_car_fullscreen, "Fullscreen Karaoke Ayah") { actions.fullscreen() }
    private val closeButton = context.carKey(R.drawable.ic_car_close, "Close Quran player") { actions.close() }
    private val listButton = context.carKey(R.drawable.ic_car_list, "114 Surahs") { actions.openList() }
    private val randomButton = context.carKey(R.drawable.ic_car_shuffle, "Random Ayah") { actions.random() }
    private val kahfButton = context.carButton("") { actions.alKahf() }

    private var model: Model? = null
    private var arrangement: List<Any>? = null

    init {
        titles.addView(subtitleText)
        isClickable = true
        playKey.setOnClickListener { if (model?.hasSurah == true) actions.playPause() else actions.start() }
        titles.setOnClickListener { if (model?.hasSurah == true) actions.fullscreen() else actions.openList() }
        place()
    }

    override fun place() {
        val model = model ?: return
        val controls: List<View> = if (model.hasSurah) {
            val transport = listOf(prevButton, playKey, nextButton)
            // Previous stays left of next on both sides.
            if (mirrored) listOf(closeButton, fullButton, randomButton) + transport
            else transport + listOf(randomButton, fullButton, closeButton)
        } else {
            val idle = listOfNotNull(listButton, randomButton, kahfButton.takeIf { model.showKahf }, playKey)
            if (mirrored) idle.reversed() else idle
        }
        val bar = progress.takeIf { model.hasSurah && model.progress != null && !compact }
        bar?.layoutParams = LayoutParams(carDp(200), carDp(4)).apply {
            marginStart = carDp(12)
            marginEnd = carDp(12)
        }
        subtitleText.setTextSize(TypedValue.COMPLEX_UNIT_DIP, if (compact) 16f else 17f)
        subtitleText.gravity = if (mirrored) Gravity.END else Gravity.START
        arrange(controls, beside = bar)
    }

    fun render(next: Model) {
        model = next
        val signature = listOf(next.hasSurah, next.showKahf, next.mirrored, next.compact, next.progress != null)
        if (signature != arrangement) {
            arrangement = signature
            compact = next.compact
            mirrored = next.mirrored
            place()
        }
        titleText.showText(next.title)
        subtitleText.showText(next.subtitle)
        kahfButton.showText(if (next.isThai) "อัลกะฮ์ฟิ" else "Al-Kahf")

        val playing = next.hasSurah && !next.paused
        showPlay(
            playing,
            if (playing) {
                if (next.isThai) "หยุด" else "Pause"
            } else {
                if (next.isThai) "เล่น" else "Play"
            }
        )

        // Finer steps than this do not show on the bar.
        val fraction = ((next.progress?.coerceIn(0f, 1f) ?: 0f) * 200).roundToInt() / 200f
        val fill = progressFill.layoutParams as LayoutParams
        if (fill.weight != fraction) {
            fill.weight = fraction
            (progressRest.layoutParams as LayoutParams).weight = 1f - fraction
            progress.requestLayout()
        }
    }
}
