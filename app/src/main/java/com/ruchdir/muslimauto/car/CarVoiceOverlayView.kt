package com.ruchdir.muslimauto.car

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.core.content.res.ResourcesCompat
import com.ruchdir.muslimauto.R

/**
 * Floating translucent Voice Assistant card shown on the Android Auto car display while
 * listening or confirming a spoken Thai/English command.
 *
 * Pure Android Views (no Compose) to obey AGENTS.md §3E inside Presentation.
 */
class CarVoiceOverlayView(
    context: Context,
    private val onCancel: () -> Unit,
    private val onRetry: () -> Unit
) : FrameLayout(context) {

    private val fontRegular by lazy {
        ResourcesCompat.getFont(context, R.font.ibm_plex_sans_thai_regular) ?: Typeface.DEFAULT
    }
    private val fontSemiBold by lazy {
        ResourcesCompat.getFont(context, R.font.ibm_plex_sans_thai_semibold) ?: Typeface.DEFAULT_BOLD
    }
    private val fontBold by lazy {
        ResourcesCompat.getFont(context, R.font.ibm_plex_sans_thai_bold) ?: Typeface.DEFAULT_BOLD
    }

    private val card: LinearLayout
    private val micRing: FrameLayout
    private val pulse = VoicePulseView(context)
    private val micIcon: ImageView
    private val titleText: TextView
    private val transcriptText: TextView
    private val feedbackText: TextView
    private val retryBtn: Button
    private val closeBtn: Button

    init {
        isClickable = true
        isFocusable = true
        setBackgroundColor(Color.parseColor("#B8000000"))
        layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT)
        setOnClickListener { onCancel() }

        card = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            isClickable = true
            setPadding(carDp(26), carDp(22), carDp(26), carDp(20))
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#F50F2D2E"))
                cornerRadius = carDp(CarPage.CORNER).toFloat()
                setStroke(carDp(2), CarPalette.HIGHLIGHT)
            }
            layoutParams = LayoutParams(carDp(500), ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER)
        }
        addOnLayoutChangeListener { _, left, _, right, _, oldLeft, _, oldRight, _ ->
            val newW = right - left
            val oldW = oldRight - oldLeft
            if (newW > 0 && newW != oldW) {
                val targetW = minOf(carDp(500), (newW - carDp(36)).coerceAtLeast(carDp(260)))
                val lp = card.layoutParams as? LayoutParams
                if (lp != null && lp.width != targetW) {
                    lp.width = targetW
                    card.layoutParams = lp
                }
            }
        }

        micRing = FrameLayout(context).apply {
            addView(
                pulse,
                LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT)
            )
            layoutParams = LinearLayout.LayoutParams(carDp(116), carDp(116)).apply {
                bottomMargin = carDp(8)
            }
        }
        micIcon = ImageView(context).apply {
            setImageDrawable(ContextCompat.getDrawable(context, R.drawable.ic_car_mic))
            setColorFilter(CarPalette.HIGHLIGHT)
            layoutParams = LayoutParams(carDp(34), carDp(34), Gravity.CENTER)
        }
        micRing.addView(micIcon)

        titleText = TextView(context).apply {
            text = "กำลังฟังคำสั่งเสียง..."
            textSize = 20f
            typeface = fontBold
            setTextColor(CarPalette.TEXT)
            gravity = Gravity.CENTER
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = carDp(6)
            }
        }

        transcriptText = TextView(context).apply {
            text = ""
            textSize = 22f
            typeface = fontSemiBold
            setTextColor(CarPalette.HIGHLIGHT)
            gravity = Gravity.CENTER
            maxLines = 2
            ellipsize = TextUtils.TruncateAt.END
            visibility = View.GONE
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = carDp(8)
            }
        }

        feedbackText = TextView(context).apply {
            text = ""
            textSize = 16f
            typeface = fontRegular
            setTextColor(CarPalette.ITEM)
            gravity = Gravity.CENTER
            maxLines = 3
            ellipsize = TextUtils.TruncateAt.END
            setLineSpacing(carDp(2).toFloat(), 1.12f)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = carDp(18)
            }
        }

        val btnRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }

        retryBtn = makePill("พูดใหม่", "#C2A56D", "#000000") { onRetry() }.apply {
            visibility = View.GONE
            (layoutParams as? LinearLayout.LayoutParams)?.marginEnd = carDp(10)
        }
        closeBtn = makePill("ปิด", "#143637", "#E8E4D8") { onCancel() }

        btnRow.addView(retryBtn)
        btnRow.addView(closeBtn)

        card.addView(micRing)
        card.addView(titleText)
        card.addView(transcriptText)
        card.addView(feedbackText)
        card.addView(btnRow)
        addView(card)
    }

    /** How loud the microphone hears, which changes too often to redraw the whole panel. */
    fun setLevel(level: Float) {
        pulse.level = level
    }

    fun bind(state: VoiceCommandState, isThai: Boolean) {
        val accentHex = when (state.phase) {
            VoicePhase.LISTENING -> "#C2A56D"
            VoicePhase.SUCCESS -> "#C2A56D"
            VoicePhase.ERROR -> "#F87171"
            VoicePhase.IDLE -> "#C2A56D"
        }
        val accentColor = Color.parseColor(accentHex)

        card.background = GradientDrawable().apply {
            setColor(Color.parseColor("#F50F2D2E"))
            cornerRadius = carDp(CarPage.CORNER).toFloat()
            setStroke(carDp(2), accentColor)
        }
        val speaking = state.phase == VoicePhase.LISTENING && state.speaking
        pulse.color = accentColor
        pulse.level = state.rmsLevel
        pulse.mode = when {
            speaking -> VoicePulseView.Mode.SPEAKING
            state.phase == VoicePhase.LISTENING -> VoicePulseView.Mode.LISTENING
            else -> VoicePulseView.Mode.STILL
        }
        // The bars take the microphone's place while it is not yet open.
        micIcon.visibility = if (speaking) View.INVISIBLE else View.VISIBLE
        micIcon.setColorFilter(accentColor)

        titleText.text = when (state.phase) {
            VoicePhase.LISTENING -> when {
                state.speaking -> if (isThai) "กำลังตอบรับ" else "Answering"
                else -> if (isThai) "กำลังฟังคำสั่งเสียง..." else "Listening..."
            }
            VoicePhase.SUCCESS -> if (isThai) "รับคำสั่งเรียบร้อย" else "Command Executed"
            VoicePhase.ERROR -> if (isThai) "ไม่สามารถรับคำสั่งเสียง" else "Voice Unavailable"
            VoicePhase.IDLE -> ""
        }

        if (state.liveTranscript.isNotBlank()) {
            transcriptText.text = "“${state.liveTranscript}”"
            transcriptText.setTextColor(accentColor)
            transcriptText.visibility = View.VISIBLE
        } else {
            transcriptText.visibility = View.GONE
        }

        feedbackText.text = state.resultFeedback
        retryBtn.text = retryBtn.iconLabel(R.drawable.ic_car_mic, if (isThai) "พูดใหม่" else "Try Again")
        retryBtn.visibility = if (state.phase == VoicePhase.ERROR && !state.needsMicPermission) {
            View.VISIBLE
        } else {
            View.GONE
        }
        closeBtn.text = if (isThai) "ปิด" else "Close"
    }

    private fun makePill(label: String, bgHex: String, fgHex: String, onClick: () -> Unit): Button {
        val h = carDp(56)
        return Button(context).apply {
            text = label
            isAllCaps = false
            textSize = 16f
            typeface = fontSemiBold
            setTextColor(Color.parseColor(fgHex))
            minHeight = h
            minimumHeight = h
            setPadding(carDp(22), 0, carDp(22), 0)
            background = GradientDrawable().apply {
                setColor(Color.parseColor(bgHex))
                cornerRadius = carDp(CarPage.CORNER).toFloat()
            }
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                h
            )
            setOnClickListener { onClick() }
        }
    }
}
