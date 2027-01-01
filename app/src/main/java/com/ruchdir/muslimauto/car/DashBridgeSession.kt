package com.ruchdir.muslimauto.car

import android.content.Intent
import androidx.car.app.Screen
import androidx.car.app.Session

class DashBridgeSession : Session() {

    override fun onCreateScreen(intent: Intent): Screen {
        return DashBridgeMainScreen(carContext)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        // Muslim Auto is a navigation app, so Android Auto can hand map links to it, its own included.
        val url = intent.dataString?.let { MapLinks.forBrowser(it) }
        if (!url.isNullOrBlank()) {
            com.ruchdir.muslimauto.state.DashBridgeController.requestLoadUrl(url)
        }
    }
}
