package com.ruchdir.muslimauto.car

import com.ruchdir.muslimauto.home.DuaRepository
import com.ruchdir.muslimauto.home.QuranRepository
import com.ruchdir.muslimauto.home.QuranSurahRepository
import androidx.car.app.AppManager
import androidx.car.app.CarContext
import androidx.car.app.Screen
import androidx.car.app.model.Action
import androidx.car.app.model.ActionStrip
import androidx.car.app.model.CarColor
import androidx.car.app.model.Template
import androidx.car.app.navigation.model.NavigationTemplate
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import com.ruchdir.muslimauto.state.DashBridgeController
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

class DashBridgeMainScreen(carContext: CarContext) : Screen(carContext) {

    private val surfaceManager = CarSurfaceManager(carContext)
    private val appManager: AppManager = carContext.getCarService(AppManager::class.java)
    private var isExiting = false

    init {
        lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onCreate(owner: LifecycleOwner) {
                runCatching { appManager.setSurfaceCallback(surfaceManager) }
                CarAutomationManager.onCarConnected(carContext)
            }

            override fun onDestroy(owner: LifecycleOwner) {
                isExiting = true
                CarAutomationManager.onCarDisconnected()
                runCatching { appManager.setSurfaceCallback(null) }
                surfaceManager.release()
                endCarSession()
            }
        })

        lifecycleScope.launch {
            DashBridgeController.uiState
                .map { it.mode }
                .distinctUntilChanged()
                .collect { mode ->
                    if (!isExiting) {
                        surfaceManager.onModeUpdated(mode)
                    }
                }
        }
    }

    /**
     * Audio and services that belong to the drive, not to one car surface (which Android Auto may
     * destroy and recreate mid-drive). Call after release() so the car reads as disconnected.
     */
    private fun endCarSession() {
        val app = carContext.applicationContext
        runCatching { QuranRepository.stopAudio() }
        runCatching { QuranSurahRepository.stopPlayback() }
        runCatching { DuaRepository.stopSpeaking() }
        runCatching { CarVoiceCommandManager.onCarConnectionChanged(app, false) }
    }

    override fun onGetTemplate(): Template = navigationTemplate()

    companion object {
        /**
         * The action strip must not be empty; Android Auto hides Action.PAN on touch screens, which
         * keeps the corner clear. The same button on the map action strip is what the UX
         * requirements ask of an app that pans its surface.
         */
        internal fun navigationTemplate(): NavigationTemplate {
            val panStrip = ActionStrip.Builder().addAction(Action.PAN).build()
            return NavigationTemplate.Builder()
                .setActionStrip(panStrip)
                .setMapActionStrip(panStrip)
                .setBackgroundColor(CarColor.createCustom(0xFF0B2526.toInt(), 0xFF0B2526.toInt()))
                .build()
        }
    }
}
