package com.ruchdir.muslimauto.car

import android.content.Context
import android.graphics.Typeface
import android.widget.LinearLayout
import com.ruchdir.muslimauto.R
import com.ruchdir.muslimauto.home.TafsirPart
import com.ruchdir.muslimauto.home.TafsirRepository
import com.ruchdir.muslimauto.home.TafsirUiState

/** The Tafsir page on the car screen: what is being read, which parts to hear, and large controls. */
internal class CarTafsirView(
    context: Context,
    textFace: Typeface,
    arabicFace: Typeface
) : LinearLayout(context) {

    private val title = context.pageTitle()
    private val source = context.pageSubtitle()
    private val reader = TafsirReader(context, arabicFace, textFace).apply {
        background = roundedFill(CarPalette.CARD, CarPage.CORNER, CarPalette.LINE)
        clipToOutline = true
    }
    private val partButtons = TafsirPart.entries.associateWith { part ->
        context.carButton(TafsirRepository.label(part)) { TafsirRepository.togglePart(context, part) }
    }
    private val parts = CarChoiceRow(context)
    private var partsInBar = false
    private var position = ""
    private var surahTitle = ""
    private var shownParts: Set<TafsirPart>? = null
    private val bar = CarTransportBar(
        context,
        previousDescription = "ตอนก่อนหน้า",
        nextDescription = "ตอนถัดไป",
        onPrevious = { TafsirRepository.previous() },
        onPlay = { TafsirRepository.togglePlay(context) },
        onNext = { TafsirRepository.next() }
    )

    init {
        orientation = VERTICAL
        setBackgroundColor(CarPalette.BACKGROUND)
        pagePadding()

        val header = context.pageHeader(
            title = title,
            actions = listOf(
                context.carKey(R.drawable.ic_car_chevron_left, "ซูเราะฮ์ก่อนหน้า") { turnSurah(-1) },
                context.carKey(R.drawable.ic_car_chevron_right, "ซูเราะฮ์ถัดไป") { turnSurah(1) }
            ),
            subtitle = source
        )
        partButtons.values.forEach { parts.addView(it) }
        addView(header)
        addView(parts, context.pageBlock())
        addView(reader, context.pageBlock(height = 0, weight = 1f))
        addView(bar, context.pageBlock())
    }

    /**
     * A small screen has no height for a row of its own, so the choice of what is read moves down
     * beside the player and the place reached moves up to the title.
     */
    fun setShape(compact: Boolean, mirrored: Boolean) {
        bar.setShape(compact, mirrored)
        if (compact == partsInBar) return
        partsInBar = compact
        val buttons = partButtons.values.toList()
        if (compact) {
            buttons.forEach { it.setPadding(carDp(6), 0, carDp(6), 0) }
            bar.setExtras(buttons, fill = true)
            parts.visibility = GONE
        } else {
            bar.setExtras(emptyList())
            buttons.forEach {
                it.setPadding(carDp(18), 0, carDp(18), 0)
                parts.addView(it)
            }
            parts.visibility = VISIBLE
        }
        showTitle()
    }

    private fun showTitle() {
        title.showText(if (partsInBar && position.isNotEmpty()) "$surahTitle · $position" else surahTitle)
    }

    private fun turnSurah(step: Int) {
        val state = TafsirRepository.state.value
        val target = state.surahIndex + step
        if (target in state.surahs.indices) TafsirRepository.open(target)
    }

    fun render(state: TafsirUiState) {
        val surah = state.surah ?: return
        surahTitle = "ตัฟซีร · ${surah.number} ${surah.name}"
        position = state.position
        showTitle()
        source.showText(state.message ?: state.source)
        if (state.parts != shownParts) {
            shownParts = state.parts
            partButtons.forEach { (part, button) ->
                val on = part in state.parts
                val label = TafsirRepository.label(part)
                styleChoice(button, on)
                // The tick says what is read without relying on a shade of grey.
                button.text = if (on) button.iconLabel(R.drawable.ic_car_check, label) else label
            }
        }
        bar.render(
            title = state.position,
            playing = state.playing,
            playLabel = "ฟัง",
            stopLabel = "หยุด"
        )

        val step = state.step ?: return
        reader.show(
            arabic = if (step.part == TafsirPart.TAFSIR) emptyList() else step.words,
            activeWord = if (state.playing && step.part == TafsirPart.ARABIC) state.activeWord else -1,
            body = if (step.part == TafsirPart.ARABIC) "" else TafsirRepository.shown(step.text)
        )
    }

    /** A finger drag or fling on the car screen moves the text. */
    fun scrollContentBy(dy: Int) = reader.scrollBy(0, dy)

    fun flingContent(vy: Int) = reader.fling(vy)
}
