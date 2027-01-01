package com.ruchdir.muslimauto.car

import com.ruchdir.muslimauto.state.AppLanguage
import kotlinx.coroutines.launch
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CoroutineScope
import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Handler
import android.os.Looper
import com.ruchdir.muslimauto.home.AdhanAudioMode
import com.ruchdir.muslimauto.home.AdhanPlayerManager
import com.ruchdir.muslimauto.home.AmbientDashboardRepository
import com.ruchdir.muslimauto.home.DuaRepository
import com.ruchdir.muslimauto.home.PrayerKey
import com.ruchdir.muslimauto.home.PrayerTimeEntry
import com.ruchdir.muslimauto.home.QuranSurahRepository
import com.ruchdir.muslimauto.state.DashBridgeController
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.time.LocalDate
import java.time.LocalTime

data class CarAutomationState(
    val autoPlayTravelDua: Boolean = false,
    val autoTravelDuaOncePerDay: Boolean = true,
    val autoResumeSurahOnCarConnect: Boolean = false,
    val prayerAlertEnabled: Boolean = true,
    val prayerAlertMinutesBefore: Int = 5,
    val prayerAlertChimeEnabled: Boolean = true,
    val adhanAudioMode: AdhanAudioMode = AdhanAudioMode.SHORT,
    val pauseMediaDuringAdhan: Boolean = true
)

data class ActivePrayerAlert(
    val prayerKey: PrayerKey,
    val timeLabel: String,
    val minutesRemaining: Int,
    val dateKey: String
)

/**
 * Coordinates smart automotive automation when Android Auto connects:
 * 1. Optional Auto-Play of Riding/Driving Du'a (natural studio voice) with once-per-day guard.
 * 2. Optional Auto-Resume of the last paused Qur'an Surah from its saved position.
 * 3. Live Prayer Time alert banner + optional offline Makkah Adhan audio with auto media pause/resume.
 */
object CarAutomationManager {

    private const val PREFS_NAME = "muslimauto_car_automation"
    private const val KEY_AUTO_TRAVEL_DUA = "auto_play_travel_dua"
    private const val KEY_AUTO_DUA_ONCE_PER_DAY = "auto_dua_once_per_day"
    private const val KEY_LAST_AUTO_DUA_DATE = "last_auto_dua_date"
    private const val KEY_AUTO_RESUME_SURAH = "auto_resume_surah"
    private const val KEY_PRAYER_ALERT_ENABLED = "prayer_alert_enabled"
    private const val KEY_PRAYER_ALERT_LEAD_MIN = "prayer_alert_lead_min"
    private const val KEY_PRAYER_ALERT_CHIME = "prayer_alert_chime"
    private const val KEY_ADHAN_AUDIO_MODE = "adhan_audio_mode"
    private const val KEY_ADHAN_PAUSE_MEDIA = "adhan_pause_media"

    private const val CONNECT_SETTLE_DELAY_MS = 3_500L
    private const val PRAYER_CHECK_INTERVAL_MS = 30_000L
    private const val ALERT_LINGER_MINUTES = 10

    private val _state = MutableStateFlow(CarAutomationState())
    val state: StateFlow<CarAutomationState> = _state.asStateFlow()

    private val _activePrayerAlert = MutableStateFlow<ActivePrayerAlert?>(null)
    val activePrayerAlert: StateFlow<ActivePrayerAlert?> = _activePrayerAlert.asStateFlow()

    private val mainHandler = Handler(Looper.getMainLooper())
    private val refreshScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var appContext: Context? = null
    private var isCarSessionActive = false
    private var pendingConnectRunnable: Runnable? = null
    private var pendingResumeWaitRunnable: Runnable? = null
    private val alertedPrayerKeysToday = mutableSetOf<String>()
    private val adhanPlayedKeysToday = mutableSetOf<String>()
    private var alertedDateKey: String = ""

    private val prayerCheckRunnable = object : Runnable {
        override fun run() {
            appContext?.let { app ->
                val isThai = DashBridgeController.uiState.value.language == AppLanguage.TH
                refreshScope.launch { AmbientDashboardRepository.refreshIfNewDay(app, isThai) }
            }
            if (!isCarSessionActive) return
            checkPrayerAlertNow()
            mainHandler.postDelayed(this, PRAYER_CHECK_INTERVAL_MS)
        }
    }

    fun init(context: Context) {
        val app = context.applicationContext
        appContext = app
        val prefs = app.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        _state.value = CarAutomationState(
            autoPlayTravelDua = prefs.getBoolean(KEY_AUTO_TRAVEL_DUA, false),
            autoTravelDuaOncePerDay = prefs.getBoolean(KEY_AUTO_DUA_ONCE_PER_DAY, true),
            autoResumeSurahOnCarConnect = prefs.getBoolean(KEY_AUTO_RESUME_SURAH, false),
            prayerAlertEnabled = prefs.getBoolean(KEY_PRAYER_ALERT_ENABLED, true),
            prayerAlertMinutesBefore = prefs.getInt(KEY_PRAYER_ALERT_LEAD_MIN, 5).coerceIn(0, 15),
            prayerAlertChimeEnabled = prefs.getBoolean(KEY_PRAYER_ALERT_CHIME, true),
            adhanAudioMode = AdhanAudioMode.fromId(prefs.getString(KEY_ADHAN_AUDIO_MODE, AdhanAudioMode.OFF.id)),
            pauseMediaDuringAdhan = prefs.getBoolean(KEY_ADHAN_PAUSE_MEDIA, true)
        )
    }

    fun setAutoPlayTravelDua(enabled: Boolean) {
        _state.update { it.copy(autoPlayTravelDua = enabled) }
        savePrefs()
    }

    fun setAutoTravelDuaOncePerDay(oncePerDay: Boolean) {
        _state.update { it.copy(autoTravelDuaOncePerDay = oncePerDay) }
        savePrefs()
    }

    fun setAutoResumeSurahOnCarConnect(enabled: Boolean) {
        _state.update { it.copy(autoResumeSurahOnCarConnect = enabled) }
        savePrefs()
    }

    fun setPrayerAlertEnabled(enabled: Boolean) {
        _state.update { it.copy(prayerAlertEnabled = enabled) }
        if (!enabled) _activePrayerAlert.value = null
        savePrefs()
    }

    fun setPrayerAlertMinutesBefore(minutes: Int) {
        _state.update { it.copy(prayerAlertMinutesBefore = minutes.coerceIn(0, 15)) }
        savePrefs()
    }

    fun setPrayerAlertChimeEnabled(enabled: Boolean) {
        _state.update { it.copy(prayerAlertChimeEnabled = enabled) }
        savePrefs()
    }

    fun setAdhanAudioMode(mode: AdhanAudioMode) {
        _state.update { it.copy(adhanAudioMode = mode) }
        if (mode == AdhanAudioMode.OFF) {
            AdhanPlayerManager.stopAdhan(restorePausedMedia = true)
        }
        savePrefs()
    }

    fun setPauseMediaDuringAdhan(enabled: Boolean) {
        _state.update { it.copy(pauseMediaDuringAdhan = enabled) }
        savePrefs()
    }

    fun dismissPrayerAlert() {
        _activePrayerAlert.value = null
        AdhanPlayerManager.stopAdhan(restorePausedMedia = true)
    }

    fun onCarConnected(context: Context) {
        val app = context.applicationContext
        appContext = app
        isCarSessionActive = true

        mainHandler.removeCallbacks(prayerCheckRunnable)
        mainHandler.postDelayed(prayerCheckRunnable, 4_000L)

        pendingConnectRunnable?.let { mainHandler.removeCallbacks(it) }
        pendingResumeWaitRunnable?.let { mainHandler.removeCallbacks(it) }

        val s = _state.value
        if (!s.autoPlayTravelDua && !s.autoResumeSurahOnCarConnect) return

        val connectTask = Runnable {
            pendingConnectRunnable = null
            if (!isCarSessionActive) return@Runnable
            executeConnectAutomation(app)
        }
        pendingConnectRunnable = connectTask
        mainHandler.postDelayed(connectTask, CONNECT_SETTLE_DELAY_MS)
    }

    fun onCarDisconnected() {
        isCarSessionActive = false
        pendingConnectRunnable?.let { mainHandler.removeCallbacks(it) }
        pendingConnectRunnable = null
        pendingResumeWaitRunnable?.let { mainHandler.removeCallbacks(it) }
        pendingResumeWaitRunnable = null
        mainHandler.removeCallbacks(prayerCheckRunnable)
        _activePrayerAlert.value = null
    }

    private fun executeConnectAutomation(app: Context) {
        val s = _state.value
        val today = LocalDate.now().toString()
        val prefs = app.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val lastDuaDate = prefs.getString(KEY_LAST_AUTO_DUA_DATE, null)
        val shouldPlayDua = s.autoPlayTravelDua &&
            (!s.autoTravelDuaOncePerDay || lastDuaDate != today) &&
            DuaRepository.playingDuaId.value == null

        if (shouldPlayDua) {
            val ridingDua = DuaRepository.items.firstOrNull { it.id == "riding_vehicle" }
                ?: DuaRepository.items.firstOrNull()
            if (ridingDua != null) {
                prefs.edit().putString(KEY_LAST_AUTO_DUA_DATE, today).apply()
                DuaRepository.toggleSpeak(app, ridingDua, DashBridgeController.uiState.value.language)
                if (s.autoResumeSurahOnCarConnect) {
                    scheduleResumeAfterDuaFinishes(app)
                }
                return
            }
        }

        if (s.autoResumeSurahOnCarConnect) {
            resumeSurahIfIdle(app)
        }
    }

    private fun scheduleResumeAfterDuaFinishes(app: Context) {
        var pollsRemaining = 45 // up to ~45s max wait
        val waiter = object : Runnable {
            override fun run() {
                if (!isCarSessionActive || pollsRemaining-- <= 0) {
                    pendingResumeWaitRunnable = null
                    return
                }
                if (DuaRepository.playingDuaId.value == null) {
                    pendingResumeWaitRunnable = null
                    resumeSurahIfIdle(app)
                } else {
                    mainHandler.postDelayed(this, 1_000L)
                }
            }
        }
        pendingResumeWaitRunnable = waiter
        mainHandler.postDelayed(waiter, 2_000L)
    }

    private fun resumeSurahIfIdle(app: Context) {
        val surahState = QuranSurahRepository.state.value
        val alreadyPlaying = surahState.playingSurahNumber != null && !surahState.isPaused
        if (!alreadyPlaying && DuaRepository.playingDuaId.value == null) {
            QuranSurahRepository.resumePlayback(app)
        }
    }

    /** Keeps the banner's countdown current and removes it shortly after the prayer starts. */
    private fun refreshActivePrayerAlert() {
        val alert = _activePrayerAlert.value ?: return
        val entry = AmbientDashboardRepository.state.value.prayerTimes
            .firstOrNull { it.key == alert.prayerKey } ?: return
        val now = LocalTime.now()
        val minutesLeft = entry.minutesOfDay - (now.hour * 60 + now.minute)
        _activePrayerAlert.value = when {
            alert.dateKey != LocalDate.now().toString() || minutesLeft < -ALERT_LINGER_MINUTES -> null
            else -> alert.copy(minutesRemaining = minutesLeft.coerceAtLeast(0))
        }
    }

    private fun checkPrayerAlertNow() {
        refreshActivePrayerAlert()
        val s = _state.value
        if (!s.prayerAlertEnabled && s.adhanAudioMode == AdhanAudioMode.OFF) return

        val today = LocalDate.now().toString()
        if (alertedDateKey != today) {
            alertedDateKey = today
            alertedPrayerKeysToday.clear()
            adhanPlayedKeysToday.clear()
        }

        val entries = AmbientDashboardRepository.state.value.prayerTimes
        if (entries.isEmpty()) return

        val now = LocalTime.now()
        val nowMinutes = now.hour * 60 + now.minute

        // 1. Auto-play offline Makkah Adhan at exact prayer entry time (0..1 min window)
        if (s.adhanAudioMode != AdhanAudioMode.OFF) {
            val fardKeys = setOf(
                PrayerKey.FAJR,
                PrayerKey.DHUHR,
                PrayerKey.ASR,
                PrayerKey.MAGHRIB,
                PrayerKey.ISHA
            )
            val adhanEntry = entries.firstOrNull { entry ->
                entry.key in fardKeys &&
                    "${today}_${entry.key.name}" !in adhanPlayedKeysToday &&
                    nowMinutes in entry.minutesOfDay..(entry.minutesOfDay + 1)
            }
            if (adhanEntry != null) {
                val adhanId = "${today}_${adhanEntry.key.name}"
                adhanPlayedKeysToday.add(adhanId)
                alertedPrayerKeysToday.add(adhanId)
                _activePrayerAlert.value = ActivePrayerAlert(
                    prayerKey = adhanEntry.key,
                    timeLabel = adhanEntry.timeText,
                    minutesRemaining = 0,
                    dateKey = today
                )
                appContext?.let { ctx ->
                    AdhanPlayerManager.playAdhan(
                        context = ctx,
                        mode = s.adhanAudioMode,
                        prayerLabel = adhanEntry.key.name,
                        autoPauseAndResumeMedia = s.pauseMediaDuringAdhan
                    )
                }
                return
            }
        }

        if (!s.prayerAlertEnabled) return

        // 2. Pre-prayer countdown banner
        val match = evaluatePrayerAlert(
            entries = entries,
            nowMinutes = nowMinutes,
            leadMinutes = s.prayerAlertMinutesBefore,
            alreadyAlertedKeys = alertedPrayerKeysToday,
            dateKey = today
        ) ?: return

        val alertId = "${today}_${match.prayerKey.name}"
        alertedPrayerKeysToday.add(alertId)
        _activePrayerAlert.value = match
        if (s.prayerAlertChimeEnabled) {
            playGentleAlertChime()
        }
    }

    internal fun evaluatePrayerAlert(
        entries: List<PrayerTimeEntry>,
        nowMinutes: Int,
        leadMinutes: Int,
        alreadyAlertedKeys: Set<String>,
        dateKey: String
    ): ActivePrayerAlert? {
        val fardKeys = setOf(
            PrayerKey.FAJR,
            PrayerKey.DHUHR,
            PrayerKey.ASR,
            PrayerKey.MAGHRIB,
            PrayerKey.ISHA
        )
        for (entry in entries) {
            if (entry.key !in fardKeys) continue
            val alertId = "${dateKey}_${entry.key.name}"
            if (alertId in alreadyAlertedKeys) continue
            val diff = entry.minutesOfDay - nowMinutes
            if (diff in 0..leadMinutes) {
                return ActivePrayerAlert(
                    prayerKey = entry.key,
                    timeLabel = entry.timeText,
                    minutesRemaining = diff,
                    dateKey = dateKey
                )
            }
        }
        return null
    }

    private fun playGentleAlertChime() {
        runCatching {
            val tg = ToneGenerator(AudioManager.STREAM_NOTIFICATION, 60)
            tg.startTone(ToneGenerator.TONE_PROP_BEEP2, 280)
            mainHandler.postDelayed({ runCatching { tg.release() } }, 450L)
        }
    }

    private fun savePrefs() {
        val ctx = appContext ?: return
        val s = _state.value
        ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_AUTO_TRAVEL_DUA, s.autoPlayTravelDua)
            .putBoolean(KEY_AUTO_DUA_ONCE_PER_DAY, s.autoTravelDuaOncePerDay)
            .putBoolean(KEY_AUTO_RESUME_SURAH, s.autoResumeSurahOnCarConnect)
            .putBoolean(KEY_PRAYER_ALERT_ENABLED, s.prayerAlertEnabled)
            .putInt(KEY_PRAYER_ALERT_LEAD_MIN, s.prayerAlertMinutesBefore)
            .putBoolean(KEY_PRAYER_ALERT_CHIME, s.prayerAlertChimeEnabled)
            .putString(KEY_ADHAN_AUDIO_MODE, s.adhanAudioMode.id)
            .putBoolean(KEY_ADHAN_PAUSE_MEDIA, s.pauseMediaDuringAdhan)
            .apply()
    }
}
