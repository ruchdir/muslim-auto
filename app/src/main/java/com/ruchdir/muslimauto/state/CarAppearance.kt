package com.ruchdir.muslimauto.state

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class CarAppearanceState(
    val showMenuLabels: Boolean = false,
    val liquidGlass: Boolean = false
)

/** How the menus on the car screen look. Chosen in Settings on the phone. */
object CarAppearance {

    private const val PREFS = "muslimauto_appearance"
    private const val KEY_LABELS = "menu_labels"
    private const val KEY_GLASS = "liquid_glass"

    private var prefs: SharedPreferences? = null
    private val _state = MutableStateFlow(CarAppearanceState())
    val state: StateFlow<CarAppearanceState> = _state.asStateFlow()

    fun init(context: Context) {
        val stored = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        prefs = stored
        _state.value = CarAppearanceState(
            showMenuLabels = stored.getBoolean(KEY_LABELS, false),
            liquidGlass = stored.getBoolean(KEY_GLASS, false)
        )
    }

    fun setShowMenuLabels(show: Boolean) {
        prefs?.edit()?.putBoolean(KEY_LABELS, show)?.apply()
        _state.update { it.copy(showMenuLabels = show) }
    }

    fun setLiquidGlass(on: Boolean) {
        prefs?.edit()?.putBoolean(KEY_GLASS, on)?.apply()
        _state.update { it.copy(liquidGlass = on) }
    }
}
