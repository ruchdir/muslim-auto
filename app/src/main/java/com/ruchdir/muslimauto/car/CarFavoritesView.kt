package com.ruchdir.muslimauto.car

import android.widget.ScrollView
import android.text.style.ForegroundColorSpan
import android.text.Spanned
import android.text.SpannableStringBuilder
import android.content.Context
import android.graphics.Typeface
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.TextView
import com.ruchdir.muslimauto.R
import com.ruchdir.muslimauto.home.DailyQuranAyah
import com.ruchdir.muslimauto.home.FavoritesPlayback
import com.ruchdir.muslimauto.home.FavoritesPlayer

/** The hearted Ayahs on the car screen: tap one to hear the list from there. */
internal class CarFavoritesView(
    context: Context,
    private val arabicFace: Typeface,
    private val textFace: Typeface
) : LinearLayout(context) {

    private var ayahs: List<DailyQuranAyah> = emptyList()
    private var playback = FavoritesPlayback()
    private var isThai = true
    private var shownList: List<Any?>? = null

    private val title = context.pageTitle()
    /** The list was asked for while an Ayah is being recited. */
    private var listWanted = false
    private val reference = text(18f, CarPalette.MUTED, textFace).apply { gravity = Gravity.CENTER }
    private val arabic = text(46f, CarPalette.TEXT, arabicFace).apply {
        gravity = Gravity.CENTER
        textDirection = View.TEXT_DIRECTION_RTL
    }
    private val meaning = text(26f, CarPalette.TEXT, textFace).apply { gravity = Gravity.CENTER }
    // The Arabic and its meaning each keep their own part of the screen and follow the reciter.
    private val arabicScroll = scroller(arabic)
    private val meaningScroll = scroller(meaning)
    private val focus = LinearLayout(context).apply {
        orientation = VERTICAL
        addView(reference, LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        addView(arabicScroll, LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 3f))
        addView(
            meaningScroll,
            LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 2f).apply { topMargin = carDp(10) }
        )
    }
    private val empty = text(17f, CarPalette.MUTED, textFace).apply { gravity = Gravity.CENTER }
    /** Between the Ayah being recited, shown large, and the list. */
    private val listKey = context.carKey(R.drawable.ic_car_list, "Show the list") {
        listWanted = !listWanted
        show()
    }
    private val bar = CarTransportBar(
        context,
        previousDescription = "Previous ayah",
        nextDescription = "Next ayah",
        onPrevious = { FavoritesPlayer.previous() },
        onPlay = {
            if (playback.verseKey != null) FavoritesPlayer.togglePause() else FavoritesPlayer.play(context, ayahs)
        },
        onNext = { FavoritesPlayer.next() }
    )
    private val adapter = Rows()
    private val list = ListView(context).apply {
        divider = null
        dividerHeight = carDp(6)
        adapter = this@CarFavoritesView.adapter
    }

    init {
        orientation = VERTICAL
        setBackgroundColor(CarPalette.BACKGROUND)
        pagePadding()
        isClickable = true
        addView(context.pageHeader(title, listOf(listKey)))
        listOf(focus, empty, list).forEach { addView(it, context.pageBlock(height = 0, weight = 1f)) }
        addView(bar, context.pageBlock())
    }

    fun setShape(compact: Boolean, mirrored: Boolean) = bar.setShape(compact, mirrored)

    fun bind(favorites: List<DailyQuranAyah>, state: FavoritesPlayback, thai: Boolean) {
        if (state.verseKey == null) listWanted = false
        val moved = state.verseKey != playback.verseKey
        ayahs = favorites
        playback = state
        isThai = thai
        if (moved) {
            arabicScroll.scrollTo(0, 0)
            meaningScroll.scrollTo(0, 0)
        }
        title.text = (if (thai) "อายะฮ์ที่ชอบ" else "Favourite ayahs") + " (${favorites.size})"
        empty.text = if (thai) {
            "ยังไม่มีอายะฮ์ที่ชอบ กดรูปหัวใจในหน้าอ่านเพื่อเพิ่ม"
        } else {
            "No favourites yet. Press the heart on the reading page."
        }
        show()
    }

    private fun show() {
        val current = ayahs.firstOrNull { it.verseKey == playback.verseKey }
        val large = current != null && !listWanted
        focus.visibility = if (large) View.VISIBLE else View.GONE
        list.visibility = if (!large && ayahs.isNotEmpty()) View.VISIBLE else View.GONE
        empty.visibility = if (ayahs.isEmpty()) View.VISIBLE else View.GONE
        listKey.visibility = if (current != null) View.VISIBLE else View.GONE
        bar.visibility = if (ayahs.isEmpty()) View.GONE else View.VISIBLE
        bar.render(
            title = current?.let { "${it.surahNameEn} ${it.verseKey}" }
                ?: if (isThai) "ฟังต่อกันทุกอายะฮ์" else "Play them in turn",
            playing = playback.isPlaying,
            playLabel = if (isThai) "ฟัง" else "Listen",
            stopLabel = if (isThai) "หยุด" else "Pause"
        )
        // The rows do not follow the words, so they are redrawn only when they would look different.
        val listed = listOf(ayahs, playback.verseKey, isThai)
        if (listed != shownList) {
            shownList = listed
            adapter.notifyDataSetChanged()
        }
        if (current == null) return
        reference.showText("${current.surahNameEn} ${current.verseKey}")
        // Only the word being recited is gold.
        var activeStart = -1
        val words = playback.words.ifEmpty { listOf(current.arabicUthmani) }
        arabic.text = SpannableStringBuilder().apply {
            words.forEachIndexed { index, word ->
                if (index > 0) append(' ')
                val start = length
                append(word)
                if (index == playback.activeWord) {
                    activeStart = start
                    setSpan(ForegroundColorSpan(CarPalette.GOLD_CURRENT), start, length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                }
            }
        }
        val translation = translationOf(current)
        meaning.showText(translation)
        // A long Ayah gets smaller letters, and scrolls if that is still not enough.
        val long = current.arabicUthmani.length > 220 || translation.length > 260
        arabic.setTextSize(TypedValue.COMPLEX_UNIT_SP, if (long) 34f else 48f)
        meaning.setTextSize(TypedValue.COMPLEX_UNIT_SP, if (long) 22f else 28f)
        if (activeStart >= 0) follow(activeStart, playback.activeWord.toFloat() / words.lastIndex.coerceAtLeast(1))
    }

    /** Keeps the recited word on screen, and moves the meaning along by the same share. */
    private fun follow(activeStart: Int, share: Float) {
        arabic.post {
            val layout = arabic.layout ?: return@post
            val line = layout.getLineForOffset(activeStart.coerceAtMost(arabic.text.length))
            arabicScroll.smoothScrollTo(0, (layout.getLineTop(line) - arabicScroll.height / 3).coerceAtLeast(0))
            val hidden = (meaning.height - meaningScroll.height).coerceAtLeast(0)
            meaningScroll.smoothScrollTo(0, (hidden * share).toInt())
        }
    }

    private fun scroller(content: TextView) = ScrollView(context).apply {
        isFillViewport = true
        isVerticalScrollBarEnabled = false
        content.gravity = Gravity.CENTER
        addView(content)
    }

    fun scrollContentBy(dy: Int) {
        if (focus.visibility == View.VISIBLE) scrolled(dy).scrollBy(0, dy) else list.scrollListBy(dy)
    }

    fun flingContent(vy: Int) {
        if (focus.visibility == View.VISIBLE) scrolled(vy).fling(vy) else list.fling(vy)
    }

    /** A swipe moves the meaning while there is more of it that way, then the Arabic. */
    private fun scrolled(direction: Int) =
        if (meaningScroll.canScrollVertically(direction)) meaningScroll else arabicScroll

    private inner class Rows : BaseAdapter() {
        override fun getCount() = ayahs.size
        override fun getItem(position: Int) = ayahs[position]
        override fun getItemId(position: Int) = position.toLong()

        override fun getView(position: Int, convertView: View?, parent: ViewGroup?): View {
            val row = convertView as? LinearLayout ?: newRow()
            val ayah = ayahs[position]
            val current = ayah.verseKey == playback.verseKey
            (row.getChildAt(0) as TextView).apply {
                this.text = "${ayah.surahNameEn} ${ayah.verseKey}"
                setTextColor(if (current) CarPalette.GOLD_CURRENT else CarPalette.MUTED)
            }
            (row.getChildAt(1) as TextView).text = ayah.arabicUthmani
            (row.getChildAt(2) as TextView).text = translationOf(ayah)
            row.setOnClickListener { FavoritesPlayer.play(context, ayahs, position) }
            return row
        }

        private fun newRow() = LinearLayout(context).apply {
            orientation = VERTICAL
            setPadding(carDp(14), carDp(10), carDp(14), carDp(10))
            background = roundedFill(CarPalette.CARD, CarPage.CORNER)
            addView(text(CarPage.SECONDARY_SP, CarPalette.MUTED, textFace))
            addView(
                text(34f, CarPalette.TEXT, arabicFace).apply {
                    textDirection = View.TEXT_DIRECTION_RTL
                    maxLines = 2
                    ellipsize = TextUtils.TruncateAt.END
                },
                LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            )
            addView(
                text(20f, CarPalette.ITEM, textFace).apply {
                    maxLines = 2
                    ellipsize = TextUtils.TruncateAt.END
                }
            )
        }
    }

    /** The meaning in the app's language, or the other one where that is missing. */
    private fun translationOf(ayah: DailyQuranAyah): String =
        if (isThai) ayah.translationTh.ifBlank { ayah.translationEn }
        else ayah.translationEn.ifBlank { ayah.translationTh }

    private fun text(sp: Float, color: Int, face: Typeface) = TextView(context).apply {
        setTextSize(TypedValue.COMPLEX_UNIT_SP, sp)
        setTextColor(color)
        typeface = face
    }
}
