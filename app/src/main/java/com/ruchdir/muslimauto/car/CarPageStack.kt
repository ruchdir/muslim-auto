package com.ruchdir.muslimauto.car

import android.view.View
import com.ruchdir.muslimauto.state.DashMode

/** Where a page shows: over every screen, over Home, or over the web browser. */
internal enum class PageScope { ANY, HOME, BROWSER }

/** What a page asks of the Qur'an player: leave it be, no idle one, or none at all. */
internal enum class MiniPlayer { KEEP, NOT_IDLE, HIDE }

/** Something open over one of the car screens, and how the rest of the screen treats it. */
internal class CarOverlayPage(
    val scope: PageScope,
    val isOpen: () -> Boolean,
    val close: () -> Unit,
    /** Kept beside the menu; null when what holds it already is. */
    val besideMenu: View? = null,
    /** Leaves this much room at the bottom for the Qur'an player. */
    val reserve: (Int) -> Unit = {},
    val miniPlayer: () -> MiniPlayer = { MiniPlayer.KEEP },
    val hidesSpeed: Boolean = true,
    val closesOnLeavingHome: Boolean = false,
    val closesOnNavigate: Boolean = false,
    val closesForDua: Boolean = false,
    val scroll: (dx: Int, dy: Int) -> Unit = { _, _ -> },
    val fling: (vy: Int) -> Unit = {}
)

/**
 * Every page of the car screen, listed from the one drawn on top to the one underneath. The menu,
 * the player bar, swipes and Back all read this list, so a new page is described once.
 */
internal class CarPageStack(private val mode: () -> DashMode) {

    var pages: List<CarOverlayPage> = emptyList()

    private fun CarOverlayPage.isShowing(): Boolean = isOpen() && when (scope) {
        PageScope.ANY -> true
        PageScope.HOME -> mode() == DashMode.HOME
        PageScope.BROWSER -> mode() == DashMode.BROWSER
    }

    fun showing(): List<CarOverlayPage> = pages.filter { it.isShowing() }

    fun top(): CarOverlayPage? = pages.firstOrNull { it.isShowing() }

    /** The Home page a swipe belongs to. */
    fun topOfHome(): CarOverlayPage? = pages.firstOrNull { it.scope == PageScope.HOME && it.isOpen() }

    fun closeWhere(wanted: (CarOverlayPage) -> Boolean) {
        pages.filter { wanted(it) && it.isOpen() }.forEach { it.close() }
    }
}
