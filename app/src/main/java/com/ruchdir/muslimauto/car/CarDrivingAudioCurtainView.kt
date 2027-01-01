package com.ruchdir.muslimauto.car

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.core.content.res.ResourcesCompat
import com.ruchdir.muslimauto.R
import kotlin.math.min

/**
 * Compact Google-Maps-style floating GPS Speedometer badge for the Android Auto display.
 * Displays live speed (km/h), speed-aware accent ring, and GPS fix indicator dot.
 */
class CarSpeedometerBadgeView(context: Context) : LinearLayout(context) {

    private val fontBold by lazy {
        ResourcesCompat.getFont(context, R.font.ibm_plex_sans_thai_bold) ?: Typeface.DEFAULT_BOLD
    }
    private val fontSemiBold by lazy {
        ResourcesCompat.getFont(context, R.font.ibm_plex_sans_thai_semibold) ?: Typeface.DEFAULT_BOLD
    }

    private val speedValueText: TextView
    private val unitRow: LinearLayout
    private val gpsDot: View
    private val unitText: TextView
    private val lockDot: TextView

    private var isCompactInline: Boolean = false
    private var drawnLook: Triple<String, String, Boolean>? = null

    init {
        orientation = VERTICAL
        gravity = Gravity.CENTER
        applySizeMetrics()
        background = makeBadgeBg("#3A3A41")

        speedValueText = TextView(context).apply {
            text = "--"
            textSize = 24f
            typeface = fontBold
            setTextColor(Color.parseColor("#E4E4E8"))
            gravity = Gravity.CENTER
            maxLines = 1
            includeFontPadding = false
        }

        unitRow = LinearLayout(context).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER
        }

        gpsDot = View(context).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#77777F"))
            }
            layoutParams = LayoutParams(carDp(6), carDp(6)).apply {
                marginEnd = carDp(4)
            }
        }

        unitText = TextView(context).apply {
            text = "km/h"
            textSize = 16f
            typeface = fontSemiBold
            setTextColor(Color.parseColor("#A1A1A8"))
            maxLines = 1
            includeFontPadding = false
        }

        lockDot = TextView(context).apply {
            text = "· ฟังเสียง"
            textSize = 16f
            typeface = fontSemiBold
            setTextColor(Color.parseColor("#B4B5BB"))
            visibility = View.GONE
            maxLines = 1
            setPadding(carDp(3), 0, 0, 0)
            includeFontPadding = false
        }

        unitRow.addView(gpsDot)
        unitRow.addView(unitText)
        unitRow.addView(lockDot)

        addView(speedValueText)
        addView(unitRow)
    }

    fun setCompactInline(compact: Boolean) {
        if (isCompactInline == compact) return
        isCompactInline = compact
        applySizeMetrics()
    }

    private fun applySizeMetrics() {
        if (isCompactInline) {
            setPadding(carDp(11), carDp(4), carDp(11), carDp(4))
            minimumWidth = carDp(66)
            minimumHeight = carDp(48)
        } else {
            setPadding(carDp(12), carDp(6), carDp(12), carDp(6))
            minimumWidth = carDp(68)
            minimumHeight = carDp(64)
        }
    }

    fun bind(state: DrivingSafetyState, isThai: Boolean) {
        speedValueText.text = when {
            !state.hasLocationPermission -> "GPS"
            !state.hasGpsFix -> "--"
            else -> state.speedKmh.toString()
        }
        speedValueText.textSize = when {
            !state.hasLocationPermission -> 16f
            isCompactInline -> 19f
            else -> 24f
        }

        val speedColor = when {
            !state.hasGpsFix -> "#A1A1AA"
            state.isOverSpeedLimit || state.speedKmh >= 120 -> "#F87171"
            state.speedKmh >= 90 -> "#FBBF24"
            else -> "#FAFAFA"
        }
        speedValueText.setTextColor(Color.parseColor(speedColor))

        val strokeHex = when {
            state.isOverSpeedLimit -> "#EF4444"
            state.shouldLockVideo -> "#F59E0B"
            state.speedKmh >= 120 -> "#EF4444"
            state.hasGpsFix && state.speedKmh > 0 -> "#38BDF8"
            state.hasGpsFix -> "#3F3F46"
            else -> "#27272A"
        }
        val dotHex = when {
            !state.hasLocationPermission || state.isOverSpeedLimit -> "#EF4444"
            state.hasGpsFix -> "#4ADE80"
            else -> "#F59E0B"
        }
        val look = Triple(strokeHex, dotHex, isCompactInline)
        if (look != drawnLook) {
            drawnLook = look
            background = makeBadgeBg(strokeHex)
            gpsDot.background = ovalFill(Color.parseColor(dotHex))
        }

        unitText.text = when {
            !state.hasLocationPermission -> if (isThai) "ไม่มีสิทธิ์" else "No GPS"
            else -> "km/h"
        }
        unitText.textSize = 16f
        when {
            state.isOverSpeedLimit -> {
                lockDot.visibility = View.VISIBLE
                lockDot.setTextColor(Color.parseColor("#F87171"))
                lockDot.text = if (isThai) "· เกิน ${state.speedLimitKmh}" else "· >${state.speedLimitKmh}"
            }
            state.shouldLockVideo -> {
                lockDot.visibility = View.VISIBLE
                lockDot.setTextColor(Color.parseColor("#FBBF24"))
                lockDot.text = if (isThai) "· เสียง" else "· Audio"
            }
            else -> {
                lockDot.visibility = View.GONE
            }
        }
    }

    private fun makeBadgeBg(strokeHex: String): GradientDrawable {
        return GradientDrawable().apply {
            setColor(Color.parseColor("#E80E0E10"))
            cornerRadius = carDp(if (isCompactInline) 14 else 18).toFloat()
            setStroke(carDp(if (isCompactInline) 1 else 2), Color.parseColor(strokeHex))
        }
    }
}

/**
 * Opaque automotive Driving Safety Curtain that covers the YouTube picture while the
 * vehicle is in motion, leaving audio playing uninterrupted with a large glanceable speedometer,
 * Now Playing title, Play/Pause and Home Dashboard controls.
 *
 * Pure Android Views (no Compose) to comply with AGENTS.md §3E inside Presentation.
 */
class CarDrivingAudioCurtainView(
    context: Context,
    private val onTogglePlayPause: () -> Unit,
    private val onGoCarHome: () -> Unit
) : FrameLayout(context) {

    private val fontRegular by lazy {
        ResourcesCompat.getFont(context, R.font.ibm_plex_sans_thai_regular) ?: Typeface.DEFAULT
    }
    private val fontMedium by lazy {
        ResourcesCompat.getFont(context, R.font.ibm_plex_sans_thai_medium) ?: fontRegular
    }
    private val fontSemiBold by lazy {
        ResourcesCompat.getFont(context, R.font.ibm_plex_sans_thai_semibold) ?: Typeface.DEFAULT_BOLD
    }
    private val fontBold by lazy {
        ResourcesCompat.getFont(context, R.font.ibm_plex_sans_thai_bold) ?: Typeface.DEFAULT_BOLD
    }

    private val contentWrapper: LinearLayout
    private val safetyBannerText: TextView
    private val speedGaugeView: SpeedRingView
    private val bigSpeedText: TextView
    private val bigUnitText: TextView
    private val sourceLabelText: TextView
    private val nowPlayingTitleText: TextView
    private val playPauseBtn: Button
    private val homeBtn: Button

    init {
        isClickable = true
        isFocusable = true
        setBackgroundColor(Color.parseColor("#FF000000"))
        layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT)

        val curtainScroll = ScrollView(context).apply {
            isVerticalScrollBarEnabled = false
            isFillViewport = true
            overScrollMode = View.OVER_SCROLL_NEVER
            layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT)
        }

        contentWrapper = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(carDp(24), carDp(18), carDp(24), carDp(78))
            layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT)
        }

        // Top Safety Pill
        safetyBannerText = TextView(context).apply {
            text = "ขับรถอยู่ ปิดภาพไว้ก่อน จอดแล้วภาพจะกลับมา"
            textSize = 16f
            typeface = fontSemiBold
            setTextColor(Color.parseColor("#E4E4E8"))
            gravity = Gravity.CENTER
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            setPadding(carDp(16), carDp(7), carDp(16), carDp(7))
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#33B4B5BB"))
                cornerRadius = carDp(20).toFloat()
                setStroke(carDp(1), Color.parseColor("#3A3A41"))
            }
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = carDp(18)
            }
        }

        // Center Row: Speedometer Ring + Now Playing Audio Controls
        val centerRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = carDp(16)
            }
        }

        // Left: Large Speedometer Gauge (168dp so narrow 704px panes have generous room for buttons)
        val speedBox = FrameLayout(context).apply {
            layoutParams = LinearLayout.LayoutParams(carDp(168), carDp(168)).apply {
                marginEnd = carDp(22)
            }
        }
        speedGaugeView = SpeedRingView(context).apply {
            layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT)
        }
        val speedTextCol = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT)
        }
        bigSpeedText = TextView(context).apply {
            text = "0"
            textSize = 52f
            typeface = fontBold
            setTextColor(Color.parseColor("#E4E4E8"))
            gravity = Gravity.CENTER
            maxLines = 1
            includeFontPadding = false
        }
        bigUnitText = TextView(context).apply {
            text = "km/h"
            textSize = 16f
            typeface = fontSemiBold
            setTextColor(Color.parseColor("#A1A1A8"))
            gravity = Gravity.CENTER
            maxLines = 1
        }
        speedTextCol.addView(bigSpeedText)
        speedTextCol.addView(bigUnitText)
        speedBox.addView(speedGaugeView)
        speedBox.addView(speedTextCol)

        // Right: Now Playing + Glanceable Controls
        val infoCol = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }

        sourceLabelText = TextView(context).apply {
            text = "กำลังเล่นเสียงจาก YouTube"
            textSize = 16f
            typeface = fontSemiBold
            setTextColor(Color.parseColor("#B4B5BB"))
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = carDp(5)
            }
        }

        nowPlayingTitleText = TextView(context).apply {
            text = "YouTube"
            textSize = 22f
            typeface = fontBold
            setTextColor(Color.parseColor("#E4E4E8"))
            maxLines = 2
            ellipsize = TextUtils.TruncateAt.END
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = carDp(6)
            }
        }

        val btnScroll = HorizontalScrollView(context).apply {
            isHorizontalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_NEVER
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }
        val btnRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }

        playPauseBtn = makeCurtainButton(
            label = "เล่น / หยุด",
            bgHex = "#B4B5BB",
            fgHex = "#000000",
            strokeHex = "#E4E4E8"
        ) { onTogglePlayPause() }

        homeBtn = makeCurtainButton(
            label = "หน้าหลักรถ",
            bgHex = "#141417",
            fgHex = "#C9C9CF",
            strokeHex = "#3A3A41"
        ) { onGoCarHome() }.apply {
            (layoutParams as? LinearLayout.LayoutParams)?.marginEnd = 0
        }

        btnRow.addView(playPauseBtn)
        btnRow.addView(homeBtn)
        btnScroll.addView(btnRow)

        infoCol.addView(sourceLabelText)
        infoCol.addView(nowPlayingTitleText)
        infoCol.addView(btnScroll)

        centerRow.addView(speedBox)
        centerRow.addView(infoCol)

        contentWrapper.addView(safetyBannerText)
        contentWrapper.addView(centerRow)
        curtainScroll.addView(contentWrapper)
        addView(curtainScroll)
    }

    fun setBottomContentPadding(bottomPx: Int) {
        val target = (bottomPx + carDp(20)).coerceAtLeast(carDp(24))
        if (contentWrapper.paddingBottom != target) {
            contentWrapper.setPadding(carDp(24), carDp(18), carDp(24), target)
        }
    }

    fun bind(
        safetyState: DrivingSafetyState,
        sourceName: String,
        mediaTitle: String,
        isThai: Boolean
    ) {
        bigSpeedText.text = safetyState.speedKmh.toString()
        speedGaugeView.setSpeed(safetyState.speedKmh)

        val speedColor = when {
            safetyState.speedKmh >= 120 -> "#F87171"
            safetyState.speedKmh >= 90 -> "#B4B5BB"
            else -> "#E4E4E8"
        }
        bigSpeedText.setTextColor(Color.parseColor(speedColor))

        safetyBannerText.text = if (isThai) {
            "ขับรถอยู่ ปิดภาพไว้ก่อน จอดแล้วภาพจะกลับมา"
        } else {
            "Video is hidden while driving and returns when parked"
        }

        sourceLabelText.text = if (isThai) {
            "กำลังเล่นเสียงจาก $sourceName"
        } else {
            "Playing audio from $sourceName"
        }
        nowPlayingTitleText.text = mediaTitle.ifBlank { sourceName }
        playPauseBtn.text = playPauseBtn.iconLabel(
            R.drawable.ic_car_play_pause,
            if (isThai) "เล่น / หยุด" else "Play / Pause"
        )

    }

    private fun makeCurtainButton(
        label: String,
        bgHex: String,
        fgHex: String,
        strokeHex: String,
        onClick: () -> Unit
    ): Button {
        val h = carDp(56)
        return Button(context).apply {
            text = label
            isAllCaps = false
            textSize = 16f
            typeface = fontSemiBold
            setTextColor(Color.parseColor(fgHex))
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            minHeight = h
            minimumHeight = h
            setPadding(carDp(16), 0, carDp(16), 0)
            background = GradientDrawable().apply {
                setColor(Color.parseColor(bgHex))
                cornerRadius = h / 2f
                setStroke(carDp(1), Color.parseColor(strokeHex))
            }
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                h
            ).apply {
                marginEnd = carDp(10)
            }
            setOnClickListener { onClick() }
        }
    }

    /**
     * Minimal circular arc speedometer ring matching the dark obsidian cockpit palette.
     */
    private class SpeedRingView(context: Context) : View(context) {
        private var speedKmh: Int = 0
        private val density = context.resources.displayMetrics.density
        private val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 9f * density
            strokeCap = Paint.Cap.ROUND
            color = Color.parseColor("#1B1B1F")
        }
        private val arcPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 9f * density
            strokeCap = Paint.Cap.ROUND
            color = Color.parseColor("#B4B5BB")
        }
        private val arcRect = RectF()

        fun setSpeed(kmh: Int) {
            if (speedKmh != kmh) {
                speedKmh = kmh.coerceIn(0, 240)
                arcPaint.color = Color.parseColor(
                    when {
                        speedKmh >= 120 -> "#F87171"
                        speedKmh >= 90 -> "#B4B5BB"
                        else -> "#B4B5BB"
                    }
                )
                invalidate()
            }
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val pad = 10f * density
            val size = min(width, height).toFloat()
            val left = (width - size) / 2f + pad
            val top = (height - size) / 2f + pad
            arcRect.set(left, top, left + size - pad * 2f, top + size - pad * 2f)

            // 240-degree sweep starting from bottom-left (150 deg)
            canvas.drawArc(arcRect, 150f, 240f, false, trackPaint)
            val fraction = (speedKmh / 160f).coerceIn(0f, 1f)
            if (fraction > 0f) {
                canvas.drawArc(arcRect, 150f, 240f * fraction, false, arcPaint)
            }
        }
    }
}
