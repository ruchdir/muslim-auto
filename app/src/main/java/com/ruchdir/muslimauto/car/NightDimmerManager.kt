package com.ruchdir.muslimauto.car

import android.content.Context
import com.ruchdir.muslimauto.home.PrayerKey
import com.ruchdir.muslimauto.home.PrayerTimeEntry
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

enum class NightDimmerMode(val id: String) {
    OFF("off"),
    AUTO_MAGHRIB("auto"),
    ALWAYS_ON("on");

    companion object {
        fun fromId(raw: String?): NightDimmerMode =
            entries.firstOrNull { it.id == raw } ?: OFF
    }
}

data class NightDimmerState(
    val mode: NightDimmerMode = NightDimmerMode.OFF,
    val dimPercent: Int = 25
)

/**
 * Warm eye-comfort Night Dimmer for the Android Auto display.
 * Can automatically dim harsh web/video glare between Maghrib sunset and Fajr dawn
 * using live prayer times (falling back to 18:30–05:45), or run manually on demand.
 */
object NightDimmerManager {

    private const val PREFS_NAME = "muslimauto_night_dimmer"
    private const val KEY_MODE = "dimmer_mode"
    private const val KEY_PERCENT = "dimmer_percent"

    private val _state = MutableStateFlow(NightDimmerState())
    val state: StateFlow<NightDimmerState> = _state.asStateFlow()

    private var appContext: Context? = null

    fun init(context: Context) {
        val app = context.applicationContext
        appContext = app
        reloadFromPrefs(app)
    }

    fun reloadFromPrefs(context: Context) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        _state.value = NightDimmerState(
            mode = NightDimmerMode.fromId(prefs.getString(KEY_MODE, NightDimmerMode.OFF.id)),
            dimPercent = prefs.getInt(KEY_PERCENT, 25).coerceIn(10, 60)
        )
    }

    fun setMode(mode: NightDimmerMode) {
        _state.update { it.copy(mode = mode) }
        savePrefs()
    }

    fun setDimPercent(percent: Int) {
        _state.update { it.copy(dimPercent = percent.coerceIn(10, 60)) }
        savePrefs()
    }

    internal fun computeOverlayAlpha(
        state: NightDimmerState,
        nowMinutesOfDay: Int,
        prayerTimes: List<PrayerTimeEntry>
    ): Float {
        val active = when (state.mode) {
            NightDimmerMode.OFF -> false
            NightDimmerMode.ALWAYS_ON -> true
            NightDimmerMode.AUTO_MAGHRIB -> {
                val maghribMin = prayerTimes.firstOrNull { it.key == PrayerKey.MAGHRIB }?.minutesOfDay
                    ?: (18 * 60 + 30)
                val fajrMin = prayerTimes.firstOrNull { it.key == PrayerKey.FAJR }?.minutesOfDay
                    ?: (5 * 60 + 45)
                nowMinutesOfDay >= maghribMin || nowMinutesOfDay < fajrMin
            }
        }
        return if (active) (state.dimPercent.coerceIn(10, 60) / 100f) else 0f
    }

    private fun savePrefs() {
        val ctx = appContext ?: return
        val s = _state.value
        ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_MODE, s.mode.id)
            .putInt(KEY_PERCENT, s.dimPercent)
            .apply()
    }
}
