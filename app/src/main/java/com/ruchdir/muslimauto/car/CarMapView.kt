package com.ruchdir.muslimauto.car

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.RectF
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import com.ruchdir.muslimauto.home.MapProjection
import com.ruchdir.muslimauto.home.MapTiles
import com.ruchdir.muslimauto.home.NearbyPlaceItem
import kotlin.math.floor
import kotlin.math.hypot

/** A small dark map with a pin for each place and a dot for the car. Drag to move, tap a pin. */
internal class CarMapView(
    context: Context,
    private val onSelect: (NearbyPlaceItem) -> Unit
) : View(context) {

    var zoom = 14
        private set
    var centerLatitude = 0.0
        private set
    var centerLongitude = 0.0
        private set
    var selected: NearbyPlaceItem? = null
        private set
    private var places: List<NearbyPlaceItem> = emptyList()
    private var originLatitude = 0.0
    private var originLongitude = 0.0
    private var fitWanted = false

    /** Screen pixels for one map pixel, so that street names stay readable on a dense screen. */
    private val scale = resources.displayMetrics.density.coerceAtLeast(1f)

    // The map is drawn light; inverted and greyed it sits with the black car screens.
    private val tilePaint = Paint(Paint.FILTER_BITMAP_FLAG).apply {
        val dark = ColorMatrix().apply { setSaturation(0f) }
        dark.postConcat(
            ColorMatrix(
                floatArrayOf(
                    -0.85f, 0f, 0f, 0f, 232f,
                    0f, -0.85f, 0f, 0f, 232f,
                    0f, 0f, -0.85f, 0f, 232f,
                    0f, 0f, 0f, 1f, 0f
                )
            )
        )
        colorFilter = ColorMatrixColorFilter(dark)
    }
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = CarPalette.ON_HIGHLIGHT
    }
    private val credit = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = CarPalette.TEXT
        textAlign = Paint.Align.RIGHT
    }

    private val slop = ViewConfiguration.get(context).scaledTouchSlop
    private var downX = 0f
    private var downY = 0f
    private var lastX = 0f
    private var lastY = 0f
    private var moved = false
    private var pinch = 0f

    init {
        setBackgroundColor(CarPalette.CARD)
        contentDescription = "Map"
        isClickable = true
    }

    /** Shows [found] around the car. A new list is framed afresh; the same one keeps the view. */
    fun show(found: List<NearbyPlaceItem>, latitude: Double, longitude: Double) {
        val changed = found.map { it.id } != places.map { it.id }
        places = found
        originLatitude = latitude
        originLongitude = longitude
        if (changed) {
            selected = found.firstOrNull()
            fitWanted = true
            fit()
        }
        invalidate()
    }

    fun moveCar(latitude: Double, longitude: Double) {
        if (latitude == originLatitude && longitude == originLongitude) return
        originLatitude = latitude
        originLongitude = longitude
        invalidate()
    }

    fun recenter() {
        fitWanted = true
        selected = places.firstOrNull()
        selected?.let(onSelect)
        fit()
        invalidate()
    }

    /** The closest zoom that shows the car together with the nearest few places. */
    private fun fit() {
        if (!fitWanted || width == 0 || height == 0) return
        fitWanted = false
        val near = places.take(FIT_COUNT).map { it.latitude to it.longitude }
        val points = near + (originLatitude to originLongitude)
        val margin = dp(36)
        zoom = (MAX_ZOOM downTo MIN_ZOOM).firstOrNull { z ->
            val xs = points.map { MapProjection.x(it.second, z) }
            val ys = points.map { MapProjection.y(it.first, z) }
            (xs.max() - xs.min()) * scale <= width - 2 * margin &&
                (ys.max() - ys.min()) * scale <= height - 2 * margin
        }?.coerceAtMost(if (near.isEmpty()) 14 else 16) ?: MIN_ZOOM
        centerLatitude = (points.maxOf { it.first } + points.minOf { it.first }) / 2
        centerLongitude = (points.maxOf { it.second } + points.minOf { it.second }) / 2
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        fit()
    }

    fun zoomBy(steps: Int) {
        zoom = (zoom + steps).coerceIn(MIN_ZOOM, MAX_ZOOM)
        invalidate()
    }

    private fun panBy(dx: Float, dy: Float) {
        centerLongitude = MapProjection.longitude(MapProjection.x(centerLongitude, zoom) - dx / scale, zoom)
        centerLatitude = MapProjection.latitude(MapProjection.y(centerLatitude, zoom) - dy / scale, zoom)
        invalidate()
    }

    fun screenX(longitude: Double): Float =
        (width / 2 + (MapProjection.x(longitude, zoom) - MapProjection.x(centerLongitude, zoom)) * scale).toFloat()

    fun screenY(latitude: Double): Float =
        (height / 2 + (MapProjection.y(latitude, zoom) - MapProjection.y(centerLatitude, zoom)) * scale).toFloat()

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (width == 0) return
        drawTiles(canvas)

        places.filter { it.id != selected?.id }.asReversed().forEach { drawPin(canvas, it, false) }
        places.firstOrNull { it.id == selected?.id }?.let { drawPin(canvas, it, true) }

        val x = screenX(originLongitude)
        val y = screenY(originLatitude)
        fill.color = CAR_HALO
        canvas.drawCircle(x, y, dp(18), fill)
        fill.color = CAR_DOT
        canvas.drawCircle(x, y, dp(8), fill)
        ring.color = CarPalette.TEXT
        ring.strokeWidth = dp(2)
        canvas.drawCircle(x, y, dp(8), ring)

        // The map data's licence asks for credit where it is shown.
        credit.textSize = dp(11)
        credit.setShadowLayer(dp(2), 0f, 0f, CarPalette.BACKGROUND)
        canvas.drawText("© OpenStreetMap", width - dp(8), height - dp(6), credit)
    }

    private fun drawTiles(canvas: Canvas) {
        val size = MapProjection.TILE * scale
        val left = MapProjection.x(centerLongitude, zoom) * scale - width / 2
        val top = MapProjection.y(centerLatitude, zoom) * scale - height / 2
        val count = 1 shl zoom
        for (tx in floor(left / size).toInt()..floor((left + width) / size).toInt()) {
            for (ty in floor(top / size).toInt()..floor((top + height) / size).toInt()) {
                if (ty < 0 || ty >= count) continue
                val tile = MapTiles.get(context, zoom, Math.floorMod(tx, count), ty) { invalidate() } ?: continue
                val x = (tx * size - left).toFloat()
                val y = (ty * size - top).toFloat()
                canvas.drawBitmap(tile, null, RectF(x, y, x + size, y + size), tilePaint)
            }
        }
    }

    private fun drawPin(canvas: Canvas, place: NearbyPlaceItem, chosen: Boolean) {
        val x = screenX(place.longitude)
        val y = screenY(place.latitude)
        val radius = dp(if (chosen) 14 else 10)
        fill.color = if (chosen) CarPalette.GOLD_CURRENT else CarPalette.HIGHLIGHT
        canvas.drawCircle(x, y, radius, fill)
        ring.color = CarPalette.ON_HIGHLIGHT
        ring.strokeWidth = dp(3)
        canvas.drawCircle(x, y, radius, ring)
        fill.color = CarPalette.ON_HIGHLIGHT
        canvas.drawCircle(x, y, radius / 3, fill)
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = event.x
                downY = event.y
                lastX = event.x
                lastY = event.y
                moved = false
                pinch = 0f
                parent?.requestDisallowInterceptTouchEvent(true)
            }
            MotionEvent.ACTION_POINTER_DOWN -> {
                pinch = spread(event)
                moved = true
            }
            MotionEvent.ACTION_MOVE -> if (event.pointerCount > 1) {
                val now = spread(event)
                if (pinch > 0f && (now > pinch * 1.35f || now < pinch / 1.35f)) {
                    zoomBy(if (now > pinch) 1 else -1)
                    pinch = now
                }
            } else {
                if (hypot(event.x - downX, event.y - downY) > slop) moved = true
                if (moved && pinch == 0f) panBy(event.x - lastX, event.y - lastY)
                lastX = event.x
                lastY = event.y
            }
            MotionEvent.ACTION_UP -> if (!moved) tap(event.x, event.y)
        }
        return true
    }

    private fun spread(event: MotionEvent): Float =
        hypot(event.getX(0) - event.getX(1), event.getY(0) - event.getY(1))

    private fun tap(x: Float, y: Float) {
        val hit = places
            .map { it to hypot(screenX(it.longitude) - x, screenY(it.latitude) - y) }
            .filter { it.second <= dp(32) }
            .minByOrNull { it.second }?.first ?: return
        selected = hit
        onSelect(hit)
        invalidate()
    }

    private fun dp(value: Int): Float = value * resources.displayMetrics.density

    private companion object {
        const val MIN_ZOOM = 8
        const val MAX_ZOOM = 18
        const val FIT_COUNT = 5
        const val CAR_DOT = 0xFF4C8DF6.toInt()
        const val CAR_HALO = 0x404C8DF6
    }
}
