package com.ruchdir.muslimauto

import android.app.Application
import com.ruchdir.muslimauto.browser.WebAdBlockManager
import com.ruchdir.muslimauto.car.CarAutomationManager
import com.ruchdir.muslimauto.car.CarVoiceCommandManager
import com.ruchdir.muslimauto.car.DrivingSafetyManager
import com.ruchdir.muslimauto.car.NightDimmerManager
import com.ruchdir.muslimauto.home.DuaRepository
import com.ruchdir.muslimauto.home.QuranRepository
import com.ruchdir.muslimauto.playback.BackgroundPlayback
import com.ruchdir.muslimauto.state.CarAppearance
import com.ruchdir.muslimauto.state.DashBridgeController

class DashBridgeApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        CarAppearance.init(this)
        DrivingSafetyManager.init(this)
        CarAutomationManager.init(this)
        CarVoiceCommandManager.init(this)
        WebAdBlockManager.init(this)
        NightDimmerManager.init(this)
        DashBridgeController.init(this)
        DuaRepository.init(this)
        QuranRepository.prewarmOfflinePackAsync(this)
        BackgroundPlayback.init(this)
    }
}
