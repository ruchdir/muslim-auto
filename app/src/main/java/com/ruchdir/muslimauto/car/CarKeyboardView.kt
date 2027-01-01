package com.ruchdir.muslimauto.car

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.drawable.StateListDrawable
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.res.ResourcesCompat
import com.ruchdir.muslimauto.R

/** On-screen keyboard for the car display: Thai (Kedmanee), English, symbols and speech. */
@SuppressLint("ViewConstructor")
internal class CarKeyboardView(
    context: Context,
    private val dictation: CarDictation? = null
) : LinearLayout(context) {

    enum class Layout { THAI, ENGLISH, SYMBOLS }

    private val semiBold =
        ResourcesCompat.getFont(context, R.font.ibm_plex_sans_thai_semibold)
    private val regular =
        ResourcesCompat.getFont(context, R.font.ibm_plex_sans_thai_regular)

    private var target: CarKeyboardTarget? = null
    var layout = Layout.ENGLISH
        private set
    /** The letters to go back to from the symbols page. */
    private var letters = Layout.ENGLISH
    private var shifted = false
    private var isThaiUi = true
    var isListening = false
        private set
    /** Tells a finished or abandoned recording's late callbacks apart from the current one. */
    private var session = 0

    private val previewText = TextView(context).apply {
        typeface = regular
        setTextColor(CarPalette.TEXT)
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 20f)
        maxLines = 1
        // Keep the end of a long address in view, where the typing happens.
        ellipsize = TextUtils.TruncateAt.START
        gravity = Gravity.CENTER_VERTICAL
    }
    private val rows = LinearLayout(context).apply { orientation = VERTICAL }

    val isOpen: Boolean get() = visibility == View.VISIBLE
    val typesIntoWebPage: Boolean get() = target is WebFieldTarget

    init {
        orientation = VERTICAL
        setBackgroundColor(CarPalette.CARD)
        isClickable = true
        visibility = View.GONE
        val edge = carDp(8)
        setPadding(edge, carDp(4), edge, edge)
        addView(previewText, LayoutParams(LayoutParams.MATCH_PARENT, carDp(36)))
        addView(rows, LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f))
    }

    fun open(newTarget: CarKeyboardTarget, thaiUi: Boolean) {
        stopListening()
        target = newTarget
        isThaiUi = thaiUi
        shifted = false
        visibility = View.VISIBLE
        buildKeys()
        refreshPreview()
    }

    fun close() {
        stopListening()
        target = null
        visibility = View.GONE
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val available = MeasureSpec.getSize(heightMeasureSpec)
        val height = minOf(carDp(MAX_HEIGHT_DP), (available * MAX_HEIGHT_SHARE).toInt())
        super.onMeasure(widthMeasureSpec, MeasureSpec.makeMeasureSpec(height, MeasureSpec.EXACTLY))
    }

    private fun press(value: String) {
        val current = target ?: return
        current.type(value)
        if (shifted) {
            shifted = false
            buildKeys()
        }
        refreshPreview()
    }

    private fun stopListening() {
        if (!isListening) return
        isListening = false
        session++
        dictation?.cancel()
    }

    private fun toggleListening() {
        val speech = dictation ?: return
        if (isListening) {
            speech.stop()
            return
        }
        isListening = true
        val mine = ++session
        buildKeys()
        showStatus(if (isThaiUi) "กำลังฟัง พูดได้เลย" else "Listening, go ahead")
        // Speech follows the letters on the keys.
        speech.start(
            if (letters == Layout.THAI) "th-TH" else "en-US",
            object : CarDictation.Listener {
                override fun onPartial(text: String) {
                    if (mine == session) showStatus(text)
                }

                override fun onDone(text: String) {
                    if (mine != session) return
                    finishListening()
                    if (text.isNotEmpty()) target?.type(text)
                    refreshPreview()
                }

                override fun onError(message: String) {
                    if (mine != session) return
                    finishListening()
                    showStatus(message)
                }
            }
        )
    }

    private fun finishListening() {
        isListening = false
        buildKeys()
    }

    private fun showStatus(text: String) {
        previewText.text = text
        previewText.setTextColor(CarPalette.TEXT)
    }

    private fun refreshPreview() {
        val current = target ?: return
        current.preview { text ->
            previewText.text = text.ifEmpty { if (isThaiUi) "พิมพ์ได้เลย" else "Type here" }
            previewText.setTextColor(if (text.isEmpty()) CarPalette.MUTED else CarPalette.TEXT)
        }
    }

    private fun switchTo(next: Layout) {
        if (next != Layout.SYMBOLS) letters = next
        layout = next
        shifted = false
        buildKeys()
    }

    private fun buildKeys() {
        rows.removeAllViews()
        val pages = when (layout) {
            Layout.THAI -> if (shifted) THAI_SHIFTED else THAI
            Layout.ENGLISH -> if (shifted) ENGLISH_SHIFTED else ENGLISH
            Layout.SYMBOLS -> SYMBOLS
        }
        pages.forEachIndexed { index, keys ->
            val row = row()
            val isLastLetterRow = index == pages.lastIndex
            if (isLastLetterRow && layout != Layout.SYMBOLS) {
                row.addKey("⇧", weight = 1.4f, active = shifted, description = "Shift") {
                    shifted = !shifted
                    buildKeys()
                }
            }
            keys.forEach { value -> row.addKey(keyLabel(value)) { press(value) } }
            if (isLastLetterRow) {
                row.addKey("⌫", weight = 1.6f, description = if (isThaiUi) "ลบ" else "Delete") {
                    target?.backspace()
                    refreshPreview()
                }
            }
        }

        val bottom = row()
        bottom.addKey(
            if (layout != Layout.SYMBOLS) "123" else if (letters == Layout.THAI) "กขค" else "ABC",
            weight = 1.5f
        ) {
            switchTo(if (layout == Layout.SYMBOLS) letters else Layout.SYMBOLS)
        }
        bottom.addKey(if (letters == Layout.THAI) "EN" else "ไทย", weight = 1.3f) {
            switchTo(if (letters == Layout.THAI) Layout.ENGLISH else Layout.THAI)
        }
        if (dictation != null) bottom.addMicKey()
        bottom.addKey(if (isThaiUi) "เว้นวรรค" else "Space", weight = 3f) { press(" ") }
        bottom.addKey("@") { press("@") }
        bottom.addKey(".") { press(".") }
        bottom.addKey(".com", weight = 1.4f) { press(".com") }
        bottom.addKey(if (isThaiUi) "ตกลง" else "Enter", weight = 1.7f, active = true) {
            val current = target ?: return@addKey
            close()
            current.submit()
        }
        bottom.addKey(if (isThaiUi) "ซ่อน" else "Hide", weight = 1.3f) { close() }
    }

    private fun row(): LinearLayout = LinearLayout(context).apply {
        orientation = HORIZONTAL
        rows.addView(this, LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f))
    }

    private fun LinearLayout.addKey(
        label: String,
        weight: Float = 1f,
        active: Boolean = false,
        description: String? = null,
        onClick: () -> Unit
    ) {
        val key = TextView(context).apply {
            text = label
            typeface = semiBold
            setTextSize(TypedValue.COMPLEX_UNIT_SP, if (label.length > 2) 17f else 24f)
            setTextColor(if (active) CarPalette.ON_HIGHLIGHT else CarPalette.TEXT)
            gravity = Gravity.CENTER
            maxLines = 1
            includeFontPadding = false
            contentDescription = description
            // Keys must not take focus, or the field being typed into would lose it.
            isFocusable = false
            background = keyBackground(active)
            setOnClickListener { onClick() }
        }
        addView(key, keyParams(weight))
    }

    private fun LinearLayout.addMicKey() {
        val key = ImageView(context).apply {
            setImageResource(R.drawable.ic_car_mic)
            scaleType = ImageView.ScaleType.FIT_CENTER
            setColorFilter(if (isListening) CarPalette.ON_HIGHLIGHT else CarPalette.TEXT)
            val pad = carDp(8)
            setPadding(pad, pad, pad, pad)
            contentDescription = if (isThaiUi) "พูดเพื่อพิมพ์" else "Speak to type"
            isFocusable = false
            background = keyBackground(isListening)
            setOnClickListener { toggleListening() }
        }
        addView(key, keyParams(1.5f))
    }

    private fun keyBackground(active: Boolean) = StateListDrawable().apply {
        addState(intArrayOf(android.R.attr.state_pressed), roundedFill(CarPalette.OUTLINE, 10))
        addState(intArrayOf(), roundedFill(if (active) CarPalette.HIGHLIGHT else CarPalette.KEY, 10))
    }

    private fun keyParams(weight: Float) =
        LayoutParams(0, LayoutParams.MATCH_PARENT, weight).apply {
            val gap = carDp(3)
            setMargins(gap, gap, gap, gap)
        }

    /** Thai marks that sit above or below a letter are shown on a dotted circle. */
    private fun keyLabel(value: String): String {
        val alone = value.length == 1 &&
            Character.getType(value[0]) == Character.NON_SPACING_MARK.toInt()
        return if (alone) "◌$value" else value
    }

    internal companion object {
        private const val MAX_HEIGHT_DP = 420
        private const val MAX_HEIGHT_SHARE = 0.72f

        private fun keys(row: String): List<String> = row.map { it.toString() }

        val THAI = listOf(
            keys("ๅ/-ภถุึคตจขช"),
            keys("ๆไำพะัีรนยบล"),
            keys("ฟหกดเ้่าสวงฃ"),
            keys("ผปแอิืทมใฝ")
        )
        val THAI_SHIFTED = listOf(
            keys("+๑๒๓๔ู฿๕๖๗๘๙"),
            keys("๐\"ฎฑธํ๊ณฯญฐ,"),
            keys("ฤฆฏโฌ็๋ษศซ.ฅ"),
            keys("()ฉฮฺ์?ฒฬฦ")
        )
        val ENGLISH = listOf(
            keys("1234567890"),
            keys("qwertyuiop"),
            keys("asdfghjkl"),
            keys("zxcvbnm")
        )
        val ENGLISH_SHIFTED = listOf(
            keys("!@#$%^&*()"),
            keys("QWERTYUIOP"),
            keys("ASDFGHJKL"),
            keys("ZXCVBNM")
        )
        val SYMBOLS = listOf(
            keys("1234567890"),
            keys("@#$%&-+()/"),
            keys("*\"':;!?,_"),
            keys("=<>[]{}\\|~")
        )
    }
}
