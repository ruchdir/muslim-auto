package com.ruchdir.muslimauto.state

import org.junit.Assert.assertEquals
import org.junit.Test

class PhoneTabTest {

    private val state get() = DashBridgeController.uiState.value

    @Test
    fun onlyHomeTakesTheCarScreenWithIt() {
        DashBridgeController.setMode(DashMode.BROWSER)
        for (tab in listOf(PhoneTab.QURAN, PhoneTab.DUA, PhoneTab.QIBLA, PhoneTab.NEARBY, PhoneTab.CAR)) {
            DashBridgeController.selectPhoneTab(tab)
            assertEquals(tab, state.phoneTab)
            assertEquals(DashMode.BROWSER, state.mode)
        }
        DashBridgeController.selectPhoneTab(PhoneTab.HOME)
        assertEquals(PhoneTab.HOME, state.phoneTab)
        assertEquals(DashMode.HOME, state.mode)
    }

    @Test
    fun theCarChangingScreensDoesNotMoveThePhone() {
        DashBridgeController.selectPhoneTab(PhoneTab.DUA)
        DashBridgeController.setMode(DashMode.BROWSER)
        assertEquals(PhoneTab.DUA, state.phoneTab)
        DashBridgeController.setMode(DashMode.HOME)
        assertEquals(PhoneTab.DUA, state.phoneTab)
    }

    @Test
    fun openingYouTubeShowsTheCarTabOnlyWhenThereIsNoCar() {
        DashBridgeController.selectPhoneTab(PhoneTab.QURAN)
        DashBridgeController.setCarSurfaceState(connected = true, width = 1280, height = 720)
        DashBridgeController.requestLoadUrl("https://m.youtube.com")
        assertEquals(PhoneTab.QURAN, state.phoneTab)

        DashBridgeController.setCarSurfaceState(connected = false)
        DashBridgeController.requestLoadUrl("https://m.youtube.com")
        assertEquals(PhoneTab.CAR, state.phoneTab)
    }
}
