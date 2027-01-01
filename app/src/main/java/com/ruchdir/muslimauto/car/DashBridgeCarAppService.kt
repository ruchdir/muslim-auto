package com.ruchdir.muslimauto.car

import androidx.car.app.CarAppService
import androidx.car.app.Session
import androidx.car.app.SessionInfo
import androidx.car.app.validation.HostValidator

/**
 * Android Auto entry point declared under category.NAVIGATION so NavigationTemplate
 * can acquire a custom drawing Surface via SurfaceCallback.
 */
class DashBridgeCarAppService : CarAppService() {

    override fun createHostValidator(): HostValidator {
        // Sideloaded personal-use app supporting Android Auto DHU and head unit hosts.
        return HostValidator.ALLOW_ALL_HOSTS_VALIDATOR
    }

    override fun onCreateSession(sessionInfo: SessionInfo): Session {
        return DashBridgeSession()
    }
}
