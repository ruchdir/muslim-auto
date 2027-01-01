package com.ruchdir.muslimauto.playback

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Outline
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.view.WindowManager
import android.view.accessibility.AccessibilityManager
import android.webkit.WebView
import android.widget.FrameLayout
import android.widget.ImageView
import com.ruchdir.muslimauto.R
import com.ruchdir.muslimauto.state.AppLanguage
import com.ruchdir.muslimauto.state.DashBridgeController
import com.ruchdir.muslimauto.ui.MainActivity
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * A small always-on-top video window for the phone browser, shown while the app is off screen.
 * Drag to move, pinch or drag the corner to resize, tap for controls. Needs the
 * "Display over other apps" permission. Main thread only.
 */
@SuppressLint("StaticFieldLeak") // Views are built from the application context and dropped on dismiss.
object FloatingPlayer {

    private const val PREFS = "muslimauto_floating_player"
    private const val CONTROLS_MS = 3000

    private var root: FrameLayout? = null
    private var shownWebView: WebView? = null
    private val handler = Handler(Looper.getMainLooper())

    val isShowing: Boolean get() = root != null

    fun canShow(context: Context): Boolean = Settings.canDrawOverlays(context)

    @SuppressLint("ClickableViewAccessibility")
    fun show(context: Context, webView: WebView): Boolean {
        if (isShowing || !canShow(context)) return false
        val app = context.applicationContext
        val windows = app.getSystemService(Context.WINDOW_SERVICE) as? WindowManager ?: return false
        val prefs = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val density = app.resources.displayMetrics.density
        fun dp(value: Int) = (value * density).roundToInt()
        fun screenW() = app.resources.displayMetrics.widthPixels
        fun screenH() = app.resources.displayMetrics.heightPixels

        val params = WindowManager.LayoutParams(
            0,
            0,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED or
                WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON,
            PixelFormat.TRANSLUCENT
        ).apply { gravity = Gravity.TOP or Gravity.START }

        /** Applies a width (16:9) and position, kept fully on screen. */
        fun place(width: Int, x: Int, y: Int) {
            val w = width.coerceIn(dp(180), screenW())
            val h = w * 9 / 16
            params.width = w
            params.height = h
            params.x = x.coerceIn(0, (screenW() - w).coerceAtLeast(0))
            params.y = y.coerceIn(0, (screenH() - h).coerceAtLeast(0))
        }
        val defaultWidth = (minOf(screenW(), screenH()) * 0.62f).roundToInt()
        place(
            prefs.getInt("w", defaultWidth),
            prefs.getInt("x", screenW() - defaultWidth - dp(12)),
            prefs.getInt("y", dp(96))
        )

        val frame = FrameLayout(app).apply {
            setBackgroundColor(Color.BLACK)
            clipToOutline = true
            outlineProvider = object : ViewOutlineProvider() {
                override fun getOutline(view: View, outline: Outline) {
                    outline.setRoundRect(0, 0, view.width, view.height, dp(14).toFloat())
                }
            }
        }
        fun update() {
            runCatching { windows.updateViewLayout(frame, params) }
        }
        fun remember() {
            prefs.edit().putInt("w", params.width).putInt("x", params.x).putInt("y", params.y).apply()
        }

        val thai = DashBridgeController.uiState.value.language == AppLanguage.TH
        fun label(th: String, en: String) = if (thai) th else en

        fun button(icon: Int, label: String, gravity: Int, size: Int, onClick: (() -> Unit)?) =
            ImageView(app).apply {
                setImageResource(icon)
                setColorFilter(Color.WHITE)
                contentDescription = label
                val pad = dp(size / 4)
                setPadding(pad, pad, pad, pad)
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(Color.parseColor("#B3000000"))
                }
                layoutParams = FrameLayout.LayoutParams(dp(size), dp(size), gravity).apply {
                    setMargins(dp(4), dp(4), dp(4), dp(4))
                }
                onClick?.let { action -> setOnClickListener { action() } }
            }

        val shield = FrameLayout(app)
        val playPause = button(R.drawable.ic_car_play_pause, label("เล่นหรือหยุด", "Play or pause"), Gravity.CENTER, 48) {
            BackgroundPlayback.toggle()
        }
        val close = button(R.drawable.ic_car_close, label("ปิดวิดีโอจอลอย", "Close the floating video"), Gravity.TOP or Gravity.END, 44) {
            BackgroundPlayback.pauseWeb(webView)
            dismiss()
        }
        val expand = button(R.drawable.ic_pip_expand, label("เปิด Muslim Auto", "Open Muslim Auto"), Gravity.TOP or Gravity.START, 44) {
            app.startActivity(
                Intent(app, MainActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            )
        }
        val resize = button(R.drawable.ic_pip_resize, label("ปรับขนาด", "Resize"), Gravity.BOTTOM or Gravity.END, 44, null)
        // A tap, or a double tap with TalkBack, switches between full width and the usual size.
        resize.setOnClickListener {
            place(if (params.width < screenW()) screenW() else defaultWidth, params.x, params.y)
            update()
            remember()
        }
        val controls = listOf(playPause, close, expand)
        controls.forEach {
            it.visibility = View.GONE
            shield.addView(it)
        }
        shield.addView(resize)

        val hideControls = Runnable { controls.forEach { it.visibility = View.GONE } }
        fun toggleControls() {
            handler.removeCallbacksAndMessages(null)
            val show = close.visibility != View.VISIBLE
            controls.forEach { it.visibility = if (show) View.VISIBLE else View.GONE }
            // Longer for whoever has asked Android for more time, such as with a screen reader.
            val timeout = app.getSystemService(AccessibilityManager::class.java)
                ?.getRecommendedTimeoutMillis(CONTROLS_MS, AccessibilityManager.FLAG_CONTENT_CONTROLS)
                ?: CONTROLS_MS
            if (show) handler.postDelayed(hideControls, timeout.toLong())
        }
        // Reached by touch through performClick below, and by TalkBack directly.
        shield.contentDescription = label("วิดีโอจอลอย แตะเพื่อแสดงปุ่ม", "Floating video, tap for controls")
        shield.setOnClickListener { toggleControls() }

        // Move and pinch on the body of the window.
        val slop = ViewConfiguration.get(app).scaledTouchSlop
        var downX = 0f
        var downY = 0f
        var startX = 0
        var startY = 0
        var startW = 0
        var moved = false
        var pinched = false
        val pinch = ScaleGestureDetector(app, object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
            override fun onScale(detector: ScaleGestureDetector): Boolean {
                val before = params.width
                val width = (before * detector.scaleFactor).roundToInt()
                place(width, params.x - (width - before) / 2, params.y - (width - before) * 9 / 32)
                update()
                return true
            }
        })
        shield.setOnTouchListener { view, event ->
            pinch.onTouchEvent(event)
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downX = event.rawX
                    downY = event.rawY
                    startX = params.x
                    startY = params.y
                    moved = false
                    pinched = false
                }
                MotionEvent.ACTION_POINTER_DOWN -> pinched = true
                MotionEvent.ACTION_MOVE -> if (!pinched) {
                    val dx = event.rawX - downX
                    val dy = event.rawY - downY
                    if (moved || abs(dx) > slop || abs(dy) > slop) {
                        moved = true
                        place(params.width, startX + dx.roundToInt(), startY + dy.roundToInt())
                        update()
                    }
                }
                MotionEvent.ACTION_UP -> if (moved || pinched) remember() else view.performClick()
            }
            true
        }
        resize.setOnTouchListener { view, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downX = event.rawX
                    startW = params.width
                    moved = false
                }
                MotionEvent.ACTION_MOVE -> if (moved || abs(event.rawX - downX) > slop) {
                    moved = true
                    place(startW + (event.rawX - downX).roundToInt(), params.x, params.y)
                    update()
                }
                MotionEvent.ACTION_UP -> if (moved) remember() else view.performClick()
            }
            true
        }

        (webView.parent as? ViewGroup)?.removeView(webView)
        frame.addView(
            webView,
            FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        )
        frame.addView(shield)
        if (runCatching { windows.addView(frame, params) }.isFailure) {
            frame.removeView(webView)
            return false
        }
        root = frame
        shownWebView = webView
        webView.evaluateJavascript(ENTER_VIDEO_ONLY, null)
        return true
    }

    /** Removes the window and hands the WebView back (detached), restoring the normal page. */
    fun dismiss() {
        val frame = root ?: return
        root = null
        handler.removeCallbacksAndMessages(null)
        shownWebView?.let {
            it.evaluateJavascript(EXIT_VIDEO_ONLY, null)
            frame.removeView(it)
        }
        shownWebView = null
        val windows = frame.context.getSystemService(Context.WINDOW_SERVICE) as? WindowManager
        runCatching { windows?.removeView(frame) }
    }

    /** Shows only the playing video, filling the window; re-applied as the site swaps videos. */
    private val ENTER_VIDEO_ONLY = """
        (function() {
          if (window.__ccPip) return;
          var A = 'data-muslimauto-pip';
          var style = document.createElement('style');
          style.id = 'muslimauto-pip-style';
          style.textContent = 'html,body{background:#000!important;overflow:hidden!important}' +
            'body *{visibility:hidden!important}' +
            '[' + A + ']{transform:none!important;filter:none!important;perspective:none!important;contain:none!important;will-change:auto!important;opacity:1!important}' +
            'video[' + A + ']{visibility:visible!important;position:fixed!important;left:0!important;top:0!important;width:100vw!important;height:100vh!important;max-width:none!important;max-height:none!important;margin:0!important;object-fit:contain!important;z-index:2147483647!important}';
          document.documentElement.appendChild(style);
          var mark = function() {
            var all = Array.prototype.slice.call(document.querySelectorAll('video'));
            var v = all.filter(function(m) { return !m.paused; })[0] || all[0];
            if (!v || v.hasAttribute(A)) return;
            document.querySelectorAll('[' + A + ']').forEach(function(e) { e.removeAttribute(A); });
            for (var e = v; e && e !== document.documentElement; e = e.parentElement) e.setAttribute(A, '');
          };
          mark();
          window.__ccPip = setInterval(mark, 1000);
        })();
    """.trimIndent()

    private val EXIT_VIDEO_ONLY = """
        (function() {
          clearInterval(window.__ccPip);
          window.__ccPip = null;
          var style = document.getElementById('muslimauto-pip-style');
          if (style) style.remove();
          document.querySelectorAll('[data-muslimauto-pip]').forEach(function(e) { e.removeAttribute('data-muslimauto-pip'); });
        })();
    """.trimIndent()
}
