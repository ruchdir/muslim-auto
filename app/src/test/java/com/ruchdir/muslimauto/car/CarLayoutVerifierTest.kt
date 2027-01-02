package com.ruchdir.muslimauto.car

import com.ruchdir.muslimauto.home.TafsirPart
import com.ruchdir.muslimauto.home.TafsirRepository
import com.ruchdir.muslimauto.home.DuaRepository
import android.widget.Button
import org.robolectric.Shadows.shadowOf
import android.os.Looper
import android.view.MotionEvent
import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Rect
import android.text.Spanned
import android.text.style.BackgroundColorSpan
import android.text.style.ForegroundColorSpan
import android.view.View
import android.view.ViewGroup
import android.widget.ImageButton
import android.widget.ScrollView
import android.widget.TextView
import androidx.test.core.app.ApplicationProvider
import com.ruchdir.muslimauto.state.CarAppearance
import com.ruchdir.muslimauto.home.AmbientDashboardState
import com.ruchdir.muslimauto.home.DailyQuranAyah
import com.ruchdir.muslimauto.home.KaraokeVerseTiming
import com.ruchdir.muslimauto.home.KaraokeWordSegment
import com.ruchdir.muslimauto.home.LocationSourceKind
import com.ruchdir.muslimauto.home.NearbyPlaceCategory
import com.ruchdir.muslimauto.home.NearbyPlaceItem
import com.ruchdir.muslimauto.home.NearbyPlacesUiState
import com.ruchdir.muslimauto.home.PrayerKey
import com.ruchdir.muslimauto.home.PrayerTimeEntry
import com.ruchdir.muslimauto.home.QuranKaraokeData
import com.ruchdir.muslimauto.home.QuranKaraokeSyncRepository
import com.ruchdir.muslimauto.home.QuranSurahUiState
import com.ruchdir.muslimauto.home.QuranUiState
import com.ruchdir.muslimauto.home.SurahVerseItem
import com.ruchdir.muslimauto.state.AppLanguage
import com.ruchdir.muslimauto.state.DashBridgeController
import com.ruchdir.muslimauto.state.DashMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.io.FileOutputStream

/**
 * Automated Android Auto Car Layout Verifier & Visual Snapshot Generator.
 *
 * Runs real Android measure/layout passes on DashCarPresentation across real Android Auto
 * geometries (including Coolwalk split-screen where Spotify takes the left ~32%) and fails
 * immediately on:
 * - Vertically crushed TextViews (e.g. narrow pills wrapping 1 character per line)
 * - Speedometer colliding with Surah bar buttons or clipping off screen
 * - The side menu on Web escaping the pane, being too small to tap, or covering the page
 * - The microphone circle spilling out of the glass menu pane
 * - Any visible interactive view clipped outside the visible car pane across Home, Driving Curtain, Voice, and Karaoke
 *
 * Also writes PNG previews to app/build/reports/car-layout-preview/ for visual inspection.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w1280dp-h720dp-land-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class CarLayoutVerifierTest {

    private lateinit var app: Application
    private val previewDir: File by lazy {
        File("build/reports/car-layout-preview").apply { mkdirs() }
    }

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        app.getSharedPreferences("muslimauto_car_ui", android.content.Context.MODE_PRIVATE)
            .edit().clear().commit()
        DashBridgeController.setLanguage(AppLanguage.TH)
        DashBridgeController.setMode(DashMode.HOME)
        DrivingSafetyManager.setShowSpeedometer(true)
        DrivingSafetyManager.setVideoLockWhileDriving(false)
        CarAppearance.setShowMenuLabels(false)
        CarAppearance.setLiquidGlass(false)
    }

    @Test
    fun verifyCarMenus_namesAndGlass_allGeometries() {
        for ((label, surfaceW, surfaceH, visible) in homeGeometries) {
            for (names in listOf(false, true)) {
                for (glass in listOf(false, true)) {
                    CarAppearance.setShowMenuLabels(names)
                    CarAppearance.setLiquidGlass(glass)
                    DashBridgeController.setMode(DashMode.HOME)
                    val name = "car_menu_${label}_${if (names) "names" else "icons"}_${if (glass) "glass" else "solid"}"
                    val pres = openHome(surfaceW, surfaceH, visible)
                    val root = pres.getRootContainerForTest()
                    assertHomeScene(name, pres, visible, railOnLeft = false, playing = true)
                    val shown = mutableListOf<String>()
                    walkVisibleViews(pres.getHomeRailForTest()) {
                        if (it is TextView) shown += it.text.toString()
                    }
                    assertEquals("$name: menu names", names, "YouTube" in shown)
                    saveCroppedBitmap(root, surfaceW, surfaceH, visible, "$name.png")
                    if (glass) assertMicInsideGlass(name, pres.getHomeRailForTest(), root)

                    DashBridgeController.setMode(DashMode.BROWSER)
                    pres.applyMode(DashMode.BROWSER)
                    layoutTwice(root, surfaceW, surfaceH)
                    if (names) saveCroppedBitmap(root, surfaceW, surfaceH, visible, "${name}_web.png")
                    if (glass) assertMicInsideGlass("${name}_web", pres.getAppRailForTest(), root)
                    pres.dismiss()
                }
            }
        }
    }

    @Test
    fun sideMenu_settlesInsteadOfRelayingOutForever() {
        for (mode in listOf(DashMode.HOME, DashMode.BROWSER)) {
            DashBridgeController.setMode(mode)
            val pres = openHome(1280, 720, Rect(420, 0, 1280, 680))
            pres.applyMode(mode)
            val looper = shadowOf(Looper.getMainLooper())
            var ran = 0
            while (!looper.isIdle && ran < 500) {
                looper.runOneTask()
                ran++
            }
            assertTrue("$mode: still laying out after $ran tasks", looper.isIdle)
            pres.dismiss()
        }
    }

    /** Glass mode draws the pane set in from the edges, so the circle must be set in further. */
    private fun assertMicInsideGlass(name: String, rail: View, root: View) {
        val pane = rectInRoot(rail, root)
        val mic = rectInRoot((rail as ViewGroup).getChildAt(0), root)
        assertTrue(
            "$name: microphone $mic spills out of the glass pane inside $pane",
            mic.left >= pane.left + 8 && mic.right <= pane.right - 8 && mic.top >= pane.top + 8
        )
    }

    @Test
    fun aTapOnTheCarIsSentAsAFinger() {
        val manager = CarSurfaceManager(app)
        val pres = manager.createPresentationForLayoutTest(1280, 720, Rect(0, 0, 1280, 720))
        pres.show()
        pres.applyVisibleArea(Rect(0, 0, 1280, 720))
        DashBridgeController.setMode(DashMode.BROWSER)
        pres.applyMode(DashMode.BROWSER)
        // Touches travel down from the window, so lay out all of it.
        layoutTwice(requireNotNull(pres.window).decorView, 1280, 720)
        // The stand-in web view never attaches in tests, so listen on the box that holds it.
        val frame = pres.getWebViewForTest().parent as View
        val seen = mutableListOf<Pair<Int, Int>>()
        frame.setOnTouchListener { _, event ->
            seen += event.actionMasked to event.getToolType(0)
            true
        }

        manager.onClick(400f, 300f)
        shadowOf(Looper.getMainLooper()).idle()

        assertEquals(
            listOf(
                MotionEvent.ACTION_DOWN to MotionEvent.TOOL_TYPE_FINGER,
                MotionEvent.ACTION_UP to MotionEvent.TOOL_TYPE_FINGER
            ),
            seen
        )
        pres.dismiss()
    }

    @Test
    fun verifySideMenuOnWeb_allGeometries() {
        for ((label, surfaceW, surfaceH, visible) in homeGeometries) {
            for (mode in listOf(DashMode.BROWSER)) {
                for (onLeft in listOf(false, true)) {
                    val pres = openHome(surfaceW, surfaceH, visible)
                    pres.setRailOnLeftForTest(onLeft)
                    DashBridgeController.setMode(mode)
                    pres.applyMode(mode)
                    val root = pres.getRootContainerForTest()
                    layoutTwice(root, surfaceW, surfaceH)
                    val name = "car_side_${label}_${mode.name.lowercase()}${if (onLeft) "_left" else ""}"

                    val rail = pres.getAppRailForTest() as ViewGroup
                    assertEquals("$name: the side menu shows", View.VISIBLE, rail.visibility)
                    val railRect = rectInRoot(rail, root)
                    assertTrue("$name: menu $railRect escapes $visible", visible.contains(railRect))
                    assertEquals(
                        "$name: menu side",
                        if (onLeft) visible.left else visible.right,
                        if (onLeft) railRect.left else railRect.right
                    )
                    val items = (0 until rail.childCount).map { rail.getChildAt(it) }
                        .filter { it.visibility == View.VISIBLE }
                        .map { rectInRoot(it, root) }
                    items.forEach { item ->
                        assertTrue("$name: $item escapes $railRect", railRect.contains(item))
                        assertTrue("$name: $item too small to tap", item.height() >= 48)
                    }
                    items.zipWithNext().forEach { (above, below) ->
                        assertTrue("$name: $above overlaps $below", above.bottom <= below.top)
                    }
                    val shown = (0 until rail.childCount).map { rail.getChildAt(it).contentDescription }
                    assertTrue("$name: entries $shown", shown.any { it == "Back" || it == "ย้อนกลับ" })

                    val page = rectInRoot(pres.getWebViewForTest(), root)
                    assertFalse("$name: $page under the menu $railRect", Rect.intersects(page, railRect))
                    saveCroppedBitmap(root, surfaceW, surfaceH, visible, "$name.png")
                    pres.setRailOnLeftForTest(false)
                    pres.dismiss()
                }
            }
        }
    }



    @Test
    fun verifyHomeLayout_coolwalkSplitScreen_860x680() {
        // Exact Coolwalk split-screen scenario: 1280x720 surface with left 420px occupied by Spotify
        verifyHomeViewport(
            name = "car_home_coolwalk_split_860x680",
            surfaceW = 1280,
            surfaceH = 720,
            visible = Rect(420, 0, 1280, 680)
        )
    }

    @Test
    fun verifyHomeLayout_coolwalkNarrow_704x560() {
        verifyHomeViewport(
            name = "car_home_coolwalk_narrow_704x560",
            surfaceW = 1024,
            surfaceH = 600,
            visible = Rect(320, 0, 1024, 560)
        )
    }

    @Test
    fun verifyHomeLayout_fullStandard_1280x720() {
        verifyHomeViewport(
            name = "car_home_full_1280x720",
            surfaceW = 1280,
            surfaceH = 720,
            visible = Rect(0, 0, 1280, 720)
        )
    }

    @Test
    fun verifyHomeLayout_ultrawide_1920x720() {
        verifyHomeViewport(
            name = "car_home_ultrawide_1920x720",
            surfaceW = 1920,
            surfaceH = 720,
            visible = Rect(0, 0, 1920, 720)
        )
    }

    @Test
    fun verifyAllCarOverlays_coolwalk860x680_and_narrow704x560() {
        verifyOverlaysAtSize("860x680", 1280, 720, Rect(420, 0, 1280, 680))
        verifyOverlaysAtSize("704x560", 1024, 600, Rect(320, 0, 1024, 560))
    }

    private fun verifyOverlaysAtSize(
        suffix: String,
        surfaceW: Int,
        surfaceH: Int,
        visible: Rect
    ) {
        val manager = CarSurfaceManager(app)
        val pres = manager.createPresentationForLayoutTest(surfaceW, surfaceH, visible)
        pres.show()
        val root = pres.getRootContainerForTest()
        pres.applyVisibleArea(visible)
        pres.bindSampleStateForLayoutTest(
            ambient = sampleAmbientState(),
            quran = sampleQuranState(),
            surah = sampleSurahState()
        )

        // 1. Driving Safety Audio-Only Curtain Overlay
        pres.setDrivingCurtainForTest(
            safetyState = DrivingSafetyState(
                speedKmh = 96,
                hasGpsFix = true,
                hasLocationPermission = true,
                isMoving = true,
                showSpeedometer = true,
                videoLockWhileDriving = true
            ),
            sourceName = "YouTube",
            mediaTitle = "Lo-Fi Driving Mix · วิทยุออนไลน์และพอดแคสต์ระหว่างเดินทาง"
        )
        measureAndLayout(root, surfaceW, surfaceH)
        measureAndLayout(root, surfaceW, surfaceH)
        assertNoCrushedTextViews(root, "car_driving_curtain_$suffix")
        saveCroppedBitmap(root, surfaceW, surfaceH, visible, "car_driving_curtain_$suffix.png")
        pres.setDrivingCurtainForTest(null)

        // 2. Voice Assistant Overlay (on 860x680)
        if (suffix == "860x680") {
            pres.setVoiceOverlayStateForTest(
                VoiceCommandState(
                    phase = VoicePhase.LISTENING,
                    liveTranscript = "เปิดซูเราะห์ยาซีน",
                    resultFeedback = "พูดคำสั่ง เช่น เปิดซูเราะห์อัลกะฮ์ฟิ หรือ ค้นหาเพลงขับรถ ในยูทูป",
                    rmsLevel = 0.65f
                )
            )
            measureAndLayout(root, surfaceW, surfaceH)
            measureAndLayout(root, surfaceW, surfaceH)
            assertNoCrushedTextViews(root, "car_voice_overlay_$suffix")
            saveCroppedBitmap(root, surfaceW, surfaceH, visible, "car_voice_overlay_$suffix.png")
            pres.setVoiceOverlayStateForTest(
                VoiceCommandState(
                    phase = VoicePhase.LISTENING,
                    resultFeedback = "พร้อมแล้ว สั่งได้เลย",
                    speaking = true
                )
            )
            measureAndLayout(root, surfaceW, surfaceH)
            measureAndLayout(root, surfaceW, surfaceH)
            assertNoCrushedTextViews(root, "car_voice_answering_$suffix")
            saveCroppedBitmap(root, surfaceW, surfaceH, visible, "car_voice_answering_$suffix.png")
            pres.setVoiceOverlayStateForTest(null)
        }

        // 3. Car Prayer Time Alert Banner (top-center dismissible pill below Surah/GPS bar)
        pres.setPrayerAlertForTest(
            ActivePrayerAlert(
                prayerKey = PrayerKey.ASR,
                timeLabel = "15:40",
                minutesRemaining = 5,
                dateKey = "2026-12-29"
            )
        )
        measureAndLayout(root, surfaceW, surfaceH)
        measureAndLayout(root, surfaceW, surfaceH)
        val banner = pres.getPrayerAlertBannerForTest()
        val topBarRect = rectInRoot(pres.getHomeTopBarForTest(), root)
        val bannerRect = rectInRoot(banner, root)
        assertEquals(
            "car_prayer_alert_$suffix: Prayer alert banner must be VISIBLE",
            View.VISIBLE,
            banner.visibility
        )
        assertTrue(
            "car_prayer_alert_$suffix: Banner top (${bannerRect.top}) must not overlap the Home header bottom (${topBarRect.bottom})",
            bannerRect.top >= topBarRect.bottom - 2
        )
        assertTrue(
            "car_prayer_alert_$suffix: Banner right (${banner.right}) must fit inside visible.right (${visible.right})",
            banner.right <= visible.right + 1
        )
        assertTrue(
            "car_prayer_alert_$suffix: Banner left (${banner.left}) must fit inside visible.left (${visible.left})",
            banner.left >= visible.left - 1
        )
        assertNoCrushedTextViews(root, "car_prayer_alert_$suffix")
        saveCroppedBitmap(root, surfaceW, surfaceH, visible, "car_prayer_alert_$suffix.png")
        pres.setPrayerAlertForTest(null)

        // 4. Nearby Mosque & Halal Food Navigation Overlay
        pres.setNearbyOverlayForTest(
            NearbyPlacesUiState(
                activeCategory = NearbyPlaceCategory.MOSQUE,
                mosques = listOf(
                    NearbyPlaceItem("m1", "มัสยิดอัลยุซรอ (สะพานสูง)", "ถนนรามคำแหง · กรุงเทพฯ", NearbyPlaceCategory.MOSQUE, 13.772, 100.686, 0.45),
                    NearbyPlaceItem("m2", "มูลนิธิเพื่อศูนย์กลางอิสลามแห่งประเทศไทย", "คลองตัน · รามคำแหง 2", NearbyPlaceCategory.MOSQUE, 13.743, 100.603, 2.8),
                    NearbyPlaceItem("m3", "มัสยิดนูรุ้ลอิสลาม", "ประเวศ · กรุงเทพฯ", NearbyPlaceCategory.MOSQUE, 13.729, 100.672, 4.1)
                ),
                halalPlaces = listOf(
                    NearbyPlaceItem("h1", "ครัวฮาลาลรามคำแหง", "อาหารไทย-มุสลิม", NearbyPlaceCategory.HALAL_FOOD, 13.771, 100.685, 0.6)
                )
            )
        )
        measureAndLayout(root, surfaceW, surfaceH)
        measureAndLayout(root, surfaceW, surfaceH)
        assertNoCrushedTextViews(root, "car_nearby_overlay_$suffix")
        saveCroppedBitmap(root, surfaceW, surfaceH, visible, "car_nearby_overlay_$suffix.png")
        pres.setNearbyOverlayForTest(null)

        pres.dismiss()
    }

    /**
     * A second measure with the same size is answered from cache here, so ask everything to measure
     * again, the way a device's next frame would.
     */
    private fun nextFrame(root: View) {
        fun dirty(view: View) {
            view.forceLayout()
            if (view is ViewGroup) for (index in 0 until view.childCount) dirty(view.getChildAt(index))
        }
        dirty(root)
        layoutTwice(root, root.width, root.height)
    }

    private fun audit(root: View, scene: String) {
        assertEquals("$scene: accessibility", emptyList<String>(), CarAccessibilityRules.issues(root))
    }

    private fun saveCroppedBitmap(
        root: View,
        surfaceW: Int,
        surfaceH: Int,
        visible: Rect,
        fileName: String
    ) {
        val fullBmp = Bitmap.createBitmap(surfaceW, surfaceH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(fullBmp)
        canvas.drawColor(Color.parseColor("#09090B"))
        nextFrame(root)
        root.draw(canvas)
        audit(root, fileName)
        val cropped = Bitmap.createBitmap(
            fullBmp,
            visible.left.coerceIn(0, surfaceW - 1),
            visible.top.coerceIn(0, surfaceH - 1),
            visible.width().coerceIn(1, surfaceW - visible.left),
            visible.height().coerceIn(1, surfaceH - visible.top)
        )
        FileOutputStream(File(previewDir, fileName)).use { out ->
            cropped.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        fullBmp.recycle()
        cropped.recycle()
    }

    @Test
    fun verifyCarKaraokeOverlay_coolwalkSplit_860x680() {
        val overlay = CarSurahKaraokeOverlayView(
            context = app,
            onPrevAyah = {},
            onTogglePauseResume = {},
            onNextAyah = {}
        )
        val surahState = sampleSurahState()
        val karaokeData = sampleKaraokeData()
        val sampleVerses = karaokeData.verses

        overlay.bind(
            surahState = surahState.copy(positionMs = 9000, durationMs = 12000),
            karaokeData = karaokeData,
            isThai = true
        )
        measureAndLayout(overlay, 860, 680)
        assertNoCrushedTextViews(overlay, "car_karaoke_coolwalk_860x680")
        assertChildrenInsideParents("car_karaoke_coolwalk_860x680", overlay, overlay)
        assertGoldKaraoke(overlay)
        saveBitmap(overlay, 860, 680, "car_karaoke_coolwalk_860x680.png")

        // Short ayah on a big head unit: the text must grow into the stage.
        for ((w, h) in listOf(1920 to 1080, 704 to 560)) {
            measureAndLayout(overlay, w, h)
            assertNoCrushedTextViews(overlay, "car_karaoke_${w}x$h")
            assertChildrenInsideParents("car_karaoke_${w}x$h", overlay, overlay)
            saveBitmap(overlay, w, h, "car_karaoke_${w}x$h.png")
        }

        // A long ayah stays at the minimum size and keeps the recited word on screen.
        val longWords = List(60) { listOf("وَٱلْقُرْءَانِ", "ٱلْحَكِيمِ", "ٱلْمُرْسَلِينَ")[it % 3] }
        val longVerse = sampleVerses[2].copy(arabic = longWords.joinToString(" "), words = longWords)
        overlay.bind(
            surahState = surahState.copy(positionMs = 11_000, durationMs = 12_000),
            karaokeData = karaokeData.copy(
                verses = listOf(sampleVerses[0], sampleVerses[1], longVerse),
                timingsByVerse = karaokeData.timingsByVerse + (
                    3 to KaraokeVerseTiming(3, "36:3", 7000, 12000, listOf(KaraokeWordSegment(50, 7000, 12000)))
                    )
            ),
            isThai = false
        )
        measureAndLayout(overlay, 1280, 720)
        saveBitmap(overlay, 1280, 720, "car_karaoke_long_ayah_1280x720.png")
    }

    /** Only the recited word is gold; the rest stays grey-white, with no background highlight. */
    private fun assertGoldKaraoke(overlay: View) {
        var arabic: Spanned? = null
        walkVisibleViews(overlay) { view ->
            val text = (view as? TextView)?.text
            if (text is Spanned && text.getSpans(0, text.length, ForegroundColorSpan::class.java).isNotEmpty()) {
                arabic = text
            }
        }
        val text = requireNotNull(arabic) { "Karaoke text not found" }
        val colors = text.getSpans(0, text.length, ForegroundColorSpan::class.java)
            .map { it.foregroundColor }
        assertEquals("Only the recited word is coloured", listOf(CarPalette.GOLD_CURRENT), colors)
        assertEquals(0, text.getSpans(0, text.length, BackgroundColorSpan::class.java).size)
    }

    private fun openHome(
        surfaceW: Int,
        surfaceH: Int,
        visible: Rect,
        surah: QuranSurahUiState = sampleSurahState()
    ): CarSurfaceManager.DashCarPresentation {
        val manager = CarSurfaceManager(app)
        val pres = manager.createPresentationForLayoutTest(surfaceW, surfaceH, visible)
        pres.show()
        pres.applyVisibleArea(visible)
        pres.bindSampleStateForLayoutTest(
            ambient = sampleAmbientState(),
            quran = sampleQuranState(),
            surah = surah
        )
        layoutTwice(pres.getRootContainerForTest(), surfaceW, surfaceH)
        return pres
    }

    /** Two passes, matching Android's measure -> onLayoutChange -> remeasure cycle. */
    private fun layoutTwice(root: View, surfaceW: Int, surfaceH: Int) {
        measureAndLayout(root, surfaceW, surfaceH)
        measureAndLayout(root, surfaceW, surfaceH)
        measureAndLayout(root, surfaceW, surfaceH)
    }

    private fun verifyHomeViewport(
        name: String,
        surfaceW: Int,
        surfaceH: Int,
        visible: Rect
    ) {
        val pres = openHome(surfaceW, surfaceH, visible)
        val root = pres.getRootContainerForTest()
        assertHomeScene(name, pres, visible, railOnLeft = false, playing = true)
        saveCroppedBitmap(root, surfaceW, surfaceH, visible, "$name.png")
        pres.dismiss()
    }

    private fun assertHomeScene(
        name: String,
        pres: CarSurfaceManager.DashCarPresentation,
        visible: Rect,
        railOnLeft: Boolean,
        playing: Boolean
    ) {
        val root = pres.getRootContainerForTest()
        assertEquals(
            "$name: Floating speedometer overlay must be GONE in HOME mode",
            View.GONE,
            pres.getFloatingSpeedBadgeForTest().visibility
        )
        assertEquals(
            "$name: Home carries its own menu, so the other one stays hidden",
            View.GONE,
            pres.getAppRailForTest().visibility
        )
        val inlineSpeed = pres.getInlineSpeedBadgeForTest()
        assertEquals("$name: Inline speedometer must be VISIBLE", View.VISIBLE, inlineSpeed.visibility)

        // Header blocks sit side by side, inside the pane, without covering each other.
        val header = pres.getHomeTopBarForTest() as ViewGroup
        val headerRect = rectInRoot(header, root)
        val blocks = (0 until header.childCount).map { header.getChildAt(it) }
            .filter { it.visibility == View.VISIBLE }
            .map { rectInRoot(it, root) }
        blocks.forEach { block ->
            assertTrue(
                "$name: Header block $block escapes header $headerRect",
                block.width() > 0 && headerRect.contains(block)
            )
        }
        assertTrue("$name: clock, next prayer and weather belong in the header", blocks.size >= 3)
        blocks.zipWithNext().forEach { (left, right) ->
            assertTrue("$name: Header blocks overlap: $left and $right", left.right <= right.left)
        }

        val rail = pres.getHomeRailForTest() as ViewGroup
        val railRect = rectInRoot(rail, root)
        assertTrue("$name: Menu $railRect escapes $visible", visible.contains(railRect))
        if (railOnLeft) {
            assertEquals("$name: Menu must be on the left", visible.left, railRect.left)
        } else {
            assertEquals("$name: Menu must be on the right", visible.right, railRect.right)
        }
        val items = (0 until rail.childCount).map { rail.getChildAt(it) }
                        .filter { it.visibility == View.VISIBLE }
                        .map { rectInRoot(it, root) }
        items.forEach { item ->
            assertTrue("$name: Menu item $item escapes menu $railRect", railRect.contains(item))
            assertTrue("$name: Menu item $item too small to tap", item.height() >= 48)
        }
        items.zipWithNext().forEach { (above, below) ->
            assertTrue("$name: Menu items overlap: $above and $below", above.bottom <= below.top)
        }

        // The Qur'an controls sit on the bottom edge, beside the menu.
        val miniBar = pres.getSurahMiniBarForTest() as ViewGroup
        assertEquals("$name: Player bar must show on Home", View.VISIBLE, miniBar.visibility)
        val miniRect = rectInRoot(miniBar, root)
        assertTrue(
            "$name: Player bar ($miniRect) must sit on the bottom edge of $visible",
            miniRect.left >= visible.left && miniRect.right <= visible.right &&
                miniRect.bottom <= visible.bottom && miniRect.bottom >= visible.bottom - 6
        )
        assertFalse(
            "$name: Player bar ($miniRect) overlaps the menu ($railRect)",
            Rect.intersects(miniRect, railRect)
        )
        val controls = (0 until miniBar.childCount).map { miniBar.getChildAt(it) }
            .map { rectInRoot(it, root) }
        controls.forEach {
            assertTrue("$name: Player control $it escapes bar $miniRect", it.width() > 0 && miniRect.contains(it))
        }
        // Another random Ayah can be asked for whether or not something is playing.
        assertTrue(
            "$name: no random Ayah button",
            rectInRoot(findByDescription(miniBar, "Random Ayah"), root).width() > 0
        )
        if (playing) {
            assertTrue(
                "$name: Previous must stay left of Next",
                rectInRoot(findByDescription(miniBar, "Previous Surah"), root).right <=
                    rectInRoot(findByDescription(miniBar, "Next Surah"), root).left
            )
        }

        // Nothing on Home may run into the player bar or be cut off.
        val home = pres.getHomeViewForTest()
        walkVisibleViews(home) { view ->
            if (view === home || view.width == 0 || view.height == 0) return@walkVisibleViews
            val rect = rectInRoot(view, root)
            assertTrue("$name: $view ($rect) runs into the player bar ($miniRect)", rect.bottom <= miniRect.top)
            assertTrue("$name: $view ($rect) escapes $visible", visible.contains(rect))
        }
        listOf(home, rail, miniBar).forEach { assertChildrenInsideParents(name, it, root) }
        assertNoCrushedTextViews(root, name)
    }

    private fun assertChildrenInsideParents(name: String, parent: View, root: View) {
        if (parent !is ViewGroup) return
        val bounds = rectInRoot(parent, root)
        for (i in 0 until parent.childCount) {
            val child = parent.getChildAt(i)
            if (child.visibility != View.VISIBLE || child.width == 0 || child.height == 0) continue
            val rect = rectInRoot(child, root)
            assertTrue(
                "$name: ${(child as? TextView)?.text ?: child} ($rect) is clipped by its parent $bounds",
                bounds.contains(rect)
            )
            val layout = (child as? TextView)?.layout
            if (child is TextView && layout != null && layout.lineCount > 0) {
                // Check the drawn glyphs rather than the line box, which reserves room for Thai marks.
                val shown = minOf(layout.lineCount, child.maxLines.coerceAtLeast(1))
                val ink = Rect()
                for (line in 0 until shown) {
                    val content = child.text.substring(layout.getLineStart(line), layout.getLineEnd(line))
                    child.paint.getTextBounds(content, 0, content.length, ink)
                    val baseline = child.baseline + layout.getLineBaseline(line) - layout.getLineBaseline(0)
                    assertTrue(
                        "$name: '$content' is cut off vertically (${baseline + ink.top}..${baseline + ink.bottom} in ${child.height})",
                        baseline + ink.top >= -1 && baseline + ink.bottom <= child.height + 1
                    )
                }
            }
            assertChildrenInsideParents(name, child, root)
        }
    }

    private fun findByDescription(root: View, description: String): View {
        var found: View? = null
        walkVisibleViews(root) { if (it.contentDescription == description) found = it }
        return requireNotNull(found) { "No view described '$description'" }
    }

    @Test
    fun verifyHomeVariants_menuSideAndIdlePlayer() {
        for ((label, surfaceW, surfaceH, visible) in homeGeometries) {
            val pres = openHome(surfaceW, surfaceH, visible)
            val root = pres.getRootContainerForTest()

            pres.setRailOnLeftForTest(true)
            layoutTwice(root, surfaceW, surfaceH)
            assertHomeScene("left_$label", pres, visible, railOnLeft = true, playing = true)
            saveCroppedBitmap(root, surfaceW, surfaceH, visible, "car_home_left_$label.png")

            pres.setRailOnLeftForTest(false)
            pres.bindSampleStateForLayoutTest(
                ambient = sampleAmbientState(),
                quran = sampleQuranState(),
                surah = sampleSurahState().copy(playingSurahNumber = null, playingReciterId = null)
            )
            layoutTwice(root, surfaceW, surfaceH)
            assertHomeScene("idle_$label", pres, visible, railOnLeft = false, playing = false)
            saveCroppedBitmap(root, surfaceW, surfaceH, visible, "car_home_idle_$label.png")
            pres.dismiss()
        }
    }

    @Test
    fun verifyKaraokeOnHome_keepsTheSideMenu() {
        for ((label, surfaceW, surfaceH, visible) in homeGeometries) {
            val pres = openHome(surfaceW, surfaceH, visible)
            val root = pres.getRootContainerForTest()
            pres.showKaraokeForTest(sampleSurahState().copy(positionMs = 9000, durationMs = 12000), sampleKaraokeData())
            layoutTwice(root, surfaceW, surfaceH)

            val overlay = pres.getKaraokeOverlayForTest()
            val overlayRect = rectInRoot(overlay, root)
            val railRect = rectInRoot(pres.getHomeRailForTest(), root)
            assertFalse("karaoke_home_$label covers the menu", Rect.intersects(overlayRect, railRect))
            assertTrue("karaoke_home_$label escapes $visible", visible.contains(overlayRect))
            assertChildrenInsideParents("karaoke_home_$label", overlay, root)
            assertNoCrushedTextViews(overlay, "karaoke_home_$label")
            saveCroppedBitmap(root, surfaceW, surfaceH, visible, "car_karaoke_home_$label.png")
            pres.dismiss()
        }
    }

    @Test
    fun verifyPrayerDialWhileLoading_showsWholeLabel() {
        for ((label, surfaceW, surfaceH, visible) in homeGeometries) {
            val manager = CarSurfaceManager(app)
            val pres = manager.createPresentationForLayoutTest(surfaceW, surfaceH, visible)
            pres.show()
            pres.applyVisibleArea(visible)
            pres.bindSampleStateForLayoutTest(
                ambient = sampleAmbientState().copy(prayerTimes = emptyList(), isLoading = true),
                quran = sampleQuranState(),
                surah = sampleSurahState()
            )
            val root = pres.getRootContainerForTest()
            layoutTwice(root, surfaceW, surfaceH)

            var loading: TextView? = null
            walkVisibleViews(pres.getHomeViewForTest()) {
                if (it is TextView && it.text.toString() == "กำลังโหลด…") loading = it
            }
            val view = requireNotNull(loading) { "loading_$label: dial label missing" }
            assertTrue(
                "loading_$label: label is cut short",
                view.paint.measureText(view.text.toString()) <= view.width
            )
            pres.dismiss()
        }
    }





    @Test
    fun verifyCarKeyboard_allGeometries() {
        for ((label, surfaceW, surfaceH, visible) in homeGeometries) {
            DashBridgeController.setMode(DashMode.BROWSER)
            val pres = openHome(surfaceW, surfaceH, visible)
            pres.applyMode(DashMode.BROWSER)
            val root = pres.getRootContainerForTest()
            val field = TypedText()
            pres.openKeyboardForTest(field)
            layoutTwice(root, surfaceW, surfaceH)

            val keyboard = pres.getKeyboardForTest()
            val name = "car_keyboard_$label"
            assertTrue("$name: not open", keyboard.isOpen)
            val rect = rectInRoot(keyboard, root)
            assertTrue("$name: outside the screen: $rect", visible.contains(rect))

            fun shown(): List<TextView> = buildList {
                walkVisibleViews(keyboard) { if (it is TextView) add(it) }
            }
            fun tap(key: String) {
                val view = requireNotNull(shown().firstOrNull { it.text.toString() == key }) { "$name: no key $key" }
                view.performClick()
                layoutTwice(root, surfaceW, surfaceH)
            }
            fun capture(page: String) {
                assertNoCrushedTextViews(keyboard, "${name}_$page")
                shown().filter { it.isClickable }.forEach {
                    assertTrue("${name}_$page: key ${it.text} is too small: ${it.width}x${it.height}", it.width >= 36 && it.height >= 36)
                }
                saveCroppedBitmap(root, surfaceW, surfaceH, visible, "${name}_$page.png")
            }

            tap("⇧")
            tap("A")
            tap("b")
            tap(".com")
            tap("⌫")
            // The line above the keys shows what the search box holds.
            fun typed() = (keyboard.getChildAt(0) as TextView).text.toString()
            assertEquals("$name: English typing", "Ab.co", typed())
            capture("en")

            tap("ไทย")
            tap("ก")
            tap("า")
            tap("ร")
            assertEquals("$name: Thai typing", "Ab.coการ", typed())
            capture("th")
            tap("⇧")
            capture("th_shift")
            tap("123")
            capture("symbols")
            tap("กขค")
            assertEquals(CarKeyboardView.Layout.THAI, keyboard.layout)

            tap("ซ่อน")
            assertTrue("$name: still open", !keyboard.isOpen)
            pres.dismiss()
        }
    }


    /** Stands in for the focused field of a web page. */
    private class TypedText : CarKeyboardTarget {
        private val text = StringBuilder()
        override fun type(text: String) { this.text.append(text) }
        override fun backspace() { if (text.isNotEmpty()) text.setLength(text.length - 1) }
        override fun submit() = Unit
        override fun preview(result: (String) -> Unit) = result(text.toString())
    }

    @Test
    fun sayingADuaByName_opensItOnTheCarAndReadsIt() {
        val pres = openHome(1280, 720, Rect(0, 0, 1280, 720))
        val root = pres.getRootContainerForTest()
        DuaRepository.stopSpeaking()

        CarVoiceCommandManager.handleWakeUtteranceLocked(app, "สวัสดีฮาน ดุอาออกจากบ้าน", fromPartial = false)
        shadowOf(Looper.getMainLooper()).idle()
        layoutTwice(root, 1280, 720)

        // Test media players cannot play, so check what was asked for rather than the sound.
        assertEquals("leaving_home", CarVoiceCommandManager.requestedDuaId)
        var reader: View? = null
        walkVisibleViews(root) { if (it is CarDuaReaderView) reader = it }
        assertTrue("the Du'a page did not open", reader != null)
        DuaRepository.stopSpeaking()
        CarVoiceCommandManager.dismiss()
        pres.dismiss()
    }

    @Test
    fun theBarNamesTheAyahBeingRecited() {
        val reciter = QuranSurahUiState.BUILTIN_RECITERS.first()
        File(app.filesDir, "quran_karaoke_timings").apply { mkdirs() }
            .resolve("r${reciter.qdcReciterId}_s36.json")
            .writeText(
                """[{"verse_key":"36:1","timestamp_from":4000,"timestamp_to":40000},
                    {"verse_key":"36:2","timestamp_from":40000,"timestamp_to":60000}]"""
            )
        QuranKaraokeSyncRepository.ensureLoaded(app, 36, reciter)
        val deadline = System.currentTimeMillis() + 10_000
        while (!QuranKaraokeSyncRepository.data.value.hasExactTimings && System.currentTimeMillis() < deadline) {
            Thread.sleep(50)
        }

        val pres = openHome(704, 560, Rect(0, 0, 704, 560))
        var named = false
        walkVisibleViews(pres.getSurahMiniBarForTest()) {
            if (it is TextView && it.text.startsWith("อายะฮ์ 2 · ")) named = true
        }
        assertTrue("the bar does not say which Ayah is playing", named)
        saveCroppedBitmap(pres.getRootContainerForTest(), 704, 560, Rect(0, 0, 704, 560), "car_home_ayah_704x560.png")
        pres.dismiss()
    }

    @Test
    fun verifyDuaAndQuranReaderFromHome() {
        for ((label, surfaceW, surfaceH, visible) in homeGeometries) {
            val pres = openHome(surfaceW, surfaceH, visible)
            val root = pres.getRootContainerForTest()

            pres.setDuaVisibleForTest(true)
            layoutTwice(root, surfaceW, surfaceH)
            assertNoCrushedTextViews(root, "car_dua_$label")
            val playerTop = rectInRoot(pres.getSurahMiniBarForTest(), root).top
            var found: CarDuaReaderView? = null
            walkVisibleViews(root) { if (it is CarDuaReaderView) found = it }
            val reader = requireNotNull(found)
            assertTrue(
                "car_dua_$label: the player bar covers the Du'a text",
                rectInRoot(reader, root).bottom <= playerTop
            )
            saveCroppedBitmap(root, surfaceW, surfaceH, visible, "car_dua_$label.png")
            for (dua in DuaRepository.items) {
                var chip: Button? = null
                walkVisibleViews(root) { if (it is Button && it.text.toString() == dua.titleTh) chip = it }
                requireNotNull(chip) { "no chip for ${dua.id}" }.performClick()
                shadowOf(Looper.getMainLooper()).idle()
                layoutTwice(root, surfaceW, surfaceH)
                assertNoCrushedTextViews(reader.parent as View, "car_dua_${dua.id}_$label")
                // The narrowest split screen scrolls the longest ones; wider screens never do.
                if (label != "704x560") {
                    assertTrue(
                        "car_dua_${dua.id}_$label: needs scrolling at ${reader.arabicSp}sp",
                        reader.getChildAt(0).height <= reader.height
                    )
                }
                saveCroppedBitmap(root, surfaceW, surfaceH, visible, "car_dua_${dua.id}_$label.png")
            }
            pres.setDuaVisibleForTest(false)

            pres.openQuranReaderForTest(surahTab = false)
            layoutTwice(root, surfaceW, surfaceH)
            saveCroppedBitmap(root, surfaceW, surfaceH, visible, "car_quran_ayah_$label.png")
            val played = com.ruchdir.muslimauto.home.QuranSurahRepository
            played.setRecentsForTest(listOf(2, 18, 36, 67, 78).map {
                com.ruchdir.muslimauto.home.RecentSurah(it, "saad_al_ghamdi", it * 9000)
            })
            pres.openQuranReaderForTest(surahTab = true)
            layoutTwice(root, surfaceW, surfaceH)
            saveCroppedBitmap(root, surfaceW, surfaceH, visible, "car_quran_surahs_$label.png")
            pres.dismiss()
        }
    }

    @Test
    fun everyPageKeepsTheMenuWithCloseAtItsFoot() {
        for ((label, surfaceW, surfaceH, visible) in homeGeometries) {
            val pres = openHome(surfaceW, surfaceH, visible)
            val root = pres.getRootContainerForTest()
            val pages = mapOf<String, () -> Unit>(
                "dua" to { pres.setDuaVisibleForTest(true) },
                "tafsir" to { pres.setTafsirVisibleForTest(true) },
                "prayer" to { pres.setPrayerTimesVisibleForTest(true) },
                "quran" to { pres.openQuranReaderForTest(surahTab = true) },
                "nearby" to { pres.openNearbyForTest() },
                "qibla" to { pres.openQiblaForTest() },
                "karaoke" to { pres.showKaraokeForTest(sampleSurahState(), sampleKaraokeData()) }
            )
            fun closeItem(): View? {
                var found: View? = null
                walkVisibleViews(pres.getHomeRailForTest()) {
                    if (it.contentDescription == "ย้อนกลับ" || it.contentDescription == "Back") found = it
                }
                return found
            }
            for ((name, open) in pages) {
                assertTrue("${name}_$label: Close shows with nothing open", closeItem() == null)
                open()
                layoutTwice(root, surfaceW, surfaceH)
                val close = requireNotNull(closeItem()) { "${name}_$label: no Close in the menu" }
                val rail = rectInRoot(pres.getHomeRailForTest(), root)
                val rect = rectInRoot(close, root)
                assertTrue("${name}_$label: Close ($rect) is clipped", close.height > 0 && rail.contains(rect))
                walkVisibleViews(root) { view ->
                    if (view is Button || view is ImageButton) {
                        var parent: Any? = view
                        while (parent != null && parent !== pres.getHomeRailForTest()) parent = (parent as? View)?.parent
                        if (parent == null) {
                            assertFalse(
                                "${name}_$label: '${view.contentDescription}' is under the menu",
                                Rect.intersects(rail, shownRect(view, root))
                            )
                        }
                    }
                }
                saveCroppedBitmap(root, surfaceW, surfaceH, visible, "car_page_${name}_$label.png")
                close.performClick()
                shadowOf(Looper.getMainLooper()).idle()
                layoutTwice(root, surfaceW, surfaceH)
                assertTrue("${name}_$label: Close did not close", closeItem() == null)
            }
            pres.dismiss()
        }
    }

    /** The part of a view left after its scrolling parents have clipped it. */
    private fun shownRect(view: View, root: View): Rect {
        val rect = rectInRoot(view, root)
        var parent = view.parent as? View
        while (parent != null && parent !== root) {
            if (parent is android.widget.HorizontalScrollView || parent is ScrollView) {
                if (!rect.intersect(rectInRoot(parent, root))) return Rect()
            }
            parent = parent.parent as? View
        }
        return rect
    }

    @Test
    fun nearbyMapShowsEveryPlaceAndAnswersATap() {
        // Plain squared tiles stand in for the network.
        val tile = Bitmap.createBitmap(256, 256, Bitmap.Config.ARGB_8888).apply {
            eraseColor(android.graphics.Color.rgb(240, 238, 232))
            val line = android.graphics.Paint().apply { color = android.graphics.Color.WHITE; strokeWidth = 14f }
            val canvas = Canvas(this)
            canvas.drawLine(0f, 128f, 256f, 128f, line)
            canvas.drawLine(96f, 0f, 96f, 256f, line)
        }
        com.ruchdir.muslimauto.home.MapTiles.override = { _, _, _ -> tile }
        val here = com.ruchdir.muslimauto.home.AmbientDashboardRepository.state.value
        val places = listOf(0.004 to 0.003, -0.006 to 0.009, 0.010 to -0.007).mapIndexed { i, (dy, dx) ->
            NearbyPlaceItem(
                "p$i", "มัสยิดที่ ${i + 1}", "ถนนรามคำแหง", NearbyPlaceCategory.MOSQUE,
                here.latitude + dy, here.longitude + dx, 0.5 + i
            )
        }
        try {
            for ((label, surfaceW, surfaceH, visible) in homeGeometries) {
                val pres = openHome(surfaceW, surfaceH, visible)
                val root = pres.getRootContainerForTest()
                pres.setNearbyOverlayForTest(NearbyPlacesUiState(mosques = places))
                layoutTwice(root, surfaceW, surfaceH)
                var found: CarMapView? = null
                walkVisibleViews(pres.getNearbyOverlayForTest()) { if (it is CarMapView) found = it }
                val map = requireNotNull(found) { "$label: no map" }
                assertTrue("$label: map too small (${map.width}×${map.height})", map.height > 160 && map.width > 300)
                places.forEach {
                    val x = map.screenX(it.longitude)
                    val y = map.screenY(it.latitude)
                    assertTrue("$label: pin ${it.id} off the map", x > 0 && x < map.width && y > 0 && y < map.height)
                }
                val target = places[2]
                for (action in listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP)) {
                    val event = MotionEvent.obtain(
                        0, 0, action, map.screenX(target.longitude), map.screenY(target.latitude), 0
                    )
                    map.dispatchTouchEvent(event)
                    event.recycle()
                }
                assertEquals("$label: tap", target.id, map.selected?.id)
                layoutTwice(root, surfaceW, surfaceH)
                assertNoCrushedTextViews(pres.getNearbyOverlayForTest(), "car_map_$label")
                saveCroppedBitmap(root, surfaceW, surfaceH, visible, "car_map_$label.png")
                pres.dismiss()
            }
        } finally {
            com.ruchdir.muslimauto.home.MapTiles.override = null
        }
    }

    @Test
    fun ayatAlKursiStartsAsAFavouriteAndStaysRemoved() {
        val app = ApplicationProvider.getApplicationContext<android.app.Application>()
        val quran = com.ruchdir.muslimauto.home.QuranRepository
        app.getSharedPreferences("muslimauto_daily_quran", 0).edit().clear().commit()
        quran.seedDefaultFavorite(app)
        val seeded = quran.favorites(app).single()
        org.junit.Assert.assertEquals("2:255", seeded.verseKey)
        org.junit.Assert.assertTrue(seeded.arabicUthmani.isNotBlank() && seeded.translationTh.isNotBlank())
        quran.toggleBookmark(app, seeded)
        quran.seedDefaultFavorite(app)
        org.junit.Assert.assertTrue(quran.favorites(app).isEmpty())
    }

    @Test
    fun favouriteAyahsPageFitsEveryScreen() {
        val app = ApplicationProvider.getApplicationContext<android.app.Application>()
        val quran = com.ruchdir.muslimauto.home.QuranRepository
        listOf(36 to 1, 2 to 255).forEach { (surah, ayah) ->
            quran.toggleBookmark(
                app,
                com.ruchdir.muslimauto.home.DailyQuranAyah(
                    "$surah:$ayah", surah, if (surah == 36) "Ya-Sin" else "Al-Baqarah", "",
                    quran.getSurahVersesOffline(app, surah)[ayah - 1].arabic, quran.getSurahVersesOffline(app, surah)[ayah - 1].translationTh,
                    "Allah - there is no deity except Him", null, ""
                )
            )
        }
        try {
            for ((label, surfaceW, surfaceH, visible) in homeGeometries) {
                val pres = openHome(surfaceW, surfaceH, visible)
                val root = pres.getRootContainerForTest()
                pres.setFavoritesVisibleForTest(true)
                layoutTwice(root, surfaceW, surfaceH)
                var page: CarFavoritesView? = null
                walkVisibleViews(root) { if (it is CarFavoritesView) page = it }
                val shown = requireNotNull(page) { "$label: page not shown" }
                assertNoCrushedTextViews(shown, "car_favorites_$label")
                saveCroppedBitmap(root, surfaceW, surfaceH, visible, "car_favorites_$label.png")
                // While it is recited: large, one word in gold.
                val words = quran.getSurahVersesOffline(app, 2)[254].words
                shown.bind(
                    quran.favorites(app),
                    com.ruchdir.muslimauto.home.FavoritesPlayback("2:255", words = words, activeWord = 2),
                    true
                )
                layoutTwice(root, surfaceW, surfaceH)
                assertNoCrushedTextViews(shown, "car_favorites_playing_$label")
                saveCroppedBitmap(root, surfaceW, surfaceH, visible, "car_favorites_playing_$label.png")
                pres.dismiss()
            }
        } finally {
            quran.favorites(app).forEach { quran.toggleBookmark(app, it) }
        }
    }

    @Test
    fun verifyTafsirView_allGeometries() {
        for ((label, surfaceW, surfaceH, visible) in homeGeometries) {
            val pres = openHome(surfaceW, surfaceH, visible)
            val root = pres.getRootContainerForTest()
            walkVisibleViews(root) {
                val tile = it as? TextView ?: return@walkVisibleViews
                if (CarHomeTile.entries.any { entry -> entry.thLabel == tile.text.toString() }) {
                    assertEquals("car_tafsir_$label: tile '${tile.text}' is cut", 0, tile.layout.getEllipsisCount(0))
                }
            }
            pres.setTafsirVisibleForTest(true)
            layoutTwice(root, surfaceW, surfaceH)
            var found: CarTafsirView? = null
            walkVisibleViews(root) { if (it is CarTafsirView) found = it }
            val view = requireNotNull(found)
            val bar = pres.getSurahMiniBarForTest()
            assertNoCrushedTextViews(view, "car_tafsir_$label")
            walkVisibleViews(view) { child ->
                if (child !is Button && child !is ImageButton) return@walkVisibleViews
                val rect = rectInRoot(child, root)
                assertTrue(
                    "car_tafsir_$label: '${child.contentDescription}' ($rect) is clipped",
                    child.width > 0 && child.height > 0 && visible.contains(rect)
                )
                assertTrue(
                    "car_tafsir_$label: the Qur'an bar covers the page",
                    bar.visibility != View.VISIBLE
                )
                if (child !is Button) return@walkVisibleViews
                val layout = requireNotNull(child.layout)
                assertTrue(
                    "car_tafsir_$label: '${child.text}' does not fit",
                    layout.lineCount == 1 && layout.getLineWidth(0) <= child.width
                )
            }
            saveCroppedBitmap(root, surfaceW, surfaceH, visible, "car_tafsir_$label.png")
            // Reciting an Ayah, then speaking its meaning and a piece of commentary.
            val state = TafsirRepository.state.value
            val samples = mapOf(
                "arabic" to state.copy(playing = true, stepIndex = 0, activeWord = 0),
                "meaning" to state.copy(stepIndex = 1),
                "commentary" to state.copy(stepIndex = state.steps.indexOfFirst { it.part == TafsirPart.TAFSIR } + 2)
            )
            var shownReader: TafsirReader? = null
            walkVisibleViews(view) { if (it is TafsirReader) shownReader = it }
            val reader = requireNotNull(shownReader)
            samples.forEach { (name, sample) ->
                view.render(sample)
                layoutTwice(root, surfaceW, surfaceH)
                assertTrue("car_tafsir_${name}_$label: text is small (${reader.bodySp}sp)", reader.bodySp >= 34)
                assertTrue("car_tafsir_${name}_$label: needs scrolling", reader.getChildAt(0).height <= reader.height)
                saveCroppedBitmap(root, surfaceW, surfaceH, visible, "car_tafsir_${name}_$label.png")
            }
            pres.dismiss()
        }
    }

    @Test
    fun verifyPrayerTimesView_allGeometries() {
        for ((label, surfaceW, surfaceH, visible) in homeGeometries) {
            val pres = openHome(surfaceW, surfaceH, visible)
            val root = pres.getRootContainerForTest()
            pres.setPrayerTimesVisibleForTest(true)
            layoutTwice(root, surfaceW, surfaceH)

            val view = pres.getPrayerTimesViewForTest()
            assertEquals(View.VISIBLE, view.visibility)
            val miniTop = rectInRoot(pres.getSurahMiniBarForTest(), root).top
            walkVisibleViews(view) { child ->
                if (child === view) return@walkVisibleViews
                val rect = rectInRoot(child, root)
                assertTrue(
                    "prayer_$label: $child ($rect) is clipped",
                    child.width > 0 && child.height > 0 && visible.contains(rect) && rect.bottom <= miniTop
                )
                val layout = (child as? TextView)?.layout ?: return@walkVisibleViews
                assertTrue(
                    "prayer_$label: '${child.text}' does not fit: ${layout.getLineWidth(0)}x${layout.height} in ${child.width}x${child.height}",
                    layout.lineCount == 1 && layout.getEllipsisCount(0) == 0 &&
                        layout.height <= child.height + 1
                )
            }
            saveCroppedBitmap(root, surfaceW, surfaceH, visible, "car_prayer_times_$label.png")
            pres.dismiss()
        }
    }

    private data class Geometry(val label: String, val surfaceW: Int, val surfaceH: Int, val visible: Rect)

    private val homeGeometries: List<Geometry>
        get() = listOf(
            Geometry("860x680", 1280, 720, Rect(420, 0, 1280, 680)),
            Geometry("704x560", 1024, 600, Rect(320, 0, 1024, 560)),
            Geometry("1280x720", 1280, 720, Rect(0, 0, 1280, 720)),
            Geometry("1920x720", 1920, 720, Rect(0, 0, 1920, 720))
        )

    private fun assertNoCrushedTextViews(root: View, sceneName: String) {
        val violations = mutableListOf<String>()
        walkVisibleViews(root) { v ->
            if (v is TextView && v.width > 0 && v.height > 0) {
                val txt = v.text?.toString()?.trim().orEmpty()
                if (txt.length >= 4) {
                    val minReasonableWidth = (v.textSize * 2.3f).toInt()
                    val lineCount = v.layout?.lineCount ?: v.lineCount
                    // A short Thai word can be narrower than the threshold and still be whole.
                    val whole = lineCount == 1 && (v.layout?.getEllipsisCount(0) ?: 1) == 0 &&
                        v.paint.measureText(txt) <= v.width - v.paddingLeft - v.paddingRight + 1
                    if (v.width < minReasonableWidth && !whole) {
                        violations += "CRUSHED WIDTH: '$txt' width=${v.width}px < min=${minReasonableWidth}px (textSize=${v.textSize}, lines=$lineCount)"
                    } else if (lineCount >= 3 && v.width < 95 && txt.length <= 20) {
                        violations += "VERTICAL WRAP: '$txt' wrapped into $lineCount lines inside width=${v.width}px"
                    }
                }
            }
            if (v is ImageButton && (v.width <= 0 || v.height <= 0)) {
                violations += "ZERO-SIZE BUTTON: desc='${v.contentDescription}' (${v.width}x${v.height})"
            }
        }
        assertTrue(
            "$sceneName layout violations detected:\n${violations.joinToString("\n")}",
            violations.isEmpty()
        )
    }

    private fun walkVisibleViews(view: View, visitor: (View) -> Unit) {
        if (view.visibility != View.VISIBLE) return
        visitor(view)
        if (view is ViewGroup) {
            for (i in 0 until view.childCount) {
                walkVisibleViews(view.getChildAt(i), visitor)
            }
        }
    }

    private fun rectInRoot(view: View, root: View): Rect {
        var left = 0
        var top = 0
        var cur: View? = view
        while (cur != null && cur !== root) {
            left += cur.left + cur.translationX.toInt()
            top += cur.top + cur.translationY.toInt()
            cur = cur.parent as? View
        }
        return Rect(left, top, left + view.width, top + view.height)
    }

    private fun measureAndLayout(view: View, width: Int, height: Int) {
        val wSpec = View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY)
        val hSpec = View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY)
        view.measure(wSpec, hSpec)
        view.layout(0, 0, width, height)
    }

    private fun saveBitmap(view: View, width: Int, height: Int, fileName: String) {
        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(Color.parseColor("#09090B"))
        nextFrame(view)
        view.draw(canvas)
        audit(view, fileName)
        FileOutputStream(File(previewDir, fileName)).use { out ->
            bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        bmp.recycle()
    }

    private fun sampleKaraokeData(): QuranKaraokeData {
        val sampleVerses = listOf(
            SurahVerseItem(
                verseNumber = 1,
                verseKey = "36:1",
                arabic = "يسٓ",
                words = listOf("يسٓ"),
                translationTh = "ยาซีน",
                translationEn = "Ya, Seen."
            ),
            SurahVerseItem(
                verseNumber = 2,
                verseKey = "36:2",
                arabic = "وَٱلْقُرْءَانِ ٱلْحَكِيمِ",
                words = listOf("وَٱلْقُرْءَانِ", "ٱلْحَكِيمِ"),
                translationTh = "ขอสาบานด้วยอัลกุรอานอันเปี่ยมด้วยวิทยปัญญา",
                translationEn = "By the wise Qur'an."
            ),
            SurahVerseItem(
                verseNumber = 3,
                verseKey = "36:3",
                arabic = "إِنَّكَ لَمِنَ ٱلْمُرْسَلِينَ",
                words = listOf("إِنَّكَ", "لَمِنَ", "ٱلْمُرْسَلِينَ"),
                translationTh = "แท้จริงเจ้านั้นเป็นหนึ่งในบรรดารอซูลอย่างแน่นอน",
                translationEn = "Indeed you, [O Muhammad], are from among the messengers,"
            )
        )
        return QuranKaraokeData(
            surahNumber = 36,
            reciterId = QuranSurahUiState.DEFAULT_RECITER_ID,
            qdcReciterId = 13,
            verses = sampleVerses,
            timingsByVerse = mapOf(
                1 to KaraokeVerseTiming(1, "36:1", 0, 3000, listOf(KaraokeWordSegment(0, 0, 3000))),
                2 to KaraokeVerseTiming(
                    2, "36:2", 3000, 7000,
                    listOf(KaraokeWordSegment(0, 3000, 5000), KaraokeWordSegment(1, 5000, 7000))
                ),
                3 to KaraokeVerseTiming(
                    3, "36:3", 7000, 12000,
                    listOf(
                        KaraokeWordSegment(0, 7000, 8500),
                        KaraokeWordSegment(1, 8500, 10000),
                        KaraokeWordSegment(2, 10000, 12000)
                    )
                )
            ),
            hasExactTimings = true,
            hasExactWordSegments = true,
            isLoadingTimings = false
        )
    }

    private fun sampleAmbientState(): AmbientDashboardState {
        return AmbientDashboardState(
            isLoading = false,
            hasLocationPermission = true,
            locationLabel = "สะพานสูง",
            locationSubLabel = "กรุงเทพมหานคร · ประเทศไทย",
            latitude = 13.7704,
            longitude = 100.6845,
            locationSource = LocationSourceKind.GPS,
            temperatureC = 28.0,
            feelsLikeC = 31.0,
            tempHighC = 33.0,
            tempLowC = 24.0,
            humidityPercent = 52,
            windKmh = 6.0,
            weatherCode = 3,
            pm25 = 12.3,
            pm10 = 13.0,
            usAqi = 65,
            hijriDateLabel = "20 Rajab 1448",
            hijriDateLabelTh = "20 เราะญับ 1448",
            prayerTimes = listOf(
                PrayerTimeEntry(PrayerKey.FAJR, "05:19", 5 * 60 + 19),
                PrayerTimeEntry(PrayerKey.SUNRISE, "06:39", 6 * 60 + 39),
                PrayerTimeEntry(PrayerKey.DHUHR, "12:20", 12 * 60 + 20),
                PrayerTimeEntry(PrayerKey.ASR, "15:40", 15 * 60 + 40),
                PrayerTimeEntry(PrayerKey.MAGHRIB, "18:01", 18 * 60 + 1),
                PrayerTimeEntry(PrayerKey.ISHA, "19:16", 19 * 60 + 16)
            ),
            lastUpdatedMs = System.currentTimeMillis()
        )
    }

    private fun sampleQuranState(): QuranUiState {
        return QuranUiState(
            ayah = DailyQuranAyah(
                verseKey = "14:12",
                surahNumber = 14,
                surahNameEn = "Ibrahim",
                surahNameAr = "ابراهيم",
                arabicUthmani = "وَمَا لَنَا أَلَّا نَتَوَكَّلَ عَلَى ٱللَّهِ وَقَدْ هَدَىٰنَا سُبُلَنَا ۚ وَلَنَصْبِرَنَّ عَلَىٰ مَآ ءَاذَيْتُمُونَا ۚ وَعَلَى ٱللَّهِ فَلْيَتَوَكَّلِ ٱلْمُتَوَكِّلُونَ",
                translationTh = "และทำไมเล่าเราจึงไม่มอบความไว้วางใจแด่อัลลอฮ์ และแน่นอนพระองค์ทรงชี้แนะแนวทางทั้งหลายแก่เรา",
                translationEn = "And why should we not rely upon Allah while He has guided us to our [good] ways?",
                audioUrl = null,
                fetchedDate = "2026-12-29"
            )
        )
    }

    private fun sampleSurahState(): QuranSurahUiState {
        return QuranSurahUiState(
            selectedReciterId = QuranSurahUiState.DEFAULT_RECITER_ID,
            downloadedSurahs = (1..114).toSet(),
            playingSurahNumber = 36,
            playingReciterId = QuranSurahUiState.DEFAULT_RECITER_ID,
            isPaused = false,
            positionMs = 45_000,
            durationMs = 312_000,
            isPlayingOfflineFile = true
        )
    }
}
