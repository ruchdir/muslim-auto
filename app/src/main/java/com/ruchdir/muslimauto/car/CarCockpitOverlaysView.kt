package com.ruchdir.muslimauto.car

import android.content.Context
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.ruchdir.muslimauto.R
import com.ruchdir.muslimauto.home.AmbientDashboardRepository
import com.ruchdir.muslimauto.home.NearbyPlaceCategory
import com.ruchdir.muslimauto.home.NearbyPlaceItem
import com.ruchdir.muslimauto.home.NearbyPlacesUiState
import com.ruchdir.muslimauto.home.nearbySearchFailed

/**
 * Pure Android View automotive overlay for 1-Tap Mosque & Halal Food discovery and navigation
 * on the Android Auto head unit.
 */
class CarNearbyPlacesOverlayView(
    context: Context,
    private val onSelectCategory: (NearbyPlaceCategory) -> Unit,
    private val onRefresh: () -> Unit,
    private val onQuickMapSearch: (NearbyPlaceCategory) -> Unit,
    private val onNavigatePlace: (NearbyPlaceItem) -> Unit
) : FrameLayout(context) {

    private val fontRegular = context.carFont(R.font.ibm_plex_sans_thai_regular)
    private val fontMedium = context.carFont(R.font.ibm_plex_sans_thai_medium)
    private val fontSemiBold = context.carFont(R.font.ibm_plex_sans_thai_semibold)
    private val fontBold = context.carFont(R.font.ibm_plex_sans_thai_bold)

    private val titleText: TextView
    private val mosqueTabBtn: TextView
    private val halalTabBtn: TextView
    private val refreshBtn: TextView
    private val mapsBtn: TextView
    private val viewBtn: TextView
    private val scroll: ScrollView
    private val mapBox: FrameLayout
    private val map: CarMapView
    private val placeName: TextView
    private val placeDetail: TextView
    private val placeNav: TextView
    private val placeCard: LinearLayout
    private var showList = false
    private var lastBound: Pair<NearbyPlacesUiState, Boolean>? = null

    /** True while the map is what is on the page, so a pinch belongs to it. */
    val isMapShown: Boolean get() = !showList
    private val statusText: TextView
    private val retryBtn: TextView
    private val statusRow: LinearLayout
    private val listContainer: LinearLayout

    init {
        setBackgroundColor(CarPalette.BACKGROUND)
        isClickable = true
        isFocusable = true
        layoutParams = LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT
        )

        val card = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            pagePadding()
            layoutParams = LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }

        titleText = context.pageTitle()
        refreshBtn = context.carButton("") { onRefresh() }
        mapsBtn = context.carButton("") { onQuickMapSearch(currentCategory) }
        viewBtn = context.carButton("") {
            showList = !showList
            lastBound?.let { bind(it.first, it.second) }
        }
        val headerRow = context.pageHeader(titleText, listOf(viewBtn, refreshBtn, mapsBtn))

        mosqueTabBtn = context.carButton("") { onSelectCategory(NearbyPlaceCategory.MOSQUE) }
        halalTabBtn = context.carButton("") { onSelectCategory(NearbyPlaceCategory.HALAL_FOOD) }
        val tabsRow = CarChoiceRow(context, twoLines = true).apply {
            addView(mosqueTabBtn)
            addView(halalTabBtn)
        }

        statusText = TextView(context).apply {
            setTextSize(TypedValue.COMPLEX_UNIT_SP, CarPage.LABEL_SP)
            typeface = fontMedium
            setTextColor(CarPalette.MUTED)
            setPadding(carDp(4), 0, carDp(4), 0)
        }
        retryBtn = context.carButton("ลองใหม่") { onRefresh() }
        statusRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 0, 0, carDp(CarPage.GAP))
            visibility = View.GONE
            addView(statusText, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
            addView(retryBtn)
        }

        scroll = ScrollView(context).apply {
            isVerticalScrollBarEnabled = false
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
        }
        listContainer = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }
        scroll.addView(listContainer)

        map = CarMapView(context) { showPlace(it, lastBound?.second ?: true) }
        placeName = TextView(context).apply {
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f)
            typeface = fontSemiBold
            setTextColor(CarPalette.TEXT)
            isSingleLine = true
            ellipsize = TextUtils.TruncateAt.END
        }
        placeDetail = TextView(context).apply {
            setTextSize(TypedValue.COMPLEX_UNIT_SP, CarPage.SECONDARY_SP)
            typeface = fontRegular
            setTextColor(CarPalette.MUTED)
            isSingleLine = true
            ellipsize = TextUtils.TruncateAt.END
        }
        placeNav = context.carButton("") { map.selected?.let(onNavigatePlace) }
        stylePrimary(placeNav)
        placeCard = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(carDp(4), carDp(8), 0, 0)
            val words = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                addView(placeName)
                addView(placeDetail)
            }
            addView(
                words,
                LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                    marginEnd = carDp(10)
                }
            )
            addView(placeNav)
        }
        val mapButtons = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            addView(mapButton("+", "Zoom in") { map.zoomBy(1) })
            addView(mapButton("−", "Zoom out") { map.zoomBy(-1) })
            addView(mapButton("◎", "Back to my position") { map.recenter() })
        }
        mapBox = FrameLayout(context).apply {
            addView(map, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
            addView(
                mapButtons,
                LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT, Gravity.END or Gravity.TOP)
                    .apply { setMargins(0, carDp(8), carDp(8), 0) }
            )
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
        }

        card.addView(headerRow)
        card.addView(tabsRow, context.pageBlock(bottom = CarPage.GAP))
        card.addView(statusRow)
        card.addView(mapBox)
        card.addView(placeCard)
        card.addView(scroll)
        addView(card)
    }

    private var currentCategory: NearbyPlaceCategory = NearbyPlaceCategory.MOSQUE

    fun bind(state: NearbyPlacesUiState, isThai: Boolean) {
        currentCategory = state.activeCategory
        titleText.text = if (isThai) "สถานที่ใกล้ตัว" else "Nearby places"
        refreshBtn.text = if (isThai) "ค้นหาใหม่" else "Refresh"
        mapsBtn.text = if (isThai) "ค้นใน Maps" else "Open Maps"

        mosqueTabBtn.text = if (isThai) "มัสยิดใกล้ฉัน (${state.mosques.size})" else "Mosques (${state.mosques.size})"
        halalTabBtn.text = if (isThai) "อาหารฮาลาล (${state.halalPlaces.size})" else "Halal Food (${state.halalPlaces.size})"


        styleChoice(mosqueTabBtn, state.activeCategory == NearbyPlaceCategory.MOSQUE)
        styleChoice(halalTabBtn, state.activeCategory == NearbyPlaceCategory.HALAL_FOOD)

        val items = state.activeItems
        listContainer.removeAllViews()

        lastBound = state to isThai
        viewBtn.text = when {
            showList -> if (isThai) "แผนที่" else "Map"
            else -> if (isThai) "รายการ" else "List"
        }
        scroll.visibility = if (showList) View.VISIBLE else View.GONE
        mapBox.visibility = if (showList) View.GONE else View.VISIBLE
        val here = AmbientDashboardRepository.state.value
        map.show(items, here.latitude, here.longitude)
        val chosen = map.selected
        placeCard.visibility = if (showList || chosen == null) View.GONE else View.VISIBLE
        chosen?.let { showPlace(it, isThai) }

        statusRow.visibility = if (items.isEmpty()) View.VISIBLE else View.GONE
        if (items.isEmpty()) {
            val failed = !state.isLoading && !state.errorMessage.isNullOrBlank()
            retryBtn.text = if (isThai) "ลองใหม่" else "Try again"
            retryBtn.visibility = if (failed) View.VISIBLE else View.GONE
            statusText.text = when {
                state.isLoading -> if (isThai) "กำลังค้นหาสถานที่รอบพิกัดรถ..." else "Searching nearby places..."
                failed -> nearbySearchFailed(isThai)
                isThai -> "ไม่พบในบริเวณใกล้เคียง แตะ ค้นใน Maps เพื่อหาบน Google Maps"
                else -> "Nothing found nearby. Tap Open Maps to search Google Maps"
            }
        }
        if (items.isNotEmpty()) {
            items.take(10).forEach { item ->
                listContainer.addView(buildPlaceRow(item, isThai))
            }
            // The map data's licence asks for credit where it is shown.
            listContainer.addView(TextView(context).apply {
                text = if (isThai) "ข้อมูลจาก © OpenStreetMap" else "Data © OpenStreetMap"
                setTextSize(TypedValue.COMPLEX_UNIT_SP, CarPage.SECONDARY_SP)
                typeface = fontRegular
                setTextColor(CarPalette.MUTED)
                setPadding(carDp(4), carDp(2), carDp(4), carDp(2))
            })
        }
    }

    fun moveCar(latitude: Double, longitude: Double) = map.moveCar(latitude, longitude)

    private fun showPlace(place: NearbyPlaceItem, isThai: Boolean) {
        placeName.text = place.name
        placeDetail.text = "${place.formattedDistance(isThai)} · ${place.subtitle}"
        placeNav.text = if (isThai) "นำทาง" else "Navigate"
    }

    private fun mapButton(label: String, description: String, onClick: () -> Unit): TextView =
        context.carTextKey(label, description, onClick).apply {
            (layoutParams as LinearLayout.LayoutParams).bottomMargin = carDp(CarPage.GAP)
        }

    private fun buildPlaceRow(item: NearbyPlaceItem, isThai: Boolean): View {
        val row = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(carDp(12), carDp(10), carDp(12), carDp(10))
            background = roundedFill(CarPalette.KEY, CarPage.CORNER, CarPalette.LINE)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = carDp(8)
            }
            setOnClickListener { onNavigatePlace(item) }
        }

        val distBadge = TextView(context).apply {
            text = item.formattedDistance(isThai)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, CarPage.SECONDARY_SP)
            typeface = fontBold
            setTextColor(CarPalette.HIGHLIGHT)
            isSingleLine = true
            setPadding(carDp(10), carDp(5), carDp(10), carDp(5))
            background = roundedFill(CarPalette.KEY, CarPage.CORNER, CarPalette.OUTLINE)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                marginEnd = carDp(12)
            }
        }

        val textCol = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = carDp(10)
            }
        }
        val nameTv = TextView(context).apply {
            text = item.name
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f)
            typeface = fontSemiBold
            setTextColor(CarPalette.TEXT)
            isSingleLine = true
            ellipsize = TextUtils.TruncateAt.END
        }
        textCol.addView(nameTv)
        if (item.subtitle.isNotBlank()) {
            val subTv = TextView(context).apply {
                text = item.subtitle
                setTextSize(TypedValue.COMPLEX_UNIT_SP, CarPage.SECONDARY_SP)
                typeface = fontRegular
                setTextColor(CarPalette.MUTED)
                isSingleLine = true
                ellipsize = TextUtils.TruncateAt.END
            }
            textCol.addView(subTv)
        }

        val label = if (isThai) "นำทาง" else "Navigate"
        val navBtn = context.carButton(label) { onNavigatePlace(item) }
        stylePrimary(navBtn)
        navBtn.text = navBtn.iconLabel(R.drawable.ic_car_chevron_right, label, trailing = true)

        row.addView(distBadge)
        row.addView(textCol)
        row.addView(navBtn)
        return row
    }
}
