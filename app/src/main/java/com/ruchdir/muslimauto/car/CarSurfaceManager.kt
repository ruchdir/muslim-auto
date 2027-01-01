package com.ruchdir.muslimauto.car

import android.annotation.SuppressLint
import android.app.Presentation
import android.content.Context
import android.graphics.Color
import android.graphics.Rect
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.text.Layout
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.TextUtils
import android.text.style.AlignmentSpan
import android.util.TypedValue
import android.view.Display
import android.view.Gravity
import android.view.InputDevice
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.BaseAdapter
import android.widget.Button
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.TextView
import androidx.car.app.CarContext
import androidx.car.app.SurfaceCallback
import androidx.car.app.SurfaceContainer
import androidx.core.content.ContextCompat
import androidx.core.content.res.ResourcesCompat
import com.ruchdir.muslimauto.R
import com.ruchdir.muslimauto.home.AmbientDashboardRepository
import com.ruchdir.muslimauto.home.AmbientDashboardState
import com.ruchdir.muslimauto.home.AyahQuery
import com.ruchdir.muslimauto.home.DailyQuranAyah
import com.ruchdir.muslimauto.home.DuaRepository
import com.ruchdir.muslimauto.home.FavoritesPlayer
import com.ruchdir.muslimauto.home.HeadingSource
import com.ruchdir.muslimauto.home.LocationSourceKind
import com.ruchdir.muslimauto.home.NearbyPlaceCategory
import com.ruchdir.muslimauto.home.NearbyPlacesRepository
import com.ruchdir.muslimauto.home.NearbyPlacesUiState
import com.ruchdir.muslimauto.home.PrayerKey
import com.ruchdir.muslimauto.home.QiblaHeadingState
import com.ruchdir.muslimauto.home.QiblaHeadingTracker
import com.ruchdir.muslimauto.home.QuranKaraokeData
import com.ruchdir.muslimauto.home.QuranKaraokeSyncRepository
import com.ruchdir.muslimauto.home.QuranRepository
import com.ruchdir.muslimauto.home.QuranSurahInfo
import com.ruchdir.muslimauto.home.QuranSurahRepository
import com.ruchdir.muslimauto.home.QuranSurahUiState
import com.ruchdir.muslimauto.home.QuranUiState
import com.ruchdir.muslimauto.home.TafsirRepository
import com.ruchdir.muslimauto.playback.BackgroundPlayback
import com.ruchdir.muslimauto.state.AppLanguage
import com.ruchdir.muslimauto.state.BrowserWebViewConfig
import com.ruchdir.muslimauto.state.CarAppearance
import com.ruchdir.muslimauto.state.CarAppearanceState
import com.ruchdir.muslimauto.state.DashBridgeController
import com.ruchdir.muslimauto.state.DashBridgeUiState
import com.ruchdir.muslimauto.state.DashMode
import com.ruchdir.muslimauto.state.PhoneTab
import com.ruchdir.muslimauto.state.stringsFor
import com.ruchdir.muslimauto.ui.QiblaCompassView
import androidx.core.view.isVisible
import java.time.LocalTime
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Manages the Android Auto drawing [Surface], creating a dedicated [VirtualDisplay] and
 * [Presentation] window that hosts the car home screen and the YouTube [WebView], plus
 * SurfaceCallback touch translation.
 */
class CarSurfaceManager(
    private val carContext: Context
) : SurfaceCallback {

    private val mainHandler = Handler(Looper.getMainLooper())
    private val displayManager =
        carContext.getSystemService(Context.DISPLAY_SERVICE) as DisplayManager

    private var virtualDisplay: VirtualDisplay? = null
    private var presentation: DashCarPresentation? = null

    private var surfaceWidth = 0
    private var surfaceHeight = 0
    private var visibleArea: Rect = Rect()

    internal fun createPresentationForLayoutTest(
        surfaceW: Int,
        surfaceH: Int,
        visible: Rect
    ): DashCarPresentation {
        surfaceWidth = surfaceW
        surfaceHeight = surfaceH
        visibleArea = Rect(visible)
        val display = displayManager.getDisplay(Display.DEFAULT_DISPLAY)
            ?: displayManager.displays.first()
        return DashCarPresentation(carContext, display).also { pres ->
            presentation = pres
        }
    }

    // Touch synthesis state for Browser Mode
    private var lastTouchX = 0f
    private var lastTouchY = 0f
    private var isBrowserScrolling = false
    private var browserScrollDownTime = 0L
    private var browserEventTime = 0L
    private var browserScrollX = 0f
    private var browserScrollY = 0f

    private val finishBrowserScrollRunnable = Runnable { endBrowserScroll() }

    override fun onSurfaceAvailable(surfaceContainer: SurfaceContainer) {
        val surface = surfaceContainer.surface ?: return
        val width = surfaceContainer.width
        val height = surfaceContainer.height
        val dpi = surfaceContainer.dpi.coerceAtLeast(120)
        if (width <= 0 || height <= 0) return

        onMain {
            teardownPresentationLocked()

            surfaceWidth = width
            surfaceHeight = height
            if (!rectFits(visibleArea, width, height)) {
                visibleArea = Rect(0, 0, width, height)
            }
            lastTouchX = visibleArea.exactCenterX()
            lastTouchY = visibleArea.exactCenterY()

            val vd = runCatching {
                displayManager.createVirtualDisplay(
                    "DashBridgeCarDisplay",
                    width,
                    height,
                    dpi,
                    surface,
                    DisplayManager.VIRTUAL_DISPLAY_FLAG_PRESENTATION or
                        DisplayManager.VIRTUAL_DISPLAY_FLAG_OWN_CONTENT_ONLY
                )
            }.getOrNull() ?: return@onMain
            virtualDisplay = vd

            val displayContext = carContext.applicationContext.createDisplayContext(vd.display)
            val createdPresentation = runCatching {
                DashCarPresentation(displayContext, vd.display).apply {
                    show()
                    applyVisibleArea(visibleArea)
                    applyMode(DashBridgeController.uiState.value.mode)
                }
            }.getOrNull()
            if (createdPresentation == null) {
                teardownPresentationLocked()
                return@onMain
            }
            presentation = createdPresentation

            DashBridgeController.setCarSurfaceState(
                connected = true,
                width = width,
                height = height
            )
        }
    }

    override fun onVisibleAreaChanged(visibleArea: Rect) {
        onMain {
            if (surfaceWidth > 0 &&
                surfaceHeight > 0 &&
                !rectFits(visibleArea, surfaceWidth, surfaceHeight)
            ) {
                return@onMain
            }
            this.visibleArea = Rect(visibleArea)
            presentation?.applyVisibleArea(this.visibleArea)
        }
    }

    override fun onStableAreaChanged(stableArea: Rect) {
        // Keep using visibleArea for interactive bounds; stableArea intentionally ignored
        // so the browser uses full available viewport when ActionStrip auto-hides.
    }

    override fun onSurfaceDestroyed(surfaceContainer: SurfaceContainer) {
        onMain {
            teardownPresentationLocked()
            surfaceWidth = 0
            surfaceHeight = 0
            visibleArea = Rect()
            DashBridgeController.setCarSurfaceState(connected = false)
        }
    }

    override fun onClick(x: Float, y: Float) {
        onMain {
            lastTouchX = x
            lastTouchY = y
            dispatchBrowserTap(x, y)
        }
    }

    override fun onScroll(distanceX: Float, distanceY: Float) {
        onMain {
            val pres = presentation
            if (pres?.isListOverlayOpen() == true) {
                dispatchBrowserScrollStep(distanceX, distanceY)
                return@onMain
            }
            if (pres?.isDrivingCurtainVisible() == true ||
                pres?.isVoiceOverlayVisible() == true ||
                pres?.isSurahKaraokeOpen() == true
            ) {
                endBrowserScroll()
                return@onMain
            }

            when (DashBridgeController.uiState.value.mode) {
                DashMode.HOME -> {
                    endBrowserScroll()
                    pres?.scrollHomeBy(distanceX.toInt(), distanceY.toInt())
                }
                DashMode.BROWSER -> dispatchBrowserScrollStep(distanceX, distanceY)
            }
        }
    }

    override fun onFling(velocityX: Float, velocityY: Float) {
        onMain {
            val pres = presentation
            if (pres?.isListOverlayOpen() == true ||
                pres?.isDrivingCurtainVisible() == true ||
                pres?.isVoiceOverlayVisible() == true ||
                pres?.isSurahKaraokeOpen() == true
            ) {
                endBrowserScroll()
                return@onMain
            }

            when (DashBridgeController.uiState.value.mode) {
                DashMode.HOME -> {
                    endBrowserScroll()
                    pres?.flingHome((-velocityY * 0.45f).toInt())
                }
                DashMode.BROWSER -> {
                    endBrowserScroll()
                    pres?.flingWebView((-velocityX * 0.35f).toInt(), (-velocityY * 0.35f).toInt())
                }
            }
        }
    }

    override fun onScale(focusX: Float, focusY: Float, scaleFactor: Float) {
        onMain {
            val pres = presentation
            if (pres?.isNearbyMapOpen() == true) {
                dispatchBrowserPinch(focusX, focusY, scaleFactor)
                return@onMain
            }
            if (pres?.isDrivingCurtainVisible() == true ||
                pres?.isVoiceOverlayVisible() == true ||
                pres?.isSurahKaraokeOpen() == true
            ) {
                return@onMain
            }
            if (DashBridgeController.uiState.value.mode == DashMode.BROWSER) {
                dispatchBrowserPinch(focusX, focusY, scaleFactor)
            }
        }
    }

    fun onModeUpdated(mode: DashMode) {
        onMain {
            endBrowserScroll()
            presentation?.applyMode(mode)
        }
    }

    fun release() {
        onMain {
            teardownPresentationLocked()
            surfaceWidth = 0
            surfaceHeight = 0
            visibleArea = Rect()
            DashBridgeController.setCarSurfaceState(connected = false)
        }
    }

    /**
     * SurfaceCallback arrives on the main thread. Running inline keeps VirtualDisplay teardown
     * ahead of the host releasing the car Surface; off-main callers are bounced back here.
     */
    private fun onMain(block: () -> Unit) {
        if (Looper.myLooper() == mainHandler.looper) {
            block()
        } else {
            mainHandler.post(block)
        }
    }

    private fun rectFits(rect: Rect, width: Int, height: Int): Boolean {
        return !rect.isEmpty &&
            rect.left >= 0 &&
            rect.top >= 0 &&
            rect.right <= width &&
            rect.bottom <= height &&
            rect.width() > 1 &&
            rect.height() > 1
    }

    private fun teardownPresentationLocked() {
        mainHandler.removeCallbacks(finishBrowserScrollRunnable)
        isBrowserScrolling = false

        val currentPresentation = presentation
        presentation = null
        runCatching { currentPresentation?.dismiss() }

        val currentDisplay = virtualDisplay
        virtualDisplay = null
        runCatching { currentDisplay?.setSurface(null) }
        runCatching { currentDisplay?.release() }
    }

    // region Browser MotionEvent Translation

    private fun dispatchBrowserTap(x: Float, y: Float) {
        val pres = presentation ?: return
        endBrowserScroll()

        val downTime = SystemClock.uptimeMillis()
        val down = createTouchMotionEvent(
            downTime = downTime,
            eventTime = downTime,
            action = MotionEvent.ACTION_DOWN,
            x = x,
            y = y
        )
        val up = createTouchMotionEvent(
            downTime = downTime,
            eventTime = downTime + 24L,
            action = MotionEvent.ACTION_UP,
            x = x,
            y = y
        )
        pres.dispatchTouchEvent(down)
        pres.dispatchTouchEvent(up)
        down.recycle()
        up.recycle()
    }

    private fun dispatchBrowserScrollStep(distanceX: Float, distanceY: Float) {
        val pres = presentation ?: return
        if (!distanceX.isFinite() || !distanceY.isFinite()) return
        val bounds = activeBounds()
        if (bounds.width() <= 2 || bounds.height() <= 2) return

        var remainX = -distanceX
        var remainY = -distanceY
        if (remainX == 0f && remainY == 0f) {
            if (isBrowserScrolling) {
                mainHandler.removeCallbacks(finishBrowserScrollRunnable)
                mainHandler.postDelayed(finishBrowserScrollRunnable, SCROLL_IDLE_TIMEOUT_MS)
            }
            return
        }

        val minX = bounds.left + 1f
        val maxX = (bounds.right - 1).coerceAtLeast(bounds.left + 1).toFloat()
        val minY = bounds.top + 1f
        val maxY = (bounds.bottom - 1).coerceAtLeast(bounds.top + 1).toFloat()
        val spanX = (maxX - minX).coerceAtLeast(1f)
        val spanY = (maxY - minY).coerceAtLeast(1f)
        val marginX = (spanX * 0.18f).coerceAtMost(spanX / 2f)
        val marginY = (spanY * 0.18f).coerceAtMost(spanY / 2f)
        val safeMinX = minX + marginX
        val safeMaxX = maxX - marginX
        val safeMinY = minY + marginY
        val safeMaxY = maxY - marginY

        var preferCenter = false
        var guard = 0
        while (guard++ < 6 && (remainX != 0f || remainY != 0f)) {
            if (!isBrowserScrolling) {
                val insideSafe = !preferCenter &&
                    lastTouchX in safeMinX..safeMaxX &&
                    lastTouchY in safeMinY..safeMaxY
                preferCenter = false
                val startX = if (insideSafe) {
                    lastTouchX
                } else {
                    bounds.exactCenterX().coerceIn(safeMinX, safeMaxX)
                }
                val startY = if (insideSafe) {
                    lastTouchY
                } else {
                    bounds.exactCenterY().coerceIn(safeMinY, safeMaxY)
                }
                beginBrowserScroll(pres, startX, startY)
            }

            val proposedX = browserScrollX + remainX
            val proposedY = browserScrollY + remainY
            val nextX = proposedX.coerceIn(safeMinX, safeMaxX)
            val nextY = proposedY.coerceIn(safeMinY, safeMaxY)
            val stepX = nextX - browserScrollX
            val stepY = nextY - browserScrollY
            if (stepX != 0f || stepY != 0f) {
                browserScrollX = nextX
                browserScrollY = nextY
                dispatchBrowserMotion(pres, MotionEvent.ACTION_MOVE, browserScrollX, browserScrollY)
                remainX -= stepX
                remainY -= stepY
            }
            if (remainX == 0f && remainY == 0f) break
            if (stepX == 0f && stepY == 0f) {
                dispatchBrowserMotion(pres, MotionEvent.ACTION_CANCEL, browserScrollX, browserScrollY)
                isBrowserScrolling = false
                break
            }

            // Pointer reached the edge. Cancel so the lift is not a click. The next
            // loop presses again at the center and applies whatever delta is left.
            dispatchBrowserMotion(pres, MotionEvent.ACTION_CANCEL, browserScrollX, browserScrollY)
            isBrowserScrolling = false
            preferCenter = true
        }
        if (remainX != 0f || remainY != 0f) {
            if (DashBridgeController.uiState.value.mode == DashMode.BROWSER) {
                pres.scrollWebViewBy((-remainX).toInt(), (-remainY).toInt())
            }
        }

        lastTouchX = browserScrollX
        lastTouchY = browserScrollY
        mainHandler.removeCallbacks(finishBrowserScrollRunnable)
        mainHandler.postDelayed(finishBrowserScrollRunnable, SCROLL_IDLE_TIMEOUT_MS)
    }

    private fun beginBrowserScroll(pres: DashCarPresentation, x: Float, y: Float) {
        isBrowserScrolling = true
        browserScrollX = x
        browserScrollY = y
        dispatchBrowserMotion(pres, MotionEvent.ACTION_DOWN, x, y)
    }

    private fun dispatchBrowserMotion(
        pres: DashCarPresentation,
        action: Int,
        x: Float,
        y: Float
    ) {
        val eventTime = SystemClock.uptimeMillis().coerceAtLeast(browserEventTime + 1L)
        browserEventTime = eventTime
        if (action == MotionEvent.ACTION_DOWN) {
            browserScrollDownTime = eventTime
        }
        val event = createTouchMotionEvent(
            downTime = browserScrollDownTime,
            eventTime = eventTime,
            action = action,
            x = x,
            y = y
        )
        pres.dispatchTouchEvent(event)
        event.recycle()
    }

    private fun endBrowserScroll() {
        mainHandler.removeCallbacks(finishBrowserScrollRunnable)
        if (!isBrowserScrolling) return
        isBrowserScrolling = false

        val pres = presentation ?: return
        dispatchBrowserMotion(pres, MotionEvent.ACTION_UP, browserScrollX, browserScrollY)
    }

    private fun dispatchBrowserPinch(focusX: Float, focusY: Float, scaleFactor: Float) {
        val pres = presentation ?: return
        if (scaleFactor <= 0f || scaleFactor == 1f) return
        endBrowserScroll()

        val downTime = SystemClock.uptimeMillis()
        val initialHalfSpan = 100f
        val targetHalfSpan = (initialHalfSpan * scaleFactor).coerceIn(24f, 400f)

        val props = arrayOf(
            MotionEvent.PointerProperties().apply {
                id = 0
                toolType = MotionEvent.TOOL_TYPE_FINGER
            },
            MotionEvent.PointerProperties().apply {
                id = 1
                toolType = MotionEvent.TOOL_TYPE_FINGER
            }
        )

        fun coordsAt(halfSpan: Float): Array<MotionEvent.PointerCoords> {
            return arrayOf(
                MotionEvent.PointerCoords().apply {
                    x = (focusX - halfSpan).coerceAtLeast(1f)
                    y = focusY
                    pressure = 1f
                    size = 1f
                },
                MotionEvent.PointerCoords().apply {
                    x = (focusX + halfSpan).coerceAtMost((surfaceWidth - 1).coerceAtLeast(2).toFloat())
                    y = focusY
                    pressure = 1f
                    size = 1f
                }
            )
        }

        val initialCoords = coordsAt(initialHalfSpan)
        val scaledCoords = coordsAt(targetHalfSpan)

        val down = MotionEvent.obtain(
            downTime, downTime, MotionEvent.ACTION_DOWN,
            1, arrayOf(props[0]), arrayOf(initialCoords[0]),
            0, 0, 1f, 1f, 0, 0, InputDevice.SOURCE_TOUCHSCREEN, 0
        )
        val pointerDown = MotionEvent.obtain(
            downTime, downTime + 10L,
            MotionEvent.ACTION_POINTER_DOWN or (1 shl MotionEvent.ACTION_POINTER_INDEX_SHIFT),
            2, props, initialCoords,
            0, 0, 1f, 1f, 0, 0, InputDevice.SOURCE_TOUCHSCREEN, 0
        )
        val move = MotionEvent.obtain(
            downTime, downTime + 25L, MotionEvent.ACTION_MOVE,
            2, props, scaledCoords,
            0, 0, 1f, 1f, 0, 0, InputDevice.SOURCE_TOUCHSCREEN, 0
        )
        val pointerUp = MotionEvent.obtain(
            downTime, downTime + 40L,
            MotionEvent.ACTION_POINTER_UP or (1 shl MotionEvent.ACTION_POINTER_INDEX_SHIFT),
            2, props, scaledCoords,
            0, 0, 1f, 1f, 0, 0, InputDevice.SOURCE_TOUCHSCREEN, 0
        )
        val up = MotionEvent.obtain(
            downTime, downTime + 50L, MotionEvent.ACTION_UP,
            1, arrayOf(props[0]), arrayOf(scaledCoords[0]),
            0, 0, 1f, 1f, 0, 0, InputDevice.SOURCE_TOUCHSCREEN, 0
        )

        listOf(down, pointerDown, move, pointerUp, up).forEach { event ->
            pres.dispatchTouchEvent(event)
            event.recycle()
        }
    }

    private fun createTouchMotionEvent(
        downTime: Long,
        eventTime: Long,
        action: Int,
        x: Float,
        y: Float
    ): MotionEvent {
        // Named as a finger: web pages read an unnamed pointer as neither touch nor mouse.
        val finger = MotionEvent.PointerProperties().apply {
            id = 0
            toolType = MotionEvent.TOOL_TYPE_FINGER
        }
        val point = MotionEvent.PointerCoords().apply {
            this.x = x
            this.y = y
            pressure = 1f
            size = 1f
        }
        return MotionEvent.obtain(
            downTime, eventTime, action, 1, arrayOf(finger), arrayOf(point),
            0, 0, 1f, 1f, 0, 0, InputDevice.SOURCE_TOUCHSCREEN, 0
        )
    }

    // endregion

    private fun activeBounds(): Rect {
        return if (!visibleArea.isEmpty) {
            visibleArea
        } else {
            Rect(0, 0, surfaceWidth.coerceAtLeast(1), surfaceHeight.coerceAtLeast(1))
        }
    }

    // endregion

    /**
     * Presentation hosted on the car's VirtualDisplay. Holds the Home views and the YouTube
     * WebView, so switching between them never rebinds BufferQueue producers on Android Auto's
     * Surface.
     */
    internal inner class DashCarPresentation(
        outerContext: Context,
        display: Display
    ) : Presentation(outerContext, display) {

        private var scope: CoroutineScope? = null

        private lateinit var rootContainer: FrameLayout
        private var lastSurahUi = QuranSurahUiState()
        /** The side menu on the web page; Home has its own inside its layout. */
        private lateinit var appRail: CarSideRailView
        private var railHiddenByVoice = false
        private lateinit var carKeyboard: CarKeyboardView
        private lateinit var carVoiceOverlay: CarVoiceOverlayView
        private lateinit var carSurahKaraokeOverlay: CarSurahKaraokeOverlayView
        private lateinit var carSpeedBadge: CarSpeedometerBadgeView
        private lateinit var carDrivingCurtain: CarDrivingAudioCurtainView
        private lateinit var carPrayerAlertBanner: LinearLayout
        private lateinit var carPrayerAlertPill: TextView
        private lateinit var carPrayerAlertTitle: TextView
        private lateinit var carPrayerAlertSub: TextView
        private lateinit var carPrayerAlertDismissBtn: Button
        private lateinit var carNearbyOverlay: CarNearbyPlacesOverlayView
        private lateinit var carNightDimmerOverlay: View
        private var nearbyOverlayOpen: Boolean = false
        private var drivingCurtainVisible: Boolean = false
        private var voiceOverlayVisible: Boolean = false
        private var isCarSurahKaraokeOpen: Boolean = false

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
        private val fontAmiriRegular by lazy {
            ResourcesCompat.getFont(context, R.font.amiri_quran_regular) ?: Typeface.DEFAULT
        }

        private lateinit var homeContainer: FrameLayout
        private lateinit var homeQuranFullscreenOverlay: FrameLayout
        private lateinit var homeQuranFullHeaderTitle: TextView
        private lateinit var homeQuranFullHeartBtn: ImageButton
        private lateinit var homeQuranFullBookmarksToggleBtn: Button
        private lateinit var homeQuranSearchBtn: Button
        private lateinit var homeQuranFavoritesBtn: Button
        private lateinit var homeQuranAyahSubtitle: TextView
        private var downloadAllArmed = false
        private var shownSurahControls: SurahControls? = null
        private var shownQuranCard: List<Any>? = null
        private var shownClock: List<Any>? = null
        private var shownRecents: List<Any>? = null
        private var carFavoriteAyahs: List<DailyQuranAyah>? = null
        private lateinit var duaBar: CarTransportBar
        private lateinit var homeDuaHeader: LinearLayout
        private lateinit var homeDuaTitle: TextView
        private lateinit var homeDuaRowTitle: TextView
        private lateinit var homeDuaButtons: Map<String, Button>
        private lateinit var homeQuranBookmarksBar: HorizontalScrollView
        private lateinit var homeQuranBookmarksRow: LinearLayout
        private var isCarQuranBookmarksOpen = false
        private val pageStack = CarPageStack { DashBridgeController.uiState.value.mode }
        private lateinit var homeQuranFullScroll: ScrollView
        private lateinit var homeQuranFullArabicText: TextView
        private lateinit var homeQuranFullTranslationText: TextView
        private lateinit var homeQuranFullWordsTitleText: TextView
        private lateinit var homeQuranFullWordsContainer: LinearLayout
        private lateinit var homeQuranFullTafsirTitleText: TextView
        private lateinit var homeQuranFullTafsirText: TextView
        private lateinit var homeCarTafsirRetryBtn: Button
        private var isCarQuranFullscreen = false
        private var isCarQuranSurahTab = false
        private var isCarSurahOfflineOnly = false
        private lateinit var homeQuranFullAyahTabBtn: Button
        private lateinit var homeQuranFullSurahTabBtn: Button
        private lateinit var homeQuranFullAyahBottomBar: CarTransportBar
        private lateinit var homeQuranFullAyahBody: LinearLayout
        private lateinit var homeQuranFullSurahBody: LinearLayout
        private lateinit var homeCarReciterBtn: Button
        private lateinit var homeCarSurahFilterBtn: Button
        private lateinit var homeCarDownloadAllBtn: Button
        private lateinit var homeCarSurahListView: ListView
        private var carRecentsBox: LinearLayout? = null
        private var carRecentsTitle: TextView? = null
        private val carRecentKeys = mutableListOf<TextView>()
        private var carSurahAdapter: CarSurahAdapter? = null
        private lateinit var homeQiblaOverlay: FrameLayout
        private lateinit var homeQiblaCompassView: QiblaCompassView
        private lateinit var homeQiblaTitleText: TextView
        private lateinit var homeQiblaGuidanceText: TextView
        private lateinit var homeQiblaMetaText: TextView
        private lateinit var homeQiblaHintText: TextView
        private lateinit var homeQiblaAutoBtn: Button
        private var isCarQiblaOpen = false
        private lateinit var homeRoot: LinearLayout
        private lateinit var homeStage: FrameLayout
        private lateinit var homeRail: CarSideRailView
        private lateinit var carHome: CarHomeView
        private lateinit var carPrayer: CarPrayerTimesView
        private lateinit var carSurahMiniBar: CarQuranPlayerBar
        private lateinit var homeDuaOverlay: FrameLayout
        private lateinit var carTafsir: CarTafsirView
        private lateinit var carFavorites: CarFavoritesView
        private var isCarFavoritesOpen = false
        private var carRecentsScroll: HorizontalScrollView? = null
        private var isCarPrayerOpen = false
        private var isCarDuaOpen = false
        private var isCarTafsirOpen = false
        private var dailyAyahLabel = ""
        private var homeAmbient = AmbientDashboardRepository.state.value
        private var lastKahfWindow = false
        private var carLayoutCompact = false
        private val carUiPrefs = context.getSharedPreferences(CAR_UI_PREFS, Context.MODE_PRIVATE)
        private var carRailOnLeft = carUiPrefs.getBoolean(KEY_RAIL_ON_LEFT, false)
        private lateinit var homeDuaTabsRow: CarChoiceRow
        private lateinit var homeDuaReader: CarDuaReaderView
        private var selectedDuaId: String = run {
            val now = LocalTime.now()
            DuaRepository.recommendedDuaId(
                hourOfDay = now.hour,
                minuteOfHour = now.minute,
                weatherCode = AmbientDashboardRepository.state.value.weatherCode
            )
        }
        private var lastRenderedLanguage: AppLanguage? = null

        private lateinit var browserContainer: FrameLayout
        private lateinit var webView: WebView
        private lateinit var fullscreenContainer: FrameLayout
        private lateinit var progressBar: ProgressBar



        private var customView: View? = null
        private var customViewCallback: WebChromeClient.CustomViewCallback? = null
        private var lastVisibleRect = Rect()

        @SuppressLint("SetJavaScriptEnabled")
        override fun onCreate(savedInstanceState: Bundle?) {
            super.onCreate(savedInstanceState)
            window?.addFlags(WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED)

            rootContainer = FrameLayout(context).apply {
                setBackgroundColor(Color.parseColor("#000000"))
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
                addOnLayoutChangeListener { _, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom ->
                    // Only a new size moves anything; other passes are views redrawing themselves.
                    if (right - left != oldRight - oldLeft || bottom - top != oldBottom - oldTop) {
                        updateBottomBarLayout()
                    }
                }
            }

            buildHomeUi()
            buildBrowserUi()
            buildAppRail()

            carDrivingCurtain = CarDrivingAudioCurtainView(
                context = context,
                onTogglePlayPause = { runOnVideo("if(m.paused)m.play();else m.pause();") },
                onGoCarHome = { DashBridgeController.setMode(DashMode.HOME) }
            ).apply {
                visibility = View.GONE
            }

            carSpeedBadge = CarSpeedometerBadgeView(context).apply {
                layoutParams = FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.WRAP_CONTENT,
                    FrameLayout.LayoutParams.WRAP_CONTENT,
                    Gravity.TOP or Gravity.END
                ).apply {
                    setMargins(0, dp(12), dp(14), 0)
                }
                visibility = View.GONE
            }

            carKeyboard = CarKeyboardView(
                context,
                CarVoiceCommandManager.keyboardDictation(context)
            ).apply {
                layoutParams = FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.WRAP_CONTENT,
                    Gravity.BOTTOM
                )
            }

            carSurahKaraokeOverlay = CarSurahKaraokeOverlayView(
                context = context,
                onPrevAyah = { seekCarKaraokeAyahStep(-1) },
                onTogglePauseResume = { QuranSurahRepository.togglePauseResume(context.applicationContext) },
                onNextAyah = { seekCarKaraokeAyahStep(1) },
                onOpenTafsir = { surah, ayah -> openCarTafsir(surah, ayah) }
            ).apply {
                visibility = View.GONE
            }

            carVoiceOverlay = CarVoiceOverlayView(
                context = context,
                onCancel = { CarVoiceCommandManager.cancelListening() },
                onRetry = { CarVoiceCommandManager.startListening(context.applicationContext) }
            ).apply {
                visibility = View.GONE
            }

            carPrayerAlertBanner = buildPrayerAlertBanner()

            carNearbyOverlay = CarNearbyPlacesOverlayView(
                context = context,
                onSelectCategory = { cat -> openNearbyOverlay(cat) },
                onRefresh = { openNearbyOverlay(NearbyPlacesRepository.state.value.activeCategory, forceRefresh = true) },
                onQuickMapSearch = { cat ->
                    val cc = carContext as? CarContext
                    val isThai = DashBridgeController.uiState.value.language == AppLanguage.TH
                    if (cc != null) {
                        NearbyPlacesRepository.navigateQuickSearchOnCar(cc, cat, isThai)
                    } else {
                        NearbyPlacesRepository.launchPhoneQuickSearch(context.applicationContext, cat, isThai)
                    }
                    setNearbyOverlayVisible(false)
                },
                onNavigatePlace = { place ->
                    val cc = carContext as? CarContext
                    if (cc != null) {
                        NearbyPlacesRepository.navigateOnCar(cc, place)
                    } else {
                        NearbyPlacesRepository.launchPhoneNavigation(context.applicationContext, place)
                    }
                    setNearbyOverlayVisible(false)
                }
            ).apply {
                visibility = View.GONE
            }

            carNightDimmerOverlay = View(context).apply {
                setBackgroundColor(Color.parseColor("#000000"))
                alpha = 0f
                isClickable = false
                isFocusable = false
                importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
                visibility = View.GONE
                layoutParams = FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT
                )
            }

            rootContainer.addView(homeContainer)
            rootContainer.addView(browserContainer)
            rootContainer.addView(carDrivingCurtain)
            rootContainer.addView(carSpeedBadge)
            rootContainer.addView(appRail)
            rootContainer.addView(carNearbyOverlay)
            carSurahMiniBar = buildSurahMiniBar()
            rootContainer.addView(carSurahMiniBar)
            rootContainer.addView(carKeyboard)
            rootContainer.addView(carSurahKaraokeOverlay)
            rootContainer.addView(carVoiceOverlay)
            rootContainer.addView(carPrayerAlertBanner)
            rootContainer.addView(carNightDimmerOverlay)
            buildPages()
            setContentView(rootContainer)
        }

        override fun onStart() {
            super.onStart()
            val uiScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
            scope = uiScope
            DrivingSafetyManager.startTracking(context.applicationContext)
            CarVoiceCommandManager.onCarConnectionChanged(context.applicationContext, true)
            uiScope.launch { CarAppearance.state.collect { applyCarAppearance(it) } }
            if (AmbientDashboardRepository.state.value.lastUpdatedMs == 0L) {
                uiScope.launch {
                    val isThai = DashBridgeController.uiState.value.language == AppLanguage.TH
                    AmbientDashboardRepository.refresh(context.applicationContext, isThai)
                }
            }
            // Read the Tafsir text off the main thread, before a page first asks for it.
            uiScope.launch(Dispatchers.IO) { runCatching { TafsirRepository.load(context.applicationContext) } }
            uiScope.launch {
                QuranSurahRepository.initialize(context.applicationContext)
                QuranRepository.ensureDailyAyah(context.applicationContext)
            }

            uiScope.launch {
                while (isActive) {
                    updateHomeClockAndCountdown()
                    delay(1000L)
                }
            }

            uiScope.launch {
                AmbientDashboardRepository.state.collect { ambient ->
                    updateHomeTelemetryUi(ambient)
                    // The car's dot on the map follows the position.
                    if (nearbyOverlayOpen && ::carNearbyOverlay.isInitialized) {
                        carNearbyOverlay.moveCar(ambient.latitude, ambient.longitude)
                    }
                }
            }
            uiScope.launch {
                QuranRepository.state.collect { quranState ->
                    updateHomeQuranCard(quranState)
                }
            }
            uiScope.launch {
                QuranSurahRepository.state.collect { surahState ->
                    updateHomeSurahUi(surahState)
                }
            }
            uiScope.launch {
                QiblaHeadingTracker.state.collect { headingState ->
                    updateHomeQiblaOverlay(headingState, AmbientDashboardRepository.state.value)
                }
            }
            uiScope.launch {
                TafsirRepository.state.collect {
                    if (isCarTafsirOpen) carTafsir.render(it)
                }
            }
            uiScope.launch {
                FavoritesPlayer.state.collect { bindCarFavorites() }
            }
            uiScope.launch {
                QuranRepository.state.map { it.bookmarks }.distinctUntilChanged().collect {
                    carFavoriteAyahs = null
                    bindCarFavorites()
                }
            }
            uiScope.launch {
                DuaRepository.playingDuaId.collect {
                    updateHomeDuaCard()
                }
            }
            uiScope.launch {
                DrivingSafetyManager.state.collect {
                    updateDrivingSafetyUi()
                }
            }
            uiScope.launch {
                CarAutomationManager.activePrayerAlert.collect { alert ->
                    bindPrayerAlertBanner(alert)
                }
            }
            uiScope.launch {
                NightDimmerManager.state.collect {
                    updateNightDimmerOverlay()
                }
            }
            uiScope.launch {
                NearbyPlacesRepository.state.collect { nearbyState ->
                    if (::carNearbyOverlay.isInitialized && nearbyOverlayOpen) {
                        carNearbyOverlay.bind(
                            nearbyState,
                            DashBridgeController.uiState.value.language == AppLanguage.TH
                        )
                    }
                }
            }
            uiScope.launch {
                CarVoiceCommandManager.state.distinctUntilChangedBy { it.copy(rmsLevel = 0f) }.collect { voiceState ->
                    voiceOverlayVisible = voiceState.isVisible
                    if (::carVoiceOverlay.isInitialized) {
                        carVoiceOverlay.visibility = if (voiceState.isVisible) View.VISIBLE else View.GONE
                        if (voiceState.isVisible) {
                            carVoiceOverlay.bind(
                                voiceState,
                                DashBridgeController.uiState.value.language == AppLanguage.TH
                            )
                        }
                    }
                    renderRails()
                }
            }
            uiScope.launch {
                CarVoiceCommandManager.state.map { it.rmsLevel }.distinctUntilChanged().collect { level ->
                    if (voiceOverlayVisible && ::carVoiceOverlay.isInitialized) carVoiceOverlay.setLevel(level)
                }
            }
            uiScope.launch {
                CarVoiceCommandManager.wakeState.collect {
                    renderRails()
                }
            }
            uiScope.launch {
                CarVoiceCommandManager.uiActions.collect { action ->
                    when (action) {
                        VoiceUiAction.WEB_PLAY -> runOnVideo("if(m.paused)m.play();")
                        VoiceUiAction.WEB_PAUSE -> runOnVideo("if(!m.paused)m.pause();")
                        VoiceUiAction.COLLAPSE_DOCK -> {
                            railHiddenByVoice = true
                            updateNavBarVisibility()
                        }
                        VoiceUiAction.EXPAND_DOCK -> {
                            railHiddenByVoice = false
                            updateNavBarVisibility()
                        }
                        VoiceUiAction.OPEN_KARAOKE -> setCarSurahKaraokeVisible(true)
                        VoiceUiAction.CLOSE_KARAOKE -> setCarSurahKaraokeVisible(false)
                        VoiceUiAction.OPEN_NEARBY_MOSQUES -> openNearbyOverlay(NearbyPlaceCategory.MOSQUE)
                        VoiceUiAction.OPEN_NEARBY_HALAL -> openNearbyOverlay(NearbyPlaceCategory.HALAL_FOOD)
                        VoiceUiAction.OPEN_DUA -> openCarDua(CarVoiceCommandManager.requestedDuaId)
                    }
                }
            }
            uiScope.launch {
                QuranKaraokeSyncRepository.data.collect { karaokeData ->
                    if (isCarSurahKaraokeOpen && ::carSurahKaraokeOverlay.isInitialized) {
                        carSurahKaraokeOverlay.bind(
                            surahState = QuranSurahRepository.state.value,
                            karaokeData = karaokeData,
                            isThai = DashBridgeController.uiState.value.language == AppLanguage.TH
                        )
                    }
                }
            }

            uiScope.launch {
                DashBridgeController.urlNavigationRequests.collect { url ->
                    loadBrowserUrl(url)
                }
            }
            uiScope.launch {
                DashBridgeController.reloadRequests.collect {
                    BrowserWebViewConfig.flushCookies()
                    webView.reload()
                }
            }
            uiScope.launch {
                DashBridgeController.uiState.distinctUntilChanged { old, new ->
                    old.onCarScreen() == new.onCarScreen()
                }.collect { state ->
                    applyUserAgent(state.isDesktopUserAgent, reloadIfChanged = true)
                    updateHomeTelemetryUi(AmbientDashboardRepository.state.value)
                    updateHomeQuranCard(QuranRepository.state.value)
                    updateHomeSurahUi(QuranSurahRepository.state.value)
                    updateHomeQiblaOverlay(QiblaHeadingTracker.state.value, AmbientDashboardRepository.state.value)
                    updateHomeDuaCard()
                    renderRails()
                    updateDrivingSafetyUi()
                    if (lastRenderedLanguage != null && lastRenderedLanguage != state.language) {
                        val lang = state.language
                        uiScope.launch {
                            AmbientDashboardRepository.refresh(
                                context.applicationContext,
                                lang == AppLanguage.TH
                            )
                        }
                    }
                    lastRenderedLanguage = state.language
                    
                }
            }
        }

        private fun applyCarAppearance(appearance: CarAppearanceState) {
            if (::homeRail.isInitialized) {
                homeRail.setAppearance(appearance.showMenuLabels, appearance.liquidGlass)
                renderHomeRail()
                applyHomeLayout()
                updateSurahMiniBar()
            }
            if (::appRail.isInitialized) {
                appRail.setAppearance(appearance.showMenuLabels, appearance.liquidGlass)
                renderRails()
                updateBottomBarLayout()
            }
        }

        override fun onStop() {
            BrowserWebViewConfig.flushCookies()
            QuranSurahRepository.setKaraokePrecisionMode(false)
            CarVoiceCommandManager.cancelListening()
            CarVoiceCommandManager.onCarConnectionChanged(context.applicationContext, false)
            DrivingSafetyManager.stopTracking()
            scope?.cancel()
            scope = null
            super.onStop()
        }

        private var isDismissed = false

        override fun dismiss() {
            if (isDismissed) return
            isDismissed = true
            runCatching { QuranSurahRepository.setKaraokePrecisionMode(false) }
            runCatching { CarVoiceCommandManager.cancelListening() }
            runCatching { CarVoiceCommandManager.onCarConnectionChanged(context.applicationContext, false) }
            runCatching { DrivingSafetyManager.stopTracking() }
            // The tracker is shared with the phone screen, so only release a start made here.
            if (isCarQiblaOpen) {
                isCarQiblaOpen = false
                runCatching { QiblaHeadingTracker.stop() }
            }
            if (customView != null) {
                runCatching { customViewCallback?.onCustomViewHidden() }
                customView = null
                customViewCallback = null
            }
            if (::webView.isInitialized) {
                runCatching {
                    webView.stopLoading()
                    (webView.parent as? ViewGroup)?.removeView(webView)
                    BackgroundPlayback.forget(webView)
                    webView.destroy()
                }
            }
            runCatching { super.dismiss() }
        }

        fun applyVisibleArea(rect: Rect) {
            if (!::rootContainer.isInitialized) return
            lastVisibleRect = Rect(rect)
            val padLeft = rect.left.coerceAtLeast(0)
            val padRight = (surfaceWidth - rect.right).coerceAtLeast(0)
            val padBottom = (surfaceHeight - rect.bottom).coerceAtLeast(0)
            // The top stays at 0 so the screens use the full height.
            rootContainer.setPadding(padLeft, 0, padRight, padBottom)
            updateBottomBarLayout()
        }

        fun isListOverlayOpen(): Boolean = nearbyOverlayOpen

        fun isNearbyMapOpen(): Boolean =
            nearbyOverlayOpen && ::carNearbyOverlay.isInitialized && carNearbyOverlay.isMapShown

        fun applyMode(mode: DashMode) {
            closeCarKeyboard()
            // Hiding the menu by voice lasts until the screen changes.
            railHiddenByVoice = false
            if (mode != DashMode.HOME) pageStack.closeWhere { it.closesOnLeavingHome }
            if (!::homeContainer.isInitialized ||
                !::browserContainer.isInitialized
            ) return
            when (mode) {
                DashMode.HOME -> {
                    homeContainer.visibility = View.VISIBLE
                    browserContainer.visibility = View.GONE
                    webView.onPause()
                    updateHomeTelemetryUi(AmbientDashboardRepository.state.value)
                }
                DashMode.BROWSER -> {
                    homeContainer.visibility = View.GONE
                    browserContainer.visibility = View.VISIBLE
                    webView.onResume()
                }
            }
            updateNavBarVisibility()
        }

        /** Runs [action] on the page's video, available to it as `m`. */
        private fun runOnVideo(action: String) {
            if (!::webView.isInitialized) return
            webView.evaluateJavascript(
                "(function(){var m=document.querySelector('video,audio');if(m){$action}})();",
                null
            )
        }

        fun flingWebView(vx: Int, vy: Int) {
            if (::webView.isInitialized) {
                webView.flingScroll(vx, vy)
            }
        }

        fun scrollWebViewBy(dx: Int, dy: Int) {
            if (::webView.isInitialized && (dx != 0 || dy != 0)) {
                webView.scrollBy(dx, dy)
            }
        }

        fun scrollHomeBy(dx: Int, dy: Int) {
            val page = pageStack.topOfHome() ?: return
            if (kotlin.math.abs(dx) > kotlin.math.abs(dy)) page.scroll(dx, 0) else page.scroll(0, dy)
        }

        fun flingHome(vy: Int) {
            if (vy != 0) pageStack.topOfHome()?.fling?.invoke(vy)
        }

        @SuppressLint("SetJavaScriptEnabled")
        private fun buildHomeUi() {
            homeContainer = FrameLayout(context).apply {
                setBackgroundColor(CarPalette.BACKGROUND)
                layoutParams = FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT
                )
            }

            homeRail = CarSideRailView(
                context = context,
                onMic = { CarVoiceCommandManager.startListening(context.applicationContext) },
                onMicLongPress = { toggleCarWakeWord() },
                onSelect = { onRailItemSelected(it) },
                onSwapSide = { setCarRailOnLeft(!carRailOnLeft) }
            )
            carHome = CarHomeView(
                context = context,
                onOpenPrayerTimes = {
                    if (AmbientDashboardRepository.state.value.prayerTimes.isEmpty()) {
                        refreshCarAmbient()
                    } else {
                        setCarPrayerTimesVisible(true)
                    }
                },
                onOpenAyah = { openCarQuranReader(surahTab = false) },
                onToggleAyahAudio = {
                    QuranRepository.toggleAudio(
                        context = context.applicationContext,
                        language = DashBridgeController.uiState.value.language
                    )
                },
                onRefreshWeather = { refreshCarAmbient() },
                onTile = { onHomeTileSelected(it) }
            )
            carPrayer = CarPrayerTimesView(
                context = context,
                onOpenQibla = { openCarQiblaOverlay() }
            ).apply { visibility = View.GONE }

            homeStage = FrameLayout(context).apply {
                addView(
                    carHome,
                    FrameLayout.LayoutParams(
                        FrameLayout.LayoutParams.MATCH_PARENT,
                        FrameLayout.LayoutParams.MATCH_PARENT
                    )
                )
            }
            homeRoot = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                isBaselineAligned = false
                layoutParams = FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT
                )
            }
            homeContainer.addView(homeRoot)
            homeContainer.addView(
                carPrayer,
                FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
            )
            applyHomeLayout()

            // Fullscreen Quran Reader Overlay inside Car Home
            homeQuranFullscreenOverlay = FrameLayout(context).apply {
                setBackgroundColor(Color.parseColor("#000000"))
                visibility = View.GONE
                isClickable = true
                isFocusable = true
                layoutParams = FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT
                )
            }
            val fullInnerCol = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                pagePadding()
                layoutParams = FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT
                )
            }
            homeQuranFullHeaderTitle = context.pageTitle()
            homeQuranAyahSubtitle = context.pageSubtitle().apply { maxLines = 1 }
            homeQuranSearchBtn = context.carButton("ค้นหา 1:1") {
                if (DrivingSafetyManager.state.value.shouldLockVideo) {
                    // The keyboard is locked while driving; speaking the same words still works.
                    val thai = DashBridgeController.uiState.value.language == AppLanguage.TH
                    val message = if (thai) "ขณะขับรถ ใช้คำสั่งเสียง เช่น เปิดฟาติฮะ อายะที่ 1"
                    else "While driving, say: play Fatihah ayah 1"
                    android.widget.Toast.makeText(context, message, android.widget.Toast.LENGTH_LONG).show()
                } else {
                    openCarKeyboard(AyahSearchTarget())
                }
            }
            homeQuranFavoritesBtn = context.carButton("ที่ชอบ") { setCarFavoritesVisible(true) }
            homeQuranFullHeartBtn = context.carKey(R.drawable.ic_car_heart_outline, "Bookmark Ayah") {
                QuranRepository.toggleBookmark(context.applicationContext)
            }
            val fullHeaderRow = context.pageHeader(
                title = homeQuranFullHeaderTitle,
                actions = listOf(homeQuranSearchBtn, homeQuranFavoritesBtn, homeQuranFullHeartBtn),
                subtitle = homeQuranAyahSubtitle
            )
            fun showTab(surahTab: Boolean) {
                isCarQuranSurahTab = surahTab
                updateHomeSurahUi(QuranSurahRepository.state.value)
                updateNavBarVisibility()
            }
            homeQuranFullAyahTabBtn = context.carButton("อายะฮ์") { showTab(false) }
            homeQuranFullSurahTabBtn = context.carButton("114 ซูเราะฮ์") { showTab(true) }
            val quranTabs = CarChoiceRow(context).apply {
                addView(homeQuranFullAyahTabBtn)
                addView(homeQuranFullSurahTabBtn)
            }

            fun step(by: Int) {
                scope?.launch { QuranRepository.loadAdjacentAyah(context.applicationContext, step = by) }
            }
            homeQuranFullAyahBottomBar = CarTransportBar(
                context,
                previousDescription = "Previous Ayah",
                nextDescription = "Next Ayah",
                onPrevious = { step(-1) },
                onPlay = {
                    QuranRepository.toggleAudio(
                        context = context.applicationContext,
                        language = DashBridgeController.uiState.value.language
                    )
                },
                onNext = { step(1) }
            )
            val fullShuffleBtn = context.carKey(R.drawable.ic_car_shuffle, "Random Ayah") {
                scope?.launch {
                    QuranRepository.ensureDailyAyah(context.applicationContext, forceRandom = true)
                }
            }
            homeQuranFullBookmarksToggleBtn = context.carButton("0") {
                isCarQuranBookmarksOpen = !isCarQuranBookmarksOpen
                updateHomeQuranCard(QuranRepository.state.value)
            }
            homeQuranFullAyahBottomBar.setExtras(listOf(homeQuranFullBookmarksToggleBtn, fullShuffleBtn))

            homeQuranBookmarksRow = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }
            homeQuranBookmarksBar = HorizontalScrollView(context).apply {
                isHorizontalScrollBarEnabled = false
                visibility = View.GONE
                setPadding(0, 0, 0, dp(8))
                addView(homeQuranBookmarksRow)
            }

            homeQuranFullScroll = ScrollView(context).apply {
                isVerticalScrollBarEnabled = false
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    0,
                    1f
                ).apply { bottomMargin = dp(CarPage.GAP) }
            }
            val fullContentCard = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(20), dp(18), dp(20), dp(18))
                background = GradientDrawable().apply {
                    setColor(Color.parseColor("#0E0E10"))
                    cornerRadius = dp(18).toFloat()
                    setStroke(dp(1), Color.parseColor("#222226"))
                }
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                )
            }
            homeQuranFullArabicText = TextView(context).apply {
                textSize = 34f
                typeface = fontAmiriRegular
                layoutDirection = View.LAYOUT_DIRECTION_LTR
                textAlignment = View.TEXT_ALIGNMENT_GRAVITY
                gravity = Gravity.RIGHT
                textDirection = View.TEXT_DIRECTION_RTL
                setTextColor(Color.parseColor("#E4E4E8"))
                setLineSpacing(dp(5).toFloat(), 1.18f)
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply {
                    bottomMargin = dp(14)
                }
            }
            homeQuranFullTranslationText = TextView(context).apply {
                textSize = 20f
                typeface = fontRegular
                setTextColor(Color.parseColor("#E4E4E8"))
                setLineSpacing(dp(4).toFloat(), 1.18f)
            }
            val wordsDivider = View(context).apply {
                setBackgroundColor(Color.parseColor("#1B1B1F"))
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    dp(1)
                ).apply {
                    topMargin = dp(14)
                    bottomMargin = dp(12)
                }
            }
            homeQuranFullWordsTitleText = TextView(context).apply {
                textSize = 17f
                typeface = fontBold
                setTextColor(Color.parseColor("#E4E4E8"))
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply {
                    bottomMargin = dp(8)
                }
            }
            homeQuranFullWordsContainer = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                )
                addOnLayoutChangeListener { _, left, _, right, _, oldLeft, _, oldRight, _ ->
                    if ((right - left) != (oldRight - oldLeft) && (right - left) > 0) {
                        post {
                            populateCarWordChips(
                                QuranRepository.state.value,
                                DashBridgeController.uiState.value.language == AppLanguage.TH
                            )
                        }
                    }
                }
            }
            val tafsirDivider = View(context).apply {
                setBackgroundColor(Color.parseColor("#1B1B1F"))
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    dp(1)
                ).apply {
                    topMargin = dp(14)
                    bottomMargin = dp(12)
                }
            }
            homeQuranFullTafsirTitleText = TextView(context).apply {
                textSize = 17f
                typeface = fontBold
                setTextColor(Color.parseColor("#B4B5BB"))
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply {
                    bottomMargin = dp(6)
                }
            }
            homeQuranFullTafsirText = TextView(context).apply {
                textSize = 18.5f
                typeface = fontRegular
                setTextColor(Color.parseColor("#C9C9CF"))
                setLineSpacing(dp(5).toFloat(), 1.25f)
            }
            homeCarTafsirRetryBtn = context.carButton("ลองโหลดใหม่") {
                val vk = QuranRepository.state.value.ayah.verseKey
                scope?.launch {
                    QuranRepository.ensureWords(vk, context.applicationContext)
                    ensureCarTafsir(vk)
                }
            }.apply {
                visibility = View.GONE
                (layoutParams as? LinearLayout.LayoutParams)?.topMargin = dp(8)
            }
            fullContentCard.addView(homeQuranFullArabicText)
            fullContentCard.addView(homeQuranFullTranslationText)
            fullContentCard.addView(wordsDivider)
            fullContentCard.addView(homeQuranFullWordsTitleText)
            fullContentCard.addView(homeQuranFullWordsContainer)
            fullContentCard.addView(tafsirDivider)
            fullContentCard.addView(homeQuranFullTafsirTitleText)
            fullContentCard.addView(homeQuranFullTafsirText)
            fullContentCard.addView(homeCarTafsirRetryBtn)
            homeQuranFullScroll.addView(fullContentCard)

            homeQuranFullAyahBody = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    0,
                    1f
                )
                addView(homeQuranBookmarksBar)
                addView(homeQuranFullScroll)
                addView(homeQuranFullAyahBottomBar)
            }

            // 114 Surahs list + offline download + reciter selector body
            homeQuranFullSurahBody = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                visibility = View.GONE
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    0,
                    1f
                )
            }
            homeCarReciterBtn = context.carButton("Saad al-Ghamdi") {
                QuranSurahRepository.cycleReciter(context.applicationContext)
            }
            homeCarSurahFilterBtn = context.carButton("ทั้งหมด") {
                isCarSurahOfflineOnly = !isCarSurahOfflineOnly
                updateHomeSurahUi(QuranSurahRepository.state.value)
            }
            homeCarDownloadAllBtn = context.carButton("โหลดเก็บออฟไลน์") { onDownloadAllPressed() }
            val surahControlsRow = CarChoiceRow(context, twoLines = true).apply {
                addView(homeCarReciterBtn)
                addView(homeCarSurahFilterBtn)
                addView(homeCarDownloadAllBtn)
            }

            carSurahAdapter = CarSurahAdapter()
            homeCarSurahListView = ListView(context).apply {
                divider = null
                dividerHeight = dp(6)
                // The choices scroll away with the list, so a small screen keeps its rows.
                val controls = LinearLayout(context).apply {
                    setPadding(0, 0, 0, dp(CarPage.GAP))
                    addView(
                        surahControlsRow,
                        LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                    )
                }
                addHeaderView(controls, null, false)
                addHeaderView(buildCarRecents(), null, false)
                adapter = carSurahAdapter
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    0,
                    1f
                )
            }

            homeQuranFullSurahBody.addView(homeCarSurahListView)

            fullInnerCol.addView(fullHeaderRow)
            fullInnerCol.addView(quranTabs, context.pageBlock(bottom = CarPage.GAP))
            fullInnerCol.addView(homeQuranFullAyahBody)
            fullInnerCol.addView(homeQuranFullSurahBody)
            homeQuranFullscreenOverlay.addView(fullInnerCol)
            homeContainer.addView(homeQuranFullscreenOverlay)

            // Car-Relative Heading-Up Qibla Radar Overlay
            homeQiblaOverlay = FrameLayout(context).apply {
                setBackgroundColor(Color.parseColor("#000000"))
                visibility = View.GONE
                isClickable = true
                isFocusable = true
                layoutParams = FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT
                )
            }
            val qiblaRow = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                layoutParams = context.pageBlock(height = 0, weight = 1f)
            }
            val qiblaRadarCard = FrameLayout(context).apply {
                background = GradientDrawable().apply {
                    setColor(Color.parseColor("#0E0E10"))
                    cornerRadius = dp(20).toFloat()
                    setStroke(dp(1), Color.parseColor("#222226"))
                }
                layoutParams = LinearLayout.LayoutParams(
                    0,
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    1.05f
                ).apply {
                    marginEnd = dp(16)
                }
            }
            homeQiblaCompassView = QiblaCompassView(context).apply {
                layoutParams = FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT
                ).apply {
                    setMargins(dp(8), dp(8), dp(8), dp(8))
                }
            }
            qiblaRadarCard.addView(homeQiblaCompassView)

            val qiblaInfoCol = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(
                    0,
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    1f
                )
            }
            homeQiblaTitleText = context.pageTitle()
            val guidanceCard = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(16), dp(14), dp(16), dp(14))
                background = GradientDrawable().apply {
                    setColor(Color.parseColor("#0E0E10"))
                    cornerRadius = dp(16).toFloat()
                    setStroke(dp(1), Color.parseColor("#3A3A41"))
                }
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply {
                    bottomMargin = dp(12)
                }
            }
            homeQiblaGuidanceText = TextView(context).apply {
                textSize = 26f
                typeface = fontBold
                setTextColor(Color.parseColor("#B4B5BB"))
            }
            homeQiblaMetaText = TextView(context).apply {
                textSize = 16f
                typeface = fontRegular
                setTextColor(Color.parseColor("#C9C9CF"))
                setPadding(0, dp(6), 0, 0)
            }
            guidanceCard.addView(homeQiblaGuidanceText)
            guidanceCard.addView(homeQiblaMetaText)

            fun choice(label: String, onClick: () -> Unit) = context.carButton(label, onClick).apply {
                setPadding(dp(6), 0, dp(6), 0)
            }
            homeQiblaAutoBtn = choice("Auto") { QiblaHeadingTracker.setManualHeading(null) }
            val qiblaNudgeRow = CarChoiceRow(context).apply {
                addView(homeQiblaAutoBtn)
                addView(choice("-15°") { QiblaHeadingTracker.nudgeManualHeading(-15f) })
                addView(choice("+15°") { QiblaHeadingTracker.nudgeManualHeading(+15f) })
            }
            val qiblaPointRow = CarChoiceRow(context).apply {
                listOf(0f to "เหนือ", 90f to "ออก", 180f to "ใต้", 270f to "ตก").forEach { (deg, label) ->
                    addView(choice(label) { QiblaHeadingTracker.setManualHeading(deg) })
                }
            }

            homeQiblaHintText = TextView(context).apply {
                textSize = CarPage.SECONDARY_SP
                typeface = fontRegular
                setTextColor(Color.parseColor("#A1A1A8"))
                setPadding(0, dp(8), 0, dp(8))
            }

            qiblaInfoCol.addView(guidanceCard)
            qiblaInfoCol.addView(qiblaNudgeRow)
            qiblaInfoCol.addView(qiblaPointRow, context.pageBlock())
            qiblaInfoCol.addView(homeQiblaHintText)

            qiblaRow.addView(qiblaRadarCard)
            qiblaRow.addView(qiblaInfoCol)
            val qiblaColumn = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                pagePadding()
                addView(context.pageHeader(homeQiblaTitleText, emptyList()))
                addView(qiblaRow)
            }
            homeQiblaOverlay.addView(qiblaColumn)
            homeContainer.addView(homeQiblaOverlay)

            buildHomeDuaOverlay()
            updateHomeClockAndCountdown()
            updateHomeTelemetryUi(AmbientDashboardRepository.state.value)
            updateHomeQuranCard(QuranRepository.state.value)
            updateHomeDuaCard()
        }

        /** Full-screen Du'a reader opened from the Home shortcut. */
        private fun buildHomeDuaOverlay() {
            homeDuaOverlay = FrameLayout(context).apply {
                setBackgroundColor(CarPalette.BACKGROUND)
                visibility = View.GONE
                isClickable = true
                isFocusable = true
                layoutParams = FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT
                )
            }
            val column = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                pagePadding()
            }
            homeDuaTabsRow = CarChoiceRow(context, twoLines = true)
            homeDuaButtons = DuaRepository.items.associate { dua ->
                dua.id to context.carButton("") {
                    selectedDuaId = dua.id
                    updateHomeDuaCard()
                }
            }
            homeDuaRowTitle = context.pageTitle().apply { gravity = Gravity.CENTER }
            homeDuaTabsRow.addView(homeDuaRowTitle)
            homeDuaButtons.values.forEach { homeDuaTabsRow.addView(it) }
            homeDuaReader = CarDuaReaderView(context, fontAmiriRegular, fontRegular).apply {
                background = roundedFill(CarPalette.CARD, 24, CarPalette.LINE)
                clipToOutline = true
            }
            fun choose(step: Int) {
                val at = DuaRepository.items.indexOfFirst { it.id == selectedDuaId }.coerceAtLeast(0)
                selectedDuaId = DuaRepository.items[Math.floorMod(at + step, DuaRepository.items.size)].id
                updateHomeDuaCard()
            }
            duaBar = CarTransportBar(
                context,
                previousDescription = "Previous Du'a",
                nextDescription = "Next Du'a",
                onPrevious = { choose(-1) },
                onPlay = {
                    DuaRepository.toggleSpeak(
                        context = context.applicationContext,
                        dua = selectedDua(),
                        language = DashBridgeController.uiState.value.language
                    )
                },
                onNext = { choose(1) }
            )
            homeDuaTitle = context.pageTitle()
            homeDuaHeader = context.pageHeader(homeDuaTitle, emptyList())
            column.addView(homeDuaHeader)
            column.addView(homeDuaTabsRow, context.pageBlock())
            column.addView(homeDuaReader, context.pageBlock(height = 0, weight = 1f))
            column.addView(duaBar, context.pageBlock())
            homeDuaOverlay.addView(column)
            homeContainer.addView(homeDuaOverlay)

            carFavorites = CarFavoritesView(context, fontAmiriRegular, fontRegular).apply {
                visibility = View.GONE
            }
            homeContainer.addView(
                carFavorites,
                FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT
                )
            )

            carTafsir = CarTafsirView(context, fontRegular, fontAmiriRegular).apply {
                visibility = View.GONE
            }
            homeContainer.addView(
                carTafsir,
                FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT
                )
            )
        }

        private fun setCarRailOnLeft(onLeft: Boolean) {
            carRailOnLeft = onLeft
            carUiPrefs.edit().putBoolean(KEY_RAIL_ON_LEFT, onLeft).apply()
            applyHomeLayout()
            renderHomeRail()
            updateSurahMiniBar()
        }

        private fun setCarPrayerTimesVisible(visible: Boolean) {
            if (!::carPrayer.isInitialized) return
            isCarPrayerOpen = visible
            carPrayer.visibility = if (visible) View.VISIBLE else View.GONE
            syncHomeVisibility()
            updateHomeClockAndCountdown()
            updateNavBarVisibility()
        }

        /** A page that covers the Home blocks must not leave them reachable beneath it. */
        private fun syncHomeVisibility() {
            val covered = isCarPrayerOpen || isCarFavoritesOpen || isCarTafsirOpen
            carHome.visibility = if (covered) View.GONE else View.VISIBLE
        }

        private fun setCarDuaVisible(visible: Boolean) {
            if (!::homeDuaOverlay.isInitialized) return
            isCarDuaOpen = visible
            homeDuaOverlay.visibility = if (visible) View.VISIBLE else View.GONE
            if (visible) updateHomeDuaCard()
            updateNavBarVisibility()
        }

        /** What is typed or spoken into the car keyboard to find a Surah or an Ayah. */
        private inner class AyahSearchTarget : CarKeyboardTarget {
            private val words = StringBuilder()

            override fun type(text: String) {
                words.append(text)
            }

            override fun backspace() {
                if (words.isNotEmpty()) words.setLength(words.length - 1)
            }

            override fun submit() {
                val asked = AyahQuery.parse(words.toString())
                closeCarKeyboard()
                if (asked == null) {
                    val thai = DashBridgeController.uiState.value.language == AppLanguage.TH
                    val message = if (thai) "ไม่พบ ลองพิมพ์ เช่น 2:255" else "Not found. Try 2:255"
                    android.widget.Toast.makeText(context, message, android.widget.Toast.LENGTH_SHORT).show()
                    return
                }
                val app = context.applicationContext
                if (asked.ayah != null) {
                    QuranSurahRepository.playFromAyah(app, asked.surah, asked.ayah)
                } else {
                    QuranSurahRepository.playOrToggleSurah(app, asked.surah, startFromBeginning = true)
                }
                setCarSurahKaraokeVisible(true)
            }

            override fun preview(result: (String) -> Unit) = result(words.toString())
        }

        private fun setCarFavoritesVisible(visible: Boolean) {
            if (!::carFavorites.isInitialized) return
            isCarFavoritesOpen = visible
            carFavorites.visibility = if (visible) View.VISIBLE else View.GONE
            syncHomeVisibility()
            carFavoriteAyahs = null
            if (visible) bindCarFavorites()
            updateNavBarVisibility()
        }

        private fun bindCarFavorites() {
            if (!isCarFavoritesOpen || !::carFavorites.isInitialized) return
            val favorites = carFavoriteAyahs ?: QuranRepository.favorites(context).also { carFavoriteAyahs = it }
            carFavorites.bind(
                favorites,
                FavoritesPlayer.state.value,
                DashBridgeController.uiState.value.language == AppLanguage.TH
            )
        }

        private fun setCarTafsirVisible(visible: Boolean) {
            if (!::carTafsir.isInitialized) return
            if (visible) {
                TafsirRepository.initialize(context)
                carTafsir.render(TafsirRepository.state.value)
            }
            isCarTafsirOpen = visible
            carTafsir.visibility = if (visible) View.VISIBLE else View.GONE
            syncHomeVisibility()
            updateNavBarVisibility()
        }

        /** The commentary for a Surah in the Qur'an list, or for the Ayah on the reading page. */
        private fun openCarTafsir(surah: Int, ayah: Int? = null) {
            if (isCarSurahKaraokeOpen) setCarSurahKaraokeVisible(false)
            TafsirRepository.openSurah(context, surah, ayah)
            // The page belongs to Home, which may not be what is showing under the reader.
            DashBridgeController.setMode(DashMode.HOME)
            setCarTafsirVisible(true)
        }

        /** Shows one Du'a over whatever Home had open. */
        private fun openCarDua(duaId: String) {
            pageStack.closeWhere { it.closesForDua }
            selectedDuaId = duaId
            setCarDuaVisible(true)
        }

        private fun openCarQuranReader(surahTab: Boolean) {
            isCarQuranSurahTab = surahTab
            isCarQuranFullscreen = true
            updateHomeQuranFullscreenVisibility()
            updateHomeSurahUi(QuranSurahRepository.state.value)
        }

        private fun refreshCarAmbient() {
            scope?.launch {
                val isThai = DashBridgeController.uiState.value.language == AppLanguage.TH
                AmbientDashboardRepository.refresh(context.applicationContext, isThai)
            }
        }

        private fun toggleCarWakeWord() {
            if (CarVoiceCommandManager.hasMicPermission(context.applicationContext)) {
                CarVoiceCommandManager.toggleWakeWord(context.applicationContext)
            } else {
                CarVoiceCommandManager.startListening(context.applicationContext)
            }
        }

        private fun onRailItemSelected(item: CarRailItem) {
            closeAllPages()
            when (item) {
                CarRailItem.HOME -> Unit
                CarRailItem.WEB -> DashBridgeController.setMode(DashMode.BROWSER)
                // These are only on the menu beside a web page.
                CarRailItem.BACK, CarRailItem.KEYBOARD -> Unit
            }
        }

        private fun onHomeTileSelected(tile: CarHomeTile) {
            when (tile) {
                CarHomeTile.YOUTUBE ->
                    DashBridgeController.requestLoadUrl(DashBridgeController.DEFAULT_HOME_URL)
                CarHomeTile.DUA -> setCarDuaVisible(true)
                CarHomeTile.TAFSIR -> setCarTafsirVisible(true)
                CarHomeTile.MOSQUE -> openNearbyOverlay(NearbyPlaceCategory.MOSQUE)
            }
        }

        private fun renderHomeRail() {
            if (!::homeRail.isInitialized) return
            homeRail.render(
                active = CarRailItem.HOME,
                onLeft = carRailOnLeft,
                isThai = DashBridgeController.uiState.value.language == AppLanguage.TH,
                voiceListening = voiceOverlayVisible &&
                    CarVoiceCommandManager.state.value.phase == VoicePhase.LISTENING,
                wakeArmed = CarVoiceCommandManager.wakeState.value.isListening
            )
        }

        /** Usable size of the car pane, excluding what the host covers. */
        private fun carPaneSize(): Pair<Int, Int> {
            val width = if (::rootContainer.isInitialized && rootContainer.width > 0) {
                rootContainer.width - rootContainer.paddingLeft - rootContainer.paddingRight
            } else {
                lastVisibleRect.width().takeIf { it > 0 } ?: surfaceWidth
            }
            val height = if (::rootContainer.isInitialized && rootContainer.height > 0) {
                rootContainer.height - rootContainer.paddingTop - rootContainer.paddingBottom
            } else {
                lastVisibleRect.height().takeIf { it > 0 } ?: surfaceHeight
            }
            return width to height
        }

        /** The margin beside the Home blocks, which the player bar lines up with. */
        private fun homeEdge(): Int = dp(if (carLayoutCompact) 10 else 24)

        private fun carPlayerBarHeight(): Int = dp(CarPage.barHeight(carLayoutCompact))

        /** The prayer alert drops in below the Home header, or below the top edge elsewhere. */
        private fun positionPrayerAlertBanner() {
            if (!::carPrayerAlertBanner.isInitialized) return
            val lp = carPrayerAlertBanner.layoutParams as? FrameLayout.LayoutParams ?: return
            val top = if (DashBridgeController.uiState.value.mode == DashMode.HOME) {
                // The prayer page reaches the top edge, without the Home margin.
                val stageTop = if (isCarPrayerOpen) 0 else homeStage.paddingTop
                stageTop + carHome.header.layoutParams.height + dp(4)
            } else {
                dp(82)
            }
            if (lp.topMargin != top) {
                lp.topMargin = top
                carPrayerAlertBanner.layoutParams = lp
            }
        }

        /** Places the menu on its side and sizes the Home blocks for the pane. */
        private fun applyHomeLayout() {
            if (!::homeRoot.isInitialized) return
            val (paneW, paneH) = carPaneSize()
            carLayoutCompact = paneW in 1 until dp(960) || paneH in 1 until dp(520)
            homeRail.setCompact(carLayoutCompact)
            if (::appRail.isInitialized) appRail.setCompact(carLayoutCompact)
            carHome.setCompact(carLayoutCompact)
            carPrayer.setCompact(carLayoutCompact)
            if (::carTafsir.isInitialized) carTafsir.setShape(carLayoutCompact, carRailOnLeft)
            if (::carFavorites.isInitialized) carFavorites.setShape(carLayoutCompact, carRailOnLeft)
            if (::duaBar.isInitialized) {
                duaBar.setShape(carLayoutCompact, carRailOnLeft)
                shapeHomeDuaCard()
            }
            if (::homeQuranFullAyahBottomBar.isInitialized) {
                homeQuranFullAyahBottomBar.setShape(carLayoutCompact, carRailOnLeft)
            }

            val wanted = if (carRailOnLeft) listOf(homeRail, homeStage) else listOf(homeStage, homeRail)
            val current = (0 until homeRoot.childCount).map { homeRoot.getChildAt(it) }
            if (current != wanted) {
                homeRoot.removeAllViews()
                wanted.forEach { homeRoot.addView(it) }
            }
            val railParams = homeRail.layoutParams as LinearLayout.LayoutParams
            if (railParams.width != homeRail.widthPx() ||
                railParams.height != ViewGroup.LayoutParams.MATCH_PARENT
            ) {
                homeRail.layoutParams =
                    LinearLayout.LayoutParams(homeRail.widthPx(), ViewGroup.LayoutParams.MATCH_PARENT)
            }
            val stageParams = homeStage.layoutParams as LinearLayout.LayoutParams
            if (stageParams.width != 0 || stageParams.weight != 1f) {
                homeStage.layoutParams =
                    LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f)
            }

            val edge = homeEdge()
            val top = dp(if (carLayoutCompact) 6 else 14)
            val bottom = carPlayerBarHeight() + dp(if (carLayoutCompact) 12 else 16)
            if (homeStage.paddingLeft != edge || homeStage.paddingTop != top ||
                homeStage.paddingBottom != bottom
            ) {
                homeStage.setPadding(edge, top, edge, bottom)
            }
            positionPrayerAlertBanner()
        }

        private fun buildBrowserUi() {
            browserContainer = FrameLayout(context).apply {
                layoutParams = FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT
                )
            }

            webView = WebView(context).apply {
                // Keeps car playback alive if the phone app is swiped away.
                BackgroundPlayback.attach(this)
                layoutParams = FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT
                )
                BrowserWebViewConfig.configure(
                    this,
                    DashBridgeController.uiState.value.isDesktopUserAgent
                )

                offerKeyboardOnFieldTap(this)

                webViewClient = object : WebViewClient() {
                    override fun onPageStarted(view: WebView?, url: String?, favicon: android.graphics.Bitmap?) {
                        super.onPageStarted(view, url, favicon)
                        if (::carKeyboard.isInitialized && carKeyboard.typesIntoWebPage) closeCarKeyboard()
                    }

                    override fun shouldInterceptRequest(
                        view: WebView?,
                        request: WebResourceRequest?
                    ): android.webkit.WebResourceResponse? {
                        com.ruchdir.muslimauto.browser.WebAdBlockManager.interceptRequest(request)?.let {
                            return it
                        }
                        return super.shouldInterceptRequest(view, request)
                    }

                    override fun shouldOverrideUrlLoading(
                        view: WebView?,
                        request: WebResourceRequest?
                    ): Boolean {
                        val url = request?.url?.toString()
                        if (com.ruchdir.muslimauto.browser.WebAdBlockManager.shouldBlockUrl(url, isMainFrame = true)) {
                            return true
                        }
                        val keep = BrowserWebViewConfig.shouldKeepInWebView(url)
                        if (keep && view != null) {
                            BrowserWebViewConfig.applyUserAgentForUrl(
                                webView = view,
                                url = url,
                                isDesktopUserAgent = DashBridgeController.uiState.value.isDesktopUserAgent
                            )
                        }
                        return !keep
                    }

                    override fun doUpdateVisitedHistory(view: WebView?, url: String?, isReload: Boolean) {
                        super.doUpdateVisitedHistory(view, url, isReload)
                        BrowserWebViewConfig.flushCookies()
                        if (view != null) {
                            com.ruchdir.muslimauto.browser.WebAdBlockManager.injectScriptsIfNeeded(view, url)
                        }
                    }

                    override fun onPageFinished(view: WebView?, url: String?) {
                        super.onPageFinished(view, url)
                        BrowserWebViewConfig.flushCookies()
                        BackgroundPlayback.injectMediaScript(view, keepVisible = false)
                        if (view != null) {
                            com.ruchdir.muslimauto.browser.WebAdBlockManager.injectScriptsIfNeeded(view, url)
                        }
                        if (!url.isNullOrBlank()) {
                            DashBridgeController.setCurrentUrl(url)
                        }
                    }
                }

                webChromeClient = object : WebChromeClient() {
                    override fun onPermissionRequest(request: android.webkit.PermissionRequest) {
                        BrowserWebViewConfig.grantProtectedMedia(request)
                    }

                    override fun onProgressChanged(view: WebView?, newProgress: Int) {
                        if (!::progressBar.isInitialized) return
                        if (newProgress in 1..99) {
                            progressBar.visibility = View.VISIBLE
                            progressBar.progress = newProgress
                        } else {
                            progressBar.visibility = View.GONE
                        }
                    }

                    override fun onShowCustomView(view: View?, callback: CustomViewCallback?) {
                        if (view == null) return
                        if (customView != null) {
                            callback?.onCustomViewHidden()
                            return
                        }
                        customView = view
                        customViewCallback = callback
                        fullscreenContainer.addView(
                            view,
                            FrameLayout.LayoutParams(
                                FrameLayout.LayoutParams.MATCH_PARENT,
                                FrameLayout.LayoutParams.MATCH_PARENT
                            )
                        )
                        fullscreenContainer.visibility = View.VISIBLE
                        webView.visibility = View.GONE
                        updateNavBarVisibility()
                    }

                    override fun onHideCustomView() {
                        val activeCustom = customView ?: return
                        fullscreenContainer.removeView(activeCustom)
                        fullscreenContainer.visibility = View.GONE
                        customView = null
                        customViewCallback?.onCustomViewHidden()
                        customViewCallback = null
                        webView.visibility = View.VISIBLE
                        updateNavBarVisibility()
                    }
                }
            }


            progressBar = ProgressBar(
                context,
                null,
                android.R.attr.progressBarStyleHorizontal
            ).apply {
                max = 100
                visibility = View.GONE
                layoutParams = FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    dp(3),
                    Gravity.TOP
                )
            }

            fullscreenContainer = FrameLayout(context).apply {
                setBackgroundColor(Color.BLACK)
                visibility = View.GONE
                layoutParams = FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT
                )
            }

            browserContainer.addView(webView)
            browserContainer.addView(progressBar)
            browserContainer.addView(fullscreenContainer)

            loadBrowserUrl(DashBridgeController.uiState.value.currentUrl)
        }

        private fun buildAppRail() {
            appRail = CarSideRailView(
                context = context,
                onMic = { CarVoiceCommandManager.startListening(context.applicationContext) },
                onMicLongPress = { toggleCarWakeWord() },
                onSelect = { onAppRailSelected(it) },
                onSwapSide = { setCarRailOnLeft(!carRailOnLeft) }
            ).apply {
                visibility = View.GONE
            }
        }

        private fun onAppRailSelected(item: CarRailItem) {
            // Back closes whatever is over the page before it goes back inside it.
            if (item == CarRailItem.BACK) {
                val top = pageStack.top()
                when {
                    top != null -> top.close()
                    webView.canGoBack() -> webView.goBack()
                }
                return
            }
            pageStack.closeWhere { it.closesOnNavigate }
            when (item) {
                CarRailItem.HOME -> DashBridgeController.setMode(DashMode.HOME)
                CarRailItem.WEB -> if (DashBridgeController.uiState.value.mode == DashMode.BROWSER) {
                    DashBridgeController.requestLoadUrl(DashBridgeController.DEFAULT_HOME_URL)
                } else {
                    DashBridgeController.setMode(DashMode.BROWSER)
                }
                CarRailItem.KEYBOARD ->
                    if (carKeyboard.isOpen) closeCarKeyboard() else openCarKeyboard(WebFieldTarget(webView))
                CarRailItem.BACK -> Unit
            }
        }

        private fun applyAppRail() {
            if (!::appRail.isInitialized) return
            val width = if (appRail.visibility == View.VISIBLE) appRail.widthPx() else 0
            val left = if (carRailOnLeft) width else 0
            val right = if (carRailOnLeft) 0 else width
            val gravity = if (carRailOnLeft) Gravity.START else Gravity.END
            val params = appRail.layoutParams as? FrameLayout.LayoutParams
            if (params == null || params.width != appRail.widthPx() || params.gravity != gravity) {
                appRail.layoutParams = FrameLayout.LayoutParams(
                    appRail.widthPx(),
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    gravity
                )
            }
            listOfNotNull(
                if (::browserContainer.isInitialized) browserContainer else null,
                if (::carDrivingCurtain.isInitialized) carDrivingCurtain else null
            ).forEach { setSideMargins(it, left, right) }
            if (::carSpeedBadge.isInitialized) {
                setSideMargins(carSpeedBadge, 0, dp(14) + right)
            }
        }

        private fun setSideMargins(view: View, left: Int, right: Int) {
            val lp = view.layoutParams as? FrameLayout.LayoutParams ?: return
            if (lp.leftMargin == left && lp.rightMargin == right) return
            lp.leftMargin = left
            lp.rightMargin = right
            view.layoutParams = lp
        }

        private fun updateHomeClockAndCountdown() {
            if (!::carHome.isInitialized) return
            val isThai = DashBridgeController.uiState.value.language == AppLanguage.TH
            val now = ZonedDateTime.now()
            val clock = String.format(Locale.US, "%02d:%02d", now.hour, now.minute)
            val locale = if (isThai) Locale.forLanguageTag("th-TH") else Locale.ENGLISH
            val date = now.format(DateTimeFormatter.ofPattern("EEEE d MMMM", locale)).removePrefix("วัน")
            carHome.bindClock(clock, date)

            updateNightDimmerOverlay(now.hour * 60 + now.minute)
            // The Al-Kahf shortcut appears and disappears with the Friday window.
            if (QuranSurahUiState.isFridayKahfWindow(now) != lastKahfWindow) updateSurahMiniBar()

            val ambient = homeAmbient
            val drawn = listOf(now.hour, now.minute, isThai, ambient, isCarPrayerOpen, carLayoutCompact)
            if (drawn == shownClock) return
            shownClock = drawn
            val entries = ambient.prayerTimes
            val nowMinutes = now.hour * 60 + now.minute
            val next = AmbientDashboardRepository.findNextPrayer(entries, now.toLocalTime())
            val pill = next?.let { (entry, minutesLeft) ->
                CarPrayerPill(
                    name = if (isThai) entry.key.thLabel else entry.key.enLabel,
                    countdown = CarPrayerTimesView.countdown(minutesLeft, isThai),
                    time = entry.timeText,
                    nextKey = entry.key,
                    entries = entries,
                    nowMinutes = nowMinutes
                )
            }
            val emptyLabel = if (ambient.isLoading) {
                if (isThai) "กำลังโหลด…" else "Loading…"
            } else {
                if (isThai) "แตะเพื่อโหลด" else "Tap to load"
            }
            carHome.bindPrayer(pill, emptyLabel)

            if (isCarPrayerOpen) {
                carPrayer.bind(
                    entries = entries,
                    nextKey = next?.first?.key,
                    nowMinutes = nowMinutes,
                    isThai = isThai,
                    subtitle = listOf(date, ambient.hijriDateLabel, ambient.locationLabel)
                        .filter { it.isNotBlank() }
                        .joinToString(" · "),
                    clock = clock,
                    qibla = AmbientDashboardRepository.formatQiblaLabel(
                        ambient.latitude,
                        ambient.longitude,
                        isThai
                    )
                )
            }
        }

        private fun updateHomeTelemetryUi(ambient: AmbientDashboardState) {
            if (!::carHome.isInitialized) return
            homeAmbient = ambient
            val isThai = DashBridgeController.uiState.value.language == AppLanguage.TH
            // Say so when prayer times are for the fallback city rather than where the car is.
            val fallback = if (ambient.locationSource == LocationSourceKind.DEFAULT_FALLBACK) {
                if (isThai) "ตำแหน่งเริ่มต้น" else "Default location"
            } else {
                ""
            }
            carHome.bindPlace(
                place = listOf(ambient.hijriDateLabel, ambient.locationLabel, fallback)
                    .filter { it.isNotBlank() }
                    .joinToString(" · "),
                temperature = ambient.temperatureC?.let { "${it.roundToInt()}°" } ?: "--°",
                air = "PM2.5 ${ambient.pm25?.roundToInt() ?: "--"}"
            )
            carHome.bindTiles(isThai)
            updateHomeQiblaOverlay(QiblaHeadingTracker.state.value, ambient)
            updateHomeClockAndCountdown()
        }

        private fun updateHomeQuranCard(quranState: QuranUiState) {
            if (!::homeQuranFullArabicText.isInitialized) return
            val isThai = DashBridgeController.uiState.value.language == AppLanguage.TH
            ensureCarAyahDetails(quranState)
            // What is not drawn here is left out, so that it does not redraw the page.
            val drawn = listOf(
                quranState.copy(isLoading = false, isOfflinePackReady = false, errorMessage = null),
                isThai,
                isCarQuranBookmarksOpen
            )
            if (drawn == shownQuranCard) return
            shownQuranCard = drawn
            val ayah = quranState.ayah
            val isBookmarked = quranState.isBookmarked()

            val translation = if (isThai) ayah.translationTh else ayah.translationEn
            dailyAyahLabel = (if (isThai) "อายะฮ์ประจำวัน" else "Daily Ayah") +
                " · ${ayah.surahNameEn} ${ayah.verseKey}"
            carHome.bindAyah(
                title = dailyAyahLabel,
                arabic = ayah.arabicUthmani,
                translation = translation,
                playing = quranState.isPlayingAudio
            )

            homeQuranAyahSubtitle.text = dailyAyahLabel
            homeQuranFullArabicText.text = ayah.arabicUthmani
            homeQuranFullTranslationText.text = translation
            homeQuranFullWordsTitleText.text = if (isThai) {
                "คำต่อคำ"
            } else {
                "Word by Word"
            }
            populateCarWordChips(quranState, isThai)
            val thaiCommentary = if (isThai) {
                TafsirRepository.thaiCommentary(context, ayah.verseKey)
            } else {
                null
            }
            homeQuranFullTafsirTitleText.text = when {
                thaiCommentary != null -> thaiCommentary.title
                isThai -> "ตัฟซีร อิบนุกะษีร (ภาษาอังกฤษ)"
                else -> "Tafsir Ibn Kathir (English)"
            }
            homeQuranFullTafsirText.text = when {
                thaiCommentary != null -> thaiCommentary.body
                quranState.isTafsirLoading ->
                    stringsFor(DashBridgeController.uiState.value.language).tafsirLoadingLabel
                !quranState.tafsirText.isNullOrBlank() -> formatMixedTafsirText(quranState.tafsirText)
                else -> if (isThai) "ไม่สามารถโหลดตัฟซีรได้ในขณะนี้" else "Tafsir unavailable right now"
            }
            if (::homeCarTafsirRetryBtn.isInitialized) {
                homeCarTafsirRetryBtn.text = if (isThai) "ลองโหลดใหม่" else "Retry"
                homeCarTafsirRetryBtn.visibility = if (
                    thaiCommentary == null && !quranState.isTafsirLoading && quranState.tafsirText.isNullOrBlank()
                ) View.VISIBLE else View.GONE
            }
            val heartIcon = if (isBookmarked) {
                R.drawable.ic_car_heart_filled
            } else {
                R.drawable.ic_car_heart_outline
            }
            homeQuranFullHeartBtn.setImageDrawable(ContextCompat.getDrawable(context, heartIcon))

            if (::homeQuranFullBookmarksToggleBtn.isInitialized) {
                val count = quranState.bookmarks.size
                homeQuranFullBookmarksToggleBtn.visibility = if (count > 0) View.VISIBLE else View.GONE
                homeQuranFullBookmarksToggleBtn.text = homeQuranFullBookmarksToggleBtn.iconLabel(
                    R.drawable.ic_car_heart_filled,
                    "$count"
                )
            }
            if (::homeQuranBookmarksBar.isInitialized) {
                val showBar = isCarQuranBookmarksOpen && quranState.bookmarks.isNotEmpty()
                homeQuranBookmarksBar.visibility = if (showBar) View.VISIBLE else View.GONE
                homeQuranBookmarksRow.removeAllViews()
                if (showBar) {
                    quranState.bookmarks.forEach { saved ->
                        val pill = context.carButton("${saved.surahNameEn} ${saved.verseKey}") {
                            QuranRepository.selectAyah(context.applicationContext, saved)
                            isCarQuranBookmarksOpen = false
                            updateHomeQuranCard(QuranRepository.state.value)
                        }
                        styleChoice(pill, saved.verseKey == ayah.verseKey)
                        pill.text = pill.iconLabel(R.drawable.ic_car_heart_filled, pill.text.toString())
                        pill.gapAfter()
                        homeQuranBookmarksRow.addView(pill)
                    }
                }
            }

            homeQuranFullAyahBottomBar.render(
                title = "${ayah.surahNameEn} ${ayah.verseKey}",
                playing = quranState.isPlayingAudio,
                playLabel = if (isThai) "ฟัง" else "Listen",
                stopLabel = if (isThai) "หยุด" else "Stop"
            )
        }

        private fun formatMixedTafsirText(raw: String): CharSequence {
            if (raw.none { it in '\u0600'..'\u06FF' }) return raw
            val sb = SpannableStringBuilder()
            val lines = raw.split('\n')
            lines.forEachIndexed { idx, line ->
                val arabicCount = line.count { it in '\u0600'..'\u06FF' }
                val latinCount = line.count { it in 'A'..'Z' || it in 'a'..'z' }
                val isArabicLine = arabicCount > 0 && arabicCount >= latinCount
                val start = sb.length
                if (isArabicLine) {
                    sb.append('\u200F')
                }
                sb.append(line)
                val end = sb.length
                if (isArabicLine && end > start) {
                    sb.setSpan(
                        AlignmentSpan.Standard(Layout.Alignment.ALIGN_NORMAL),
                        start,
                        end,
                        Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
                    )
                }
                if (idx < lines.lastIndex) {
                    sb.append('\n')
                }
            }
            return sb
        }

        private fun populateCarWordChips(quranState: QuranUiState, isThai: Boolean) {
            if (!::homeQuranFullWordsContainer.isInitialized) return
            homeQuranFullWordsContainer.removeAllViews()
            if (quranState.isWordsLoading) {
                val loadingText = TextView(context).apply {
                    text = if (isThai) "กำลังโหลดคำต่อคำ..." else "Loading word-by-word..."
                    textSize = 16f
                    typeface = fontRegular
                    setTextColor(Color.parseColor("#A1A1A8"))
                }
                homeQuranFullWordsContainer.addView(loadingText)
                return
            }
            if (quranState.words.isEmpty()) return

            val containerW = homeQuranFullWordsContainer.width.takeIf { it > 0 }
                ?: (if (::rootContainer.isInitialized && rootContainer.width > 0) rootContainer.width - dp(96) else dp(760))
                    .coerceAtLeast(dp(320))
            val gap = dp(8)

            fun newRtlRow(): LinearLayout {
                return LinearLayout(context).apply {
                    orientation = LinearLayout.HORIZONTAL
                    layoutDirection = View.LAYOUT_DIRECTION_RTL
                    gravity = Gravity.START or Gravity.CENTER_VERTICAL
                    layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    ).apply {
                        bottomMargin = dp(8)
                    }
                }
            }

            var currentRow = newRtlRow()
            var usedWidth = 0
            homeQuranFullWordsContainer.addView(currentRow)

            quranState.words.forEach { word ->
                val chip = LinearLayout(context).apply {
                    orientation = LinearLayout.VERTICAL
                    gravity = Gravity.END
                    setPadding(dp(12), dp(8), dp(12), dp(8))
                    background = GradientDrawable().apply {
                        setColor(Color.parseColor("#0E0E10"))
                        cornerRadius = dp(12).toFloat()
                        setStroke(dp(1), Color.parseColor("#1B1B1F"))
                    }
                }
                val arTxt = TextView(context).apply {
                    text = word.arabic
                    textSize = 26f
                    typeface = fontAmiriRegular
                    layoutDirection = View.LAYOUT_DIRECTION_LTR
                    textAlignment = View.TEXT_ALIGNMENT_GRAVITY
                    gravity = Gravity.RIGHT
                    textDirection = View.TEXT_DIRECTION_RTL
                    setTextColor(Color.parseColor("#E4E4E8"))
                    layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    )
                }
                val trTxt = TextView(context).apply {
                    text = word.transliteration
                    textSize = 16f
                    typeface = fontRegular
                    gravity = Gravity.CENTER
                    setTextColor(Color.parseColor("#B4B5BB"))
                }
                val meanTxt = TextView(context).apply {
                    text = word.translation
                    textSize = 16f
                    typeface = fontRegular
                    gravity = Gravity.CENTER
                    setTextColor(Color.parseColor("#C9C9CF"))
                }
                chip.addView(arTxt)
                if (word.transliteration.isNotBlank()) chip.addView(trTxt)
                if (word.translation.isNotBlank()) chip.addView(meanTxt)

                chip.measure(
                    View.MeasureSpec.makeMeasureSpec(containerW, View.MeasureSpec.AT_MOST),
                    View.MeasureSpec.UNSPECIFIED
                )
                val chipW = chip.measuredWidth.coerceAtMost(containerW)
                if (usedWidth > 0 && usedWidth + gap + chipW > containerW) {
                    currentRow = newRtlRow()
                    usedWidth = 0
                    homeQuranFullWordsContainer.addView(currentRow)
                }
                val lp = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply {
                    if (usedWidth > 0) marginStart = gap
                }
                chip.layoutParams = lp
                currentRow.addView(chip)
                usedWidth += (if (usedWidth > 0) gap else 0) + chipW
            }
        }

        /** Fetches what the reading page shows for this Ayah and does not have yet. */
        private fun ensureCarAyahDetails(state: QuranUiState = QuranRepository.state.value) {
            if (!isCarQuranFullscreen || isCarQuranSurahTab) return
            val app = context.applicationContext
            val verseKey = state.ayah.verseKey
            if (state.wordsVerseKey != verseKey && !state.isWordsLoading) {
                scope?.launch { QuranRepository.ensureWords(verseKey, app) }
            }
            if (state.tafsirVerseKey != verseKey && !state.isTafsirLoading) {
                scope?.launch { ensureCarTafsir(verseKey) }
            }
        }

        private suspend fun ensureCarTafsir(verseKey: String) {
            val isThai = DashBridgeController.uiState.value.language == AppLanguage.TH
            if (isThai && TafsirRepository.thaiCommentary(context, verseKey) != null) return
            QuranRepository.ensureTafsir(verseKey, context.applicationContext)
        }

        private fun updateHomeQuranFullscreenVisibility() {
            if (!::homeQuranFullscreenOverlay.isInitialized) return
            homeQuranFullscreenOverlay.visibility = if (isCarQuranFullscreen) View.VISIBLE else View.GONE
            if (::homeQuranFullScroll.isInitialized && !isCarQuranFullscreen) isCarQuranBookmarksOpen = false
            ensureCarAyahDetails()
            updateNavBarVisibility()
        }

        private fun openCarQiblaOverlay() {
            if (!::homeQiblaOverlay.isInitialized) return
            if (!isCarQiblaOpen) {
                isCarQiblaOpen = true
                QiblaHeadingTracker.start(context.applicationContext)
            }
            homeQiblaOverlay.visibility = View.VISIBLE
            updateHomeQiblaOverlay(QiblaHeadingTracker.state.value, AmbientDashboardRepository.state.value)
            updateNavBarVisibility()
        }

        private fun closeCarQiblaOverlay() {
            if (!::homeQiblaOverlay.isInitialized) return
            if (isCarQiblaOpen) {
                isCarQiblaOpen = false
                QiblaHeadingTracker.stop()
            }
            homeQiblaOverlay.visibility = View.GONE
            updateNavBarVisibility()
        }

        private fun updateHomeQiblaOverlay(
            headingState: QiblaHeadingState,
            ambient: AmbientDashboardState
        ) {
            if (!::homeQiblaOverlay.isInitialized || !isCarQiblaOpen) return
            val isThai = DashBridgeController.uiState.value.language == AppLanguage.TH
            val qiblaTrueDeg = AmbientDashboardRepository.computeQiblaBearingDegrees(
                ambient.latitude,
                ambient.longitude
            )
            val turnDeg = QiblaHeadingTracker.signedTurnAngle(qiblaTrueDeg, headingState.headingDegrees)
            val distanceKm = QiblaHeadingTracker.distanceToKaabaKm(ambient.latitude, ambient.longitude)
            val aligned = kotlin.math.abs(turnDeg) <= 8

            homeQiblaTitleText.showText(if (isThai) "ทิศกิบลัต" else "Qibla")
            homeQiblaGuidanceText.showText(QiblaHeadingTracker.formatTurnGuidance(turnDeg, isThai))
            homeQiblaGuidanceText.setTextColor(
                Color.parseColor(if (aligned) "#3A3A41" else "#B4B5BB")
            )
            val srcText = when (headingState.source) {
                HeadingSource.GPS_CAR_COURSE ->
                    if (isThai) "อ้างอิง GPS ทิศขับขี่ (${headingState.speedKmh.roundToInt()} km/h)" else "GPS Course (${headingState.speedKmh.roundToInt()} km/h)"
                HeadingSource.COMPASS_SENSOR ->
                    if (isThai) "เข็มทิศสด (เหมือน Google Maps)" else "Live Compass"
                HeadingSource.MANUAL_CAR_HEADING ->
                    if (isThai) "ตั้งทิศหน้ารถเอง" else "Manual Heading"
            }
            homeQiblaMetaText.showText(
                if (isThai) {
                    "$srcText\n${ambient.locationLabel} · ห่างมักกะฮ์ ~$distanceKm กม."
                } else {
                    "$srcText\n${ambient.locationLabel} · Makkah ~$distanceKm km"
                }
            )
            if (::homeQiblaHintText.isInitialized) {
                homeQiblaHintText.showText(
                    if (isThai) {
                        "ด้านบนจอคือด้านหน้ารถ · รถวิ่งใช้ GPS อัตโนมัติ, รถจอดใช้เข็มทิศหรือเลือกทิศหน้ารถด้านบน"
                    } else {
                        "Top of screen = front of car · Uses GPS course while moving, compass or manual preset when parked"
                    }
                )
            }
            homeQiblaAutoBtn.showText(if (isThai) "อัตโนมัติ" else "Auto")
            styleChoice(homeQiblaAutoBtn, headingState.manualHeadingDegrees == null)
            homeQiblaCompassView.bind(
                qiblaTrueDeg = qiblaTrueDeg,
                headingDeg = headingState.headingDegrees,
                turnDeg = turnDeg,
                isThai = isThai
            )
        }

        /** Large Qur'an controls on the bottom edge of the car screen, within easy reach. */
        private fun buildSurahMiniBar(): CarQuranPlayerBar {
            val app = context.applicationContext
            val actions = object : CarQuranPlayerBar.Actions {
                override fun previous() = QuranSurahRepository.playPreviousSurah(app)
                override fun playPause() = QuranSurahRepository.togglePauseResume(app)
                override fun next() = QuranSurahRepository.playNextSurah(app)
                override fun fullscreen() = setCarSurahKaraokeVisible(true)
                override fun close() = QuranSurahRepository.stopPlayback()
                override fun openList() = openCarQuranReader(surahTab = true)
                override fun random() = QuranSurahRepository.playRandomAyah(app)
                override fun start() = QuranSurahRepository.togglePlayPauseHome(app)
                override fun alKahf() = QuranSurahRepository.playOrToggleSurah(
                    app,
                    QuranSurahUiState.SURAH_AL_KAHF_NUMBER
                )
            }
            return CarQuranPlayerBar(context, actions).apply {
                layoutParams = FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    dp(96),
                    Gravity.BOTTOM
                )
                visibility = View.GONE
            }
        }

        private fun surahMiniBarReserve(): Int =
            if (::carSurahMiniBar.isInitialized && carSurahMiniBar.visibility == View.VISIBLE) {
                carPlayerBarHeight() + dp(2 * CarPage.GAP)
            } else {
                0
            }

        /** The bar sits beside the menu, lined up with the Home blocks when those show. */
        private fun positionSurahMiniBar() {
            if (!::carSurahMiniBar.isInitialized || !::homeRail.isInitialized) return
            val lp = carSurahMiniBar.layoutParams as? FrameLayout.LayoutParams ?: return
            val onHome = DashBridgeController.uiState.value.mode == DashMode.HOME
            val besideHomeRail = onHome && topPageCloser() == null
            val edge = if (besideHomeRail) homeEdge() else dp(CarPage.EDGE)
            val rail = visibleRailWidth()
            val left = edge + if (carRailOnLeft) rail else 0
            val right = edge + if (carRailOnLeft) 0 else rail
            val height = carPlayerBarHeight()
            val bottom = dp(if (besideHomeRail) 4 else CarPage.BOTTOM)
            if (lp.leftMargin != left || lp.rightMargin != right || lp.height != height ||
                lp.bottomMargin != bottom
            ) {
                lp.setMargins(left, 0, right, bottom)
                lp.height = height
                carSurahMiniBar.layoutParams = lp
            }
        }

        private fun updateSurahMiniBar() {
            if (!::carSurahMiniBar.isInitialized) return
            val state = lastSurahUi
            val surah = state.playingSurahNumber?.let { num -> state.surahs.firstOrNull { it.number == num } }
            val mode = DashBridgeController.uiState.value.mode
            val onHome = mode == DashMode.HOME
            val asks = pageStack.showing().map { it.miniPlayer() }
            // On Home the bar also stays while idle, so a Surah can be started from it.
            val idleOnHome = onHome && asks.all { it == MiniPlayer.KEEP }
            val show = (surah != null || idleOnHome) && MiniPlayer.HIDE !in asks &&
                !(mode == DashMode.BROWSER && customView != null)
            val target = if (show) View.VISIBLE else View.GONE
            val changed = carSurahMiniBar.visibility != target
            carSurahMiniBar.visibility = target

            val now = ZonedDateTime.now()
            lastKahfWindow = QuranSurahUiState.isFridayKahfWindow(now)
            if (show) {
                val isThai = DashBridgeController.uiState.value.language == AppLanguage.TH
                val reciter = state.playingReciter ?: state.activeReciter
                val reciterName = if (isThai) reciter.nameTh else reciter.nameEn
                val sec = (state.positionMs / 1000).coerceAtLeast(0)
                val time = String.format(Locale.US, "%02d:%02d", sec / 60, sec % 60)
                carSurahMiniBar.render(
                    CarQuranPlayerBar.Model(
                        title = if (surah != null) {
                            "${surah.number} · ${surah.nameSimple}"
                        } else {
                            if (isThai) "อัลกุรอาน 114 ซูเราะฮ์" else "114 Surahs"
                        },
                        subtitle = listOfNotNull(
                            surah?.let { playingAyahNumber(it.number, reciter.id, state) }
                                ?.let { if (isThai) "อายะฮ์ $it" else "Ayah $it" },
                            when {
                            surah == null ->
                                "$reciterName · " + (if (isThai) "ออฟไลน์" else "Offline") +
                                    " ${state.downloadedSurahs.size}/114"
                            state.isPaused -> if (isThai) "พักไว้ · $time" else "Paused · $time"
                            state.isPlayingOfflineFile ->
                                "$reciterName · " + (if (isThai) "ออฟไลน์" else "Offline") + " · $time"
                            else -> "$reciterName · $time"
                            }
                        ).joinToString(" · "),
                        hasSurah = surah != null,
                        paused = state.isPaused,
                        progress = state.durationMs.takeIf { surah != null && it > 0 }
                            ?.let { state.positionMs.toFloat() / it },
                        showKahf = surah == null && lastKahfWindow,
                        mirrored = carRailOnLeft && onHome,
                        compact = carLayoutCompact,
                        isThai = isThai
                    )
                )
            }
            positionSurahMiniBar()
            if (changed) {
                updateBottomBarLayout()
            }
        }

        /** The Ayah now being recited, when this Surah's timings are loaded. */
        private fun playingAyahNumber(surah: Int, reciterId: String, state: QuranSurahUiState): Int? {
            val data = QuranKaraokeSyncRepository.data.value
            if (data.surahNumber != surah || data.reciterId != reciterId || !data.hasExactTimings ||
                state.positionMs <= 0
            ) {
                return null
            }
            val pointer = QuranKaraokeSyncRepository.resolvePointer(data, state.positionMs, state.durationMs)
            if (pointer.isBismillahIntro) return null
            return data.verses.getOrNull(pointer.activeVerseIndex)?.verseNumber
        }

        /** Downloading all 114 takes much data, so the first tap only asks. */
        private val disarmDownloadAll = Runnable {
            downloadAllArmed = false
            updateHomeSurahUi(QuranSurahRepository.state.value)
        }

        /** Downloading everything takes a second tap, as it uses much data. */
        private fun onDownloadAllPressed() {
            val confirmed = downloadAllArmed
            homeCarDownloadAllBtn.removeCallbacks(disarmDownloadAll)
            downloadAllArmed = false
            when {
                QuranSurahRepository.state.value.isDownloadingAll -> QuranSurahRepository.cancelAllDownloads()
                confirmed -> QuranSurahRepository.downloadAllSurahs(context.applicationContext)
                else -> {
                    downloadAllArmed = true
                    homeCarDownloadAllBtn.postDelayed(disarmDownloadAll, 5_000)
                }
            }
            updateHomeSurahUi(QuranSurahRepository.state.value)
        }

        private fun updateHomeSurahUi(surahState: QuranSurahUiState) {
            if (!::homeQuranFullAyahBody.isInitialized) return
            lastSurahUi = surahState
            updateSurahMiniBar()
            val isThai = DashBridgeController.uiState.value.language == AppLanguage.TH
            val playingSurah = surahState.playingSurahNumber?.let { num ->
                surahState.surahs.firstOrNull { it.number == num }
            }
            val reciterName = if (isThai) surahState.activeReciter.nameTh else surahState.activeReciter.nameEn

            if (isCarSurahKaraokeOpen) {
                if (playingSurah == null) {
                    setCarSurahKaraokeVisible(false)
                } else if (::carSurahKaraokeOverlay.isInitialized) {
                    val reciter = surahState.playingReciter ?: surahState.activeReciter
                    QuranKaraokeSyncRepository.ensureLoaded(
                        context.applicationContext,
                        playingSurah.number,
                        reciter
                    )
                    carSurahKaraokeOverlay.bind(
                        surahState = surahState,
                        karaokeData = QuranKaraokeSyncRepository.data.value,
                        isThai = isThai
                    )
                }
            }

            ensureCarAyahDetails()

            if (surahState.isDownloadingAll) downloadAllArmed = false
            val controls = SurahControls(
                isThai = isThai,
                surahTab = isCarQuranSurahTab,
                offlineOnly = isCarSurahOfflineOnly,
                downloaded = surahState.downloadedSurahs.size,
                downloadingAll = surahState.isDownloadingAll,
                armed = downloadAllArmed,
                reciter = reciterName
            )
            if (controls != shownSurahControls) {
                shownSurahControls = controls
                renderSurahControls(controls)
            }

            val visibleList = if (isCarSurahOfflineOnly) {
                surahState.surahs.filter { it.number in surahState.downloadedSurahs }
            } else {
                surahState.surahs
            }
            bindCarRecents(surahState, isThai)
            carSurahAdapter?.submit(visibleList, surahState, isThai)
        }

        private fun renderSurahControls(controls: SurahControls) {
            val isThai = controls.isThai
            val surahTab = controls.surahTab
            homeQuranFullAyahBody.isVisible = !surahTab
            homeQuranFullSurahBody.isVisible = surahTab
            homeQuranFullHeartBtn.isVisible = !surahTab
            homeQuranAyahSubtitle.isVisible = !surahTab
            homeQuranSearchBtn.isVisible = surahTab
            homeQuranFavoritesBtn.isVisible = surahTab

            homeQuranFullHeaderTitle.text = if (isThai) "อัลกุรอาน" else "Qur'an"
            homeQuranFullAyahTabBtn.text = if (isThai) "อายะฮ์" else "Ayah"
            styleChoice(homeQuranFullAyahTabBtn, !surahTab)
            homeQuranFullSurahTabBtn.text = if (isThai) "114 ซูเราะฮ์" else "114 Surahs"
            styleChoice(homeQuranFullSurahTabBtn, surahTab)
            homeQuranSearchBtn.text = if (isThai) "ค้นหา 1:1" else "Find 1:1"
            homeQuranFavoritesBtn.text = homeQuranFavoritesBtn.iconLabel(
                R.drawable.ic_car_heart_filled,
                if (isThai) "ที่ชอบ" else "Favourites"
            )
            homeCarReciterBtn.text = homeCarReciterBtn.iconLabel(
                R.drawable.ic_car_arrow_drop_down,
                controls.reciter,
                trailing = true
            )

            val offline = controls.downloaded
            homeCarSurahFilterBtn.text = if (controls.offlineOnly) {
                if (isThai) "ออฟไลน์ ($offline)" else "Offline ($offline)"
            } else {
                if (isThai) "ทั้งหมด 114 · ออฟไลน์ $offline" else "All 114 · Offline $offline"
            }
            styleChoice(homeCarSurahFilterBtn, controls.offlineOnly)
            homeCarDownloadAllBtn.text = when {
                controls.armed ->
                    if (isThai) "แตะอีกครั้งเพื่อโหลด (ใช้เน็ตมาก)" else "Tap again to download (uses much data)"
                controls.downloadingAll ->
                    if (isThai) "กำลังโหลด $offline/114 · ยกเลิก" else "Downloading $offline/114 · Cancel"
                else -> if (isThai) "โหลดเก็บออฟไลน์" else "Download All"
            }
        }

        private inner class CarSurahAdapter : BaseAdapter() {
            private var items: List<QuranSurahInfo> = emptyList()
            private var state: QuranSurahUiState = QuranSurahUiState()
            private var isThai: Boolean = true
            private var drawn: List<Any?>? = null

            fun submit(newItems: List<QuranSurahInfo>, newState: QuranSurahUiState, thai: Boolean) {
                // Everything a row reads. A row that reads something new adds it here.
                val wanted = listOf(
                    newItems, newState.playingSurahNumber, newState.playingReciterId,
                    newState.selectedReciterId, newState.isPaused, newState.downloadedSurahs,
                    newState.downloadingProgress, thai
                )
                if (wanted == drawn) return
                drawn = wanted
                items = newItems
                state = newState
                isThai = thai
                notifyDataSetChanged()
            }

            override fun getCount(): Int = items.size
            override fun getItem(position: Int): QuranSurahInfo = items[position]
            override fun getItemId(position: Int): Long = items[position].number.toLong()

            override fun getView(position: Int, convertView: View?, parent: ViewGroup?): View {
                val holder: CarSurahViewHolder
                val rowView: LinearLayout
                if (convertView is LinearLayout && convertView.tag is CarSurahViewHolder) {
                    rowView = convertView
                    holder = convertView.tag as CarSurahViewHolder
                } else {
                    rowView = LinearLayout(context).apply {
                        orientation = LinearLayout.HORIZONTAL
                        gravity = Gravity.CENTER_VERTICAL
                        setPadding(dp(12), dp(8), dp(12), dp(8))
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT
                        )
                    }
                    val numBadge = TextView(context).apply {
                        textSize = 16f
                        typeface = fontBold
                        gravity = Gravity.CENTER
                        layoutParams = LinearLayout.LayoutParams(dp(38), dp(38)).apply {
                            marginEnd = dp(10)
                        }
                    }
                    val metaCol = LinearLayout(context).apply {
                        orientation = LinearLayout.VERTICAL
                        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                    }
                    val titleText = TextView(context).apply {
                        textSize = 17.5f
                        typeface = fontSemiBold
                        setTextColor(Color.parseColor("#E4E4E8"))
                        maxLines = 1
                        ellipsize = TextUtils.TruncateAt.END
                    }
                    val subText = TextView(context).apply {
                        textSize = CarPage.SECONDARY_SP
                        typeface = fontRegular
                        maxLines = 1
                        ellipsize = TextUtils.TruncateAt.END
                    }
                    // Only as wide as its words, so that the marks sit beside them.
                    fun wrapped() = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    )
                    metaCol.addView(titleText, wrapped())
                    metaCol.addView(subText, wrapped())

                    val arabicNameText = TextView(context).apply {
                        textSize = 29f
                        typeface = fontAmiriRegular
                        layoutDirection = View.LAYOUT_DIRECTION_LTR
                        textAlignment = View.TEXT_ALIGNMENT_GRAVITY
                        gravity = Gravity.RIGHT
                        textDirection = View.TEXT_DIRECTION_RTL
                        setTextColor(Color.parseColor("#E4E4E8"))
                        setPadding(dp(8), 0, dp(10), 0)
                    }
                    val tafsirBtn = context.carButton("ตัฟซีร") {}.apply {
                        gapAfter()
                        isFocusable = false
                    }
                    val downloadBtn = context.carKey(R.drawable.ic_car_download, "Download") {}
                    downloadBtn.gapAfter()
                    val playBtn = context.carKey(R.drawable.ic_car_speak, "Play") {}
                    playBtn.setColorFilter(CarPalette.HIGHLIGHT)

                    rowView.addView(numBadge)
                    rowView.addView(metaCol)
                    rowView.addView(arabicNameText)
                    rowView.addView(tafsirBtn)
                    rowView.addView(downloadBtn)
                    rowView.addView(playBtn)

                    holder = CarSurahViewHolder(numBadge, titleText, subText, arabicNameText, tafsirBtn, downloadBtn, playBtn)
                    rowView.tag = holder
                }

                val surah = items[position]
                val isCurrent = state.playingSurahNumber == surah.number &&
                    state.playingReciterId == state.selectedReciterId
                val isPausedNow = isCurrent && state.isPaused
                val isDownloaded = surah.number in state.downloadedSurahs
                val pct = state.downloadingProgress[surah.number]

                rowView.background = rowView.roundedFill(
                    if (isCurrent) CarPalette.KEY else CarPalette.CARD,
                    14,
                    when {
                        isPausedNow -> CarPalette.HIGHLIGHT
                        isCurrent -> CarPalette.TEXT
                        else -> CarPalette.LINE
                    }
                )

                holder.numBadge.text = "${surah.number}"
                holder.numBadge.setTextColor(CarPalette.TEXT)

                holder.titleText.text = surah.nameSimple
                // A downloaded Surah shows a green mark; deleting is left to the phone.
                holder.titleText.setCompoundDrawablesRelativeWithIntrinsicBounds(
                    null,
                    null,
                    if (isDownloaded) {
                        ContextCompat.getDrawable(context, R.drawable.ic_car_check)?.mutate()?.apply {
                            setTint(Color.parseColor("#22C55E"))
                        }
                    } else null,
                    null
                )
                holder.titleText.compoundDrawablePadding = dp(6)
                holder.subText.text = when {
                    isPausedNow -> if (isThai) "พักไว้ (แตะเพื่อเล่นต่อ)" else "Paused (tap to resume)"
                    pct != null -> "$pct%"
                    else -> surah.meaningEn
                }
                holder.subText.setTextColor(CarPalette.MUTED)
                holder.subText.setCompoundDrawablesRelativeWithIntrinsicBounds(
                    0,
                    0,
                    if (surah.isMadani) R.drawable.ic_madinah else R.drawable.ic_makkah,
                    0
                )
                holder.subText.compoundDrawablePadding = dp(6)
                holder.arabicNameText.text = surah.nameArabic
                holder.tafsirBtn.text = if (isThai) "ตัฟซีร" else "Tafsir"
                holder.tafsirBtn.visibility =
                    if (TafsirRepository.hasSurah(context, surah.number)) View.VISIBLE else View.GONE
                holder.tafsirBtn.setOnClickListener { openCarTafsir(surah.number) }

                holder.downloadBtn.visibility = if (isDownloaded) View.GONE else View.VISIBLE
                holder.downloadBtn.setOnClickListener {
                    if (pct == null) {
                        QuranSurahRepository.downloadSurah(context.applicationContext, surah.number)
                    }
                }

                holder.playBtn.setImageDrawable(
                    ContextCompat.getDrawable(
                        context,
                        if (isCurrent && !isPausedNow) R.drawable.ic_car_stop_audio else R.drawable.ic_car_speak
                    )
                )
                // Tapping the row plays; the key shows only to stop or resume what is playing.
                holder.playBtn.visibility = if (isCurrent) View.VISIBLE else View.GONE
                holder.playBtn.setOnClickListener {
                    QuranSurahRepository.playOrToggleSurah(context.applicationContext, surah.number)
                }
                rowView.setOnClickListener {
                    // Tapping a Surah goes into it, reading it if it was not already.
                    if (!isCurrent || isPausedNow) {
                        QuranSurahRepository.playOrToggleSurah(context.applicationContext, surah.number)
                    }
                    setCarSurahKaraokeVisible(true)
                }

                return rowView
            }
        }

        /** "Recently played": up to five keys in one row that scrolls sideways. */
        private fun buildCarRecents(): View {
            val box = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                visibility = View.GONE
                setPadding(0, 0, 0, dp(8))
            }
            carRecentsTitle = TextView(context).apply {
                textSize = CarPage.SECONDARY_SP
                typeface = fontSemiBold
                setTextColor(CarPalette.MUTED)
                setPadding(dp(4), 0, 0, dp(6))
            }
            box.addView(carRecentsTitle)
            carRecentKeys.clear()
            shownRecents = null
            val row = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }
            repeat(5) {
                val key = context.carButton("") {}
                key.gapAfter()
                carRecentKeys.add(key)
                row.addView(key)
            }
            carRecentsScroll = HorizontalScrollView(context).apply {
                isHorizontalScrollBarEnabled = false
                addView(row)
            }
            box.addView(carRecentsScroll)
            carRecentsBox = box
            // The list sizes a header from a wrapper it can measure even while the box is hidden.
            return FrameLayout(context).apply { addView(box) }
        }

        private fun bindCarRecents(surahState: QuranSurahUiState, isThai: Boolean) {
            val box = carRecentsBox ?: return
            val recents = surahState.recents
            val drawn = listOf(recents, surahState.surahs, isThai)
            if (drawn == shownRecents) return
            shownRecents = drawn
            box.visibility = if (recents.isEmpty()) View.GONE else View.VISIBLE
            carRecentsTitle?.text = if (isThai) "ฟังล่าสุด" else "Recently played"
            carRecentKeys.forEachIndexed { index, key ->
                val recent = recents.getOrNull(index)
                key.visibility = if (recent == null) View.GONE else View.VISIBLE
                if (recent == null) return@forEachIndexed
                val name = surahState.surahs.firstOrNull { it.number == recent.surahNumber }?.nameSimple.orEmpty()
                key.text = "${recent.surahNumber}. $name · ${recent.positionLabel}"
                key.setOnClickListener {
                    QuranSurahRepository.resumeRecent(context.applicationContext, recent)
                    setCarSurahKaraokeVisible(true)
                }
            }
        }

        private fun selectedDua() =
            DuaRepository.items.firstOrNull { it.id == selectedDuaId } ?: DuaRepository.items.first()

        /** A small screen has no height for a header row, so the title joins the choices. */
        private fun shapeHomeDuaCard() {
            homeDuaHeader.visibility = if (carLayoutCompact) View.GONE else View.VISIBLE
            homeDuaRowTitle.visibility = if (carLayoutCompact) View.VISIBLE else View.GONE
        }

        private fun updateHomeDuaCard() {
            if (!::homeDuaTabsRow.isInitialized) return
            val isThai = DashBridgeController.uiState.value.language == AppLanguage.TH
            val activeDua = selectedDua()
            val isSpeaking = DuaRepository.playingDuaId.value == activeDua.id

            homeDuaTitle.showText(if (isThai) "ดุอาอ์" else "Du'a")
            homeDuaRowTitle.showText(homeDuaTitle.text)
            DuaRepository.items.forEach { dua ->
                val button = homeDuaButtons.getValue(dua.id)
                button.showText(if (isThai) dua.titleTh else dua.titleEn)
                styleChoice(button, dua.id == activeDua.id)
            }
            duaBar.render(
                title = if (isThai) activeDua.titleTh else activeDua.titleEn,
                playing = isSpeaking,
                playLabel = if (isThai) "ฟัง" else "Listen",
                stopLabel = if (isThai) "หยุด" else "Stop"
            )

            homeDuaReader.bind(
                arabicText = activeDua.arabicText,
                transliterationText = activeDua.transliteration,
                translationText = if (isThai) activeDua.translationTh else activeDua.translationEn
            )
        }

        private fun openCarKeyboard(target: CarKeyboardTarget) {
            // No typing while the video is locked for driving.
            if (!::carKeyboard.isInitialized || DrivingSafetyManager.state.value.shouldLockVideo) return
            carKeyboard.open(target, DashBridgeController.uiState.value.language == AppLanguage.TH)
        }

        private fun closeCarKeyboard() {
            if (!::carKeyboard.isInitialized || !carKeyboard.isOpen) return
            carKeyboard.close()
        }

        /** Opens the keyboard when a tap on the page lands in a text field. */
        @android.annotation.SuppressLint("ClickableViewAccessibility")
        private fun offerKeyboardOnFieldTap(view: WebView) {
            val slop = android.view.ViewConfiguration.get(view.context).scaledTouchSlop
            var downX = 0f
            var downY = 0f
            view.setOnTouchListener { _, event ->
                if (event.actionMasked == MotionEvent.ACTION_DOWN) {
                    downX = event.x
                    downY = event.y
                } else if (event.actionMasked == MotionEvent.ACTION_UP &&
                    kotlin.math.abs(event.x - downX) <= slop &&
                    kotlin.math.abs(event.y - downY) <= slop
                ) {
                    // The page moves focus after the tap has been delivered.
                    view.postDelayed({
                        view.evaluateJavascript(WebFieldTarget.KIND_SCRIPT) { raw ->
                            when (WebFieldTarget.decode(raw)) {
                                "text", "password" -> openCarKeyboard(WebFieldTarget(view))
                                "" -> if (::carKeyboard.isInitialized && carKeyboard.typesIntoWebPage) {
                                    closeCarKeyboard()
                                }
                            }
                        }
                    }, FIELD_FOCUS_DELAY_MS)
                }
                false
            }
        }

        private fun loadBrowserUrl(url: String) {
            if (!::webView.isInitialized) return
            BrowserWebViewConfig.loadUrl(
                webView = webView,
                url = url,
                isDesktopUserAgent = DashBridgeController.uiState.value.isDesktopUserAgent
            )
        }

        private fun applyUserAgent(desktop: Boolean, reloadIfChanged: Boolean) {
            if (!::webView.isInitialized) return
            BrowserWebViewConfig.applyUserAgent(webView, desktop, reloadIfChanged)
        }

        private fun updateNavBarVisibility() {
            if (!::appRail.isInitialized) return
            val mode = DashBridgeController.uiState.value.mode
            val safety = DrivingSafetyManager.state.value
            val lockedByDriving = safety.shouldLockVideo && mode == DashMode.BROWSER
            val hideForVideo = mode == DashMode.BROWSER && customView != null && !lockedByDriving
            // Home carries the menu inside its own layout.
            val show = mode != DashMode.HOME && !hideForVideo && !railHiddenByVoice
            appRail.visibility = if (show) View.VISIBLE else View.GONE
            renderRails()
            updateSurahMiniBar()
            updateBottomBarLayout()
            updateDrivingSafetyUi()
        }

        /** Keeps the menu and the player bar from covering the content. */
        private fun updateBottomBarLayout() {
            if (!::appRail.isInitialized) return
            applyHomeLayout()
            applyAppRail()

            insetPagesFromRail()

            val miniReserve = surahMiniBarReserve()
            pageStack.pages.forEach { it.reserve(miniReserve) }
            positionSurahMiniBar()

            setBottomMargin(webView, miniReserve)
            if (::carDrivingCurtain.isInitialized) {
                carDrivingCurtain.setBottomContentPadding(miniReserve)
            }
        }

        private fun setBottomMargin(view: View, bottom: Int) {
            val lp = view.layoutParams as? FrameLayout.LayoutParams ?: return
            if (lp.bottomMargin == bottom) return
            lp.bottomMargin = bottom
            view.layoutParams = lp
        }


        fun isDrivingCurtainVisible(): Boolean = drivingCurtainVisible

        fun isVoiceOverlayVisible(): Boolean = voiceOverlayVisible

        fun isSurahKaraokeOpen(): Boolean = isCarSurahKaraokeOpen

        private fun setCarSurahKaraokeVisible(visible: Boolean) {
            val surahSt = QuranSurahRepository.state.value
            val shouldShow = visible && surahSt.playingSurahNumber != null
            isCarSurahKaraokeOpen = shouldShow
            QuranSurahRepository.setKaraokePrecisionMode(shouldShow)
            if (::carSurahKaraokeOverlay.isInitialized) {
                if (shouldShow) {
                    val surahNum = surahSt.playingSurahNumber!!
                    val reciter = surahSt.playingReciter ?: surahSt.activeReciter
                    QuranKaraokeSyncRepository.ensureLoaded(
                        context.applicationContext,
                        surahNum,
                        reciter
                    )
                    carSurahKaraokeOverlay.bind(
                        surahState = surahSt,
                        karaokeData = QuranKaraokeSyncRepository.data.value,
                        isThai = DashBridgeController.uiState.value.language == AppLanguage.TH
                    )
                    carSurahKaraokeOverlay.visibility = View.VISIBLE
                } else {
                    carSurahKaraokeOverlay.visibility = View.GONE
                }
            }
            updateNavBarVisibility()
        }

        private fun seekCarKaraokeAyahStep(step: Int) {
            val surahSt = QuranSurahRepository.state.value
            val karaokeData = QuranKaraokeSyncRepository.data.value
            if (karaokeData.verses.isEmpty()) {
                if (step > 0) QuranSurahRepository.playNextSurah(context.applicationContext)
                else QuranSurahRepository.playPreviousSurah(context.applicationContext)
                return
            }
            val pointer = QuranKaraokeSyncRepository.resolvePointer(
                data = karaokeData,
                positionMs = surahSt.positionMs,
                durationMs = surahSt.durationMs
            )
            val targetIdx = pointer.activeVerseIndex + step
            val targetVerse = karaokeData.verses.getOrNull(targetIdx)
            if (targetVerse != null) {
                QuranKaraokeSyncRepository.seekMsForVerse(
                    data = karaokeData,
                    verseNumber = targetVerse.verseNumber,
                    durationMs = surahSt.durationMs
                )?.let { QuranSurahRepository.seekTo(it) }
            } else {
                if (step > 0) QuranSurahRepository.playNextSurah(context.applicationContext)
                else QuranSurahRepository.playPreviousSurah(context.applicationContext)
            }
        }

        private fun updateDrivingSafetyUi() {
            if (!::carSpeedBadge.isInitialized || !::carDrivingCurtain.isInitialized) return
            val uiState = DashBridgeController.uiState.value
            val safety = DrivingSafetyManager.state.value
            val isThai = uiState.language == AppLanguage.TH
            val mode = uiState.mode

            val shouldShowCurtain = safety.shouldLockVideo && mode == DashMode.BROWSER
            val prevCurtain = drivingCurtainVisible
            drivingCurtainVisible = shouldShowCurtain

            if (shouldShowCurtain) {
                closeCarKeyboard()
                val liveTitle = (if (::webView.isInitialized) webView.title else null)?.takeIf { it.isNotBlank() }
                carDrivingCurtain.bind(
                    safetyState = safety,
                    sourceName = "YouTube",
                    mediaTitle = liveTitle ?: "YouTube",
                    isThai = isThai
                )
                carDrivingCurtain.visibility = View.VISIBLE
            } else {
                carDrivingCurtain.visibility = View.GONE
            }

            // Show GPS Speedometer: inline inside homeTopBarRow when in HOME mode (zero overlap with Surah buttons),
            // and floating top-right badge on YouTube.
            val hideBadgeForModal = shouldShowCurtain || pageStack.showing().any { it.hidesSpeed }
            val showBadge = safety.showSpeedometer && !hideBadgeForModal
            val showInlineInHome = showBadge && mode == DashMode.HOME
            val showFloatingOverlay = showBadge && mode != DashMode.HOME

            if (::carHome.isInitialized) {
                carHome.speedBadge.visibility = if (showInlineInHome) View.VISIBLE else View.GONE
                if (showInlineInHome) {
                    carHome.speedBadge.bind(safety, isThai)
                }
            }
            carSpeedBadge.visibility = if (showFloatingOverlay) View.VISIBLE else View.GONE
            if (showFloatingOverlay) {
                carSpeedBadge.bind(safety, isThai)
            }

            // Re-sync floating dock visibility if curtain state changed during fullscreen HTML5 video
            if (prevCurtain != shouldShowCurtain && customView != null) {
                val hideForVideo = mode == DashMode.BROWSER && customView != null && !shouldShowCurtain
                val show = mode != DashMode.HOME && !hideForVideo && !railHiddenByVoice
                appRail.visibility = if (show) View.VISIBLE else View.GONE
                updateBottomBarLayout()
            }
        }

        private fun openNearbyOverlay(category: NearbyPlaceCategory, forceRefresh: Boolean = false) {
            setNearbyOverlayVisible(true)
            val amb = AmbientDashboardRepository.state.value
            scope?.launch {
                NearbyPlacesRepository.searchNearby(
                    category = category,
                    latitude = amb.latitude,
                    longitude = amb.longitude,
                    forceRefresh = forceRefresh
                )
            }
        }

        private fun setNearbyOverlayVisible(visible: Boolean) {
            nearbyOverlayOpen = visible
            if (::carNearbyOverlay.isInitialized) {
                carNearbyOverlay.visibility = if (visible) View.VISIBLE else View.GONE
                if (visible) {
                    carNearbyOverlay.bind(
                        NearbyPlacesRepository.state.value,
                        DashBridgeController.uiState.value.language == AppLanguage.TH
                    )
                }
            }
            updateNavBarVisibility()
        }

        private fun updateNightDimmerOverlay(nowMinutesOfDay: Int = LocalTime.now().let { it.hour * 60 + it.minute }) {
            if (!::carNightDimmerOverlay.isInitialized) return
            val targetAlpha = NightDimmerManager.computeOverlayAlpha(
                state = NightDimmerManager.state.value,
                nowMinutesOfDay = nowMinutesOfDay,
                prayerTimes = AmbientDashboardRepository.state.value.prayerTimes
            )
            if (targetAlpha > 0.01f) {
                carNightDimmerOverlay.alpha = targetAlpha
                carNightDimmerOverlay.visibility = View.VISIBLE
            } else {
                carNightDimmerOverlay.alpha = 0f
                carNightDimmerOverlay.visibility = View.GONE
            }
        }

        private fun buildPrayerAlertBanner(): LinearLayout {
            val container = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(12), dp(8), dp(10), dp(8))
                background = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = dp(22).toFloat()
                    setColor(Color.parseColor("#F00E0E10"))
                    setStroke(dp(2), Color.parseColor("#B4B5BB"))
                }
                elevation = dp(12).toFloat()
                layoutParams = FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.WRAP_CONTENT,
                    FrameLayout.LayoutParams.WRAP_CONTENT,
                    Gravity.TOP or Gravity.CENTER_HORIZONTAL
                ).apply {
                    setMargins(dp(16), dp(82), dp(16), 0)
                }
                visibility = View.GONE
                isClickable = true
                isFocusable = true
            }

            carPrayerAlertPill = TextView(context).apply {
                text = "เวลาละหมาด"
                setTextColor(Color.parseColor("#000000"))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
                typeface = fontBold
                isSingleLine = true
                setPadding(dp(9), dp(4), dp(9), dp(4))
                background = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = dp(12).toFloat()
                    setColor(Color.parseColor("#B4B5BB"))
                }
            }

            val textCol = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply {
                    marginStart = dp(10)
                    marginEnd = dp(12)
                }
            }

            carPrayerAlertTitle = TextView(context).apply {
                setTextColor(Color.parseColor("#E4E4E8"))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f)
                typeface = fontSemiBold
                isSingleLine = true
                ellipsize = TextUtils.TruncateAt.END
            }

            carPrayerAlertSub = TextView(context).apply {
                setTextColor(Color.parseColor("#B4B5BB"))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
                typeface = fontMedium
                isSingleLine = true
                ellipsize = TextUtils.TruncateAt.END
            }

            textCol.addView(carPrayerAlertTitle)
            textCol.addView(carPrayerAlertSub)

            carPrayerAlertDismissBtn = Button(context).apply {
                text = "ปิด"
                isAllCaps = false
                minWidth = dp(72)
                minimumWidth = dp(72)
                minHeight = dp(56)
                minimumHeight = dp(56)
                setPadding(dp(12), dp(4), dp(12), dp(4))
                setTextColor(Color.parseColor("#E4E4E8"))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
                typeface = fontSemiBold
                background = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = dp(28).toFloat()
                    setColor(Color.parseColor("#29E4E4E8"))
                    setStroke(dp(1), Color.parseColor("#44E4E4E8"))
                }
                setOnClickListener {
                    CarAutomationManager.dismissPrayerAlert()
                    carPrayerAlertBanner.visibility = View.GONE
                }
            }

            container.addView(carPrayerAlertPill)
            container.addView(textCol)
            container.addView(carPrayerAlertDismissBtn)
            return container
        }

        private fun bindPrayerAlertBanner(alert: ActivePrayerAlert?) {
            if (!::carPrayerAlertBanner.isInitialized) return
            if (alert == null) {
                carPrayerAlertBanner.visibility = View.GONE
                return
            }
            val isThai = DashBridgeController.uiState.value.language == AppLanguage.TH
            val prayerName = when (alert.prayerKey) {
                PrayerKey.FAJR -> if (isThai) "ฟัจร์ (ซุบฮิ)" else "Fajr"
                PrayerKey.SUNRISE -> if (isThai) "ชุรูก" else "Sunrise"
                PrayerKey.DHUHR -> if (isThai) "ซุฮ์ริ" else "Dhuhr"
                PrayerKey.ASR -> if (isThai) "อัสริ" else "Asr"
                PrayerKey.MAGHRIB -> if (isThai) "มัฆริบ" else "Maghrib"
                PrayerKey.ISHA -> if (isThai) "อิชาอ์" else "Isha"
            }
            carPrayerAlertPill.text = if (isThai) "ละหมาด" else "PRAYER"
            carPrayerAlertTitle.text = if (isThai) {
                "เวลาละหมาด$prayerName · ${alert.timeLabel}"
            } else {
                "$prayerName Prayer · ${alert.timeLabel}"
            }
            carPrayerAlertSub.text = when {
                alert.minutesRemaining <= 0 -> if (isThai) "เข้าเวลาละหมาดแล้ว" else "Prayer time has begun"
                isThai -> "อีก ${alert.minutesRemaining} นาที จะเข้าเวลาละหมาด"
                else -> "Starts in ${alert.minutesRemaining} min"
            }
            carPrayerAlertDismissBtn.text = if (isThai) "ปิด" else "Dismiss"
            carPrayerAlertBanner.visibility = View.VISIBLE
        }

        internal fun getRootContainerForTest(): FrameLayout = rootContainer
        internal fun getHomeViewForTest(): View = carHome
        internal fun getAppRailForTest(): View = appRail
        internal fun getWebViewForTest(): View = webView
        internal fun getSurahMiniBarForTest(): View = carSurahMiniBar
        internal fun getHomeTopBarForTest(): View = carHome.header
        internal fun getHomeRailForTest(): View = homeRail
        internal fun getPrayerTimesViewForTest(): View = carPrayer
        internal fun setRailOnLeftForTest(onLeft: Boolean) = setCarRailOnLeft(onLeft)
        internal fun setPrayerTimesVisibleForTest(visible: Boolean) = setCarPrayerTimesVisible(visible)
        internal fun getKaraokeOverlayForTest(): View = carSurahKaraokeOverlay
        internal fun openNearbyForTest() = openNearbyOverlay(NearbyPlaceCategory.MOSQUE)
        internal fun openQiblaForTest() = openCarQiblaOverlay()
        internal fun setDuaVisibleForTest(visible: Boolean) = setCarDuaVisible(visible)
        internal fun setTafsirVisibleForTest(visible: Boolean) = setCarTafsirVisible(visible)

        internal fun setFavoritesVisibleForTest(visible: Boolean) = setCarFavoritesVisible(visible)
        internal fun openQuranReaderForTest(surahTab: Boolean) = openCarQuranReader(surahTab)

        /** Shows the karaoke page with sample verses, without a playing Surah. */
        internal fun showKaraokeForTest(state: QuranSurahUiState, data: QuranKaraokeData) {
            isCarSurahKaraokeOpen = true
            carSurahKaraokeOverlay.bind(surahState = state, karaokeData = data, isThai = true)
            carSurahKaraokeOverlay.visibility = View.VISIBLE
            updateNavBarVisibility()
        }
        internal fun getFloatingSpeedBadgeForTest(): View = carSpeedBadge
        internal fun getInlineSpeedBadgeForTest(): View = carHome.speedBadge
        internal fun getPrayerAlertBannerForTest(): View = carPrayerAlertBanner
        internal fun getNearbyOverlayForTest(): View = carNearbyOverlay
        internal fun getNightDimmerForTest(): View = carNightDimmerOverlay

        internal fun setPrayerAlertForTest(alert: ActivePrayerAlert?) {
            bindPrayerAlertBanner(alert)
        }

        internal fun setNearbyOverlayForTest(state: NearbyPlacesUiState?) {
            val isThai = DashBridgeController.uiState.value.language == AppLanguage.TH
            if (state != null) {
                nearbyOverlayOpen = true
                carNearbyOverlay.visibility = View.VISIBLE
                carNearbyOverlay.bind(state, isThai)
            } else {
                nearbyOverlayOpen = false
                carNearbyOverlay.visibility = View.GONE
            }
            updateDrivingSafetyUi()
        }

        internal fun getKeyboardForTest(): CarKeyboardView = carKeyboard
        internal fun openKeyboardForTest(target: CarKeyboardTarget) = openCarKeyboard(target)

        internal fun setVoiceOverlayStateForTest(state: VoiceCommandState?) {
            if (!::carVoiceOverlay.isInitialized) return
            if (state == null || state.phase == VoicePhase.IDLE) {
                voiceOverlayVisible = false
                carVoiceOverlay.visibility = View.GONE
            } else {
                voiceOverlayVisible = true
                closeCarKeyboard()
                carVoiceOverlay.bind(state, DashBridgeController.uiState.value.language == AppLanguage.TH)
                carVoiceOverlay.visibility = View.VISIBLE
            }
            renderRails()
        }

        internal fun setDrivingCurtainForTest(
            safetyState: DrivingSafetyState?,
            sourceName: String = "",
            mediaTitle: String = ""
        ) {
            if (!::carDrivingCurtain.isInitialized) return
            if (safetyState == null) {
                drivingCurtainVisible = false
                carDrivingCurtain.visibility = View.GONE
            } else {
                drivingCurtainVisible = true
                carDrivingCurtain.bind(
                    safetyState = safetyState,
                    sourceName = sourceName,
                    mediaTitle = mediaTitle,
                    isThai = DashBridgeController.uiState.value.language == AppLanguage.TH
                )
                carDrivingCurtain.visibility = View.VISIBLE
            }
            updateBottomBarLayout()
        }

        internal fun bindSampleStateForLayoutTest(
            ambient: AmbientDashboardState,
            quran: QuranUiState,
            surah: QuranSurahUiState
        ) {
            applyMode(DashBridgeController.uiState.value.mode)
            updateHomeTelemetryUi(ambient)
            updateHomeClockAndCountdown()
            updateHomeQuranCard(quran)
            updateHomeSurahUi(surah)
            updateHomeDuaCard()
            renderRails()
            updateNavBarVisibility()
            updateDrivingSafetyUi()
        }

        /** Closes the page on top, or null when the screen underneath is already showing. */
        private fun topPageCloser(): (() -> Unit)? = pageStack.top()?.close

        private fun closeAllPages() {
            pageStack.showing().forEach { it.close() }
        }

        private fun View.reserveBottom(px: Int) {
            if (paddingBottom != px) setPadding(paddingLeft, paddingTop, paddingRight, px)
        }

        private fun closeCarQuranReader() {
            isCarQuranFullscreen = false
            isCarQuranBookmarksOpen = false
            updateHomeQuranFullscreenVisibility()
        }

        /** The one list of pages. Its order is the order they are drawn in, from the top down. */
        private fun buildPages() {
            fun vertical(scrollBy: (Int) -> Unit): (Int, Int) -> Unit = { _, dy -> if (dy != 0) scrollBy(dy) }
            pageStack.pages = listOf(
                // Over every screen.
                CarOverlayPage(
                    PageScope.ANY,
                    isOpen = { isCarSurahKaraokeOpen },
                    close = { setCarSurahKaraokeVisible(false) },
                    besideMenu = carSurahKaraokeOverlay,
                    closesOnNavigate = true
                ),
                CarOverlayPage(
                    PageScope.ANY,
                    isOpen = { nearbyOverlayOpen },
                    close = { setNearbyOverlayVisible(false) },
                    besideMenu = carNearbyOverlay,
                    reserve = { carNearbyOverlay.reserveBottom(it) },
                    closesOnNavigate = true,
                    closesForDua = true
                ),
                // Over Home.
                CarOverlayPage(
                    PageScope.HOME,
                    isOpen = { isCarTafsirOpen },
                    close = { setCarTafsirVisible(false) },
                    besideMenu = carTafsir,
                    miniPlayer = { MiniPlayer.HIDE },
                    closesOnLeavingHome = true,
                    closesForDua = true,
                    scroll = vertical { carTafsir.scrollContentBy(it) },
                    fling = { carTafsir.flingContent(it) }
                ),
                CarOverlayPage(
                    PageScope.HOME,
                    isOpen = { isCarFavoritesOpen },
                    close = { setCarFavoritesVisible(false) },
                    besideMenu = carFavorites,
                    miniPlayer = { MiniPlayer.HIDE },
                    closesOnLeavingHome = true,
                    closesForDua = true,
                    scroll = vertical { carFavorites.scrollContentBy(it) },
                    fling = { carFavorites.flingContent(it) }
                ),
                CarOverlayPage(
                    PageScope.HOME,
                    isOpen = { isCarDuaOpen },
                    close = { setCarDuaVisible(false) },
                    besideMenu = homeDuaOverlay,
                    miniPlayer = { MiniPlayer.HIDE },
                    closesOnLeavingHome = true,
                    scroll = vertical { homeDuaReader.scrollBy(0, it) },
                    fling = { homeDuaReader.fling(it) }
                ),
                CarOverlayPage(
                    PageScope.HOME,
                    isOpen = { isCarQiblaOpen },
                    close = { closeCarQiblaOverlay() },
                    besideMenu = homeQiblaOverlay,
                    reserve = { homeQiblaOverlay.reserveBottom(it) },
                    miniPlayer = { MiniPlayer.NOT_IDLE }
                ),
                CarOverlayPage(
                    PageScope.HOME,
                    isOpen = { isCarQuranFullscreen },
                    close = { closeCarQuranReader() },
                    besideMenu = homeQuranFullscreenOverlay,
                    reserve = { homeQuranFullscreenOverlay.reserveBottom(it) },
                    // The reading page has a player of its own; the Surah list uses the shared one.
                    miniPlayer = { if (isCarQuranSurahTab) MiniPlayer.NOT_IDLE else MiniPlayer.HIDE },
                    scroll = { dx, dy ->
                        if (dx != 0) {
                            (if (isCarQuranSurahTab) carRecentsScroll else homeQuranBookmarksBar)?.scrollBy(dx, 0)
                        } else if (dy != 0) {
                            if (isCarQuranSurahTab) homeCarSurahListView.scrollListBy(dy)
                            else homeQuranFullScroll.scrollBy(0, dy)
                        }
                    },
                    fling = {
                        if (isCarQuranSurahTab) homeCarSurahListView.fling(it) else homeQuranFullScroll.fling(it)
                    }
                ),
                CarOverlayPage(
                    PageScope.HOME,
                    isOpen = { isCarPrayerOpen },
                    close = { setCarPrayerTimesVisible(false) },
                    besideMenu = carPrayer,
                    // Always room for the player, so the times keep their size under the sound panel.
                    reserve = { carPrayer.reserveBottom(carPlayerBarHeight() + dp(CarPage.GAP + CarPage.BOTTOM)) },
                    hidesSpeed = false,
                    closesOnLeavingHome = true,
                    closesForDua = true
                )
            )
        }

        /** How wide the menu on show is. Every page leaves this much of it uncovered. */
        private fun visibleRailWidth(): Int = when {
            DashBridgeController.uiState.value.mode == DashMode.HOME ->
                if (::homeRail.isInitialized) homeRail.widthPx() else 0
            ::appRail.isInitialized && appRail.visibility == View.VISIBLE -> appRail.widthPx()
            else -> 0
        }

        private fun insetPagesFromRail() {
            val rail = visibleRailWidth()
            val left = if (carRailOnLeft) rail else 0
            val right = if (carRailOnLeft) 0 else rail
            pageStack.pages.mapNotNull { it.besideMenu }.forEach { setSideMargins(it, left, right) }
        }

        private fun renderRails() {
            val closer = topPageCloser()
            if (::homeRail.isInitialized) homeRail.setCloseAction(closer)
            renderHomeRail()
            if (!::appRail.isInitialized) return
            val state = DashBridgeController.uiState.value
            val entries = if (state.mode == DashMode.BROWSER) CarRailItem.BROWSING else CarRailItem.MAIN
            appRail.setEntries(entries)
            appRail.setCloseAction(closer.takeIf { CarRailItem.BACK !in entries })
            appRail.render(
                active = if (state.mode == DashMode.BROWSER) CarRailItem.WEB else CarRailItem.HOME,
                onLeft = carRailOnLeft,
                isThai = state.language == AppLanguage.TH,
                voiceListening = voiceOverlayVisible &&
                    CarVoiceCommandManager.state.value.phase == VoicePhase.LISTENING,
                wakeArmed = CarVoiceCommandManager.wakeState.value.isListening
            )
        }

        private fun dp(value: Int): Int {
            return context.carDp(value)
        }
    }

    companion object {
        private const val CAR_UI_PREFS = "muslimauto_car_ui"
        private const val KEY_RAIL_ON_LEFT = "rail_on_left"
        private const val SCROLL_IDLE_TIMEOUT_MS = 150L
        private const val FIELD_FOCUS_DELAY_MS = 300L
    }

    private class CarSurahViewHolder(
        val numBadge: TextView,
        val titleText: TextView,
        val subText: TextView,
        val arabicNameText: TextView,
        val tafsirBtn: TextView,
        val downloadBtn: ImageButton,
        val playBtn: ImageButton
    )
}

/** What the labels of the Surah page depend on. */
private data class SurahControls(
    val isThai: Boolean,
    val surahTab: Boolean,
    val offlineOnly: Boolean,
    val downloaded: Int,
    val downloadingAll: Boolean,
    val armed: Boolean,
    val reciter: String
)

/** The state without what only the phone shows. */
private fun DashBridgeUiState.onCarScreen(): DashBridgeUiState = copy(
    statusBanner = null,
    phoneTab = PhoneTab.HOME
)
