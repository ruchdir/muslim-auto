package com.ruchdir.muslimauto.state

import org.junit.Assert.assertEquals
import org.junit.Test

class PhoneTabTest {

    private val state get() = DashBridgeController.uiState.value

    @Test
    fun theQuranAndCarTabsLeaveTheCarScreenAsItIs() {
        DashBridgeController.selectPhoneTab(PhoneTab.BROWSER)
        for (tab in listOf(PhoneTab.QURAN, PhoneTab.CAR)) {
            DashBridgeController.selectPhoneTab(tab)
            assertEquals(tab, state.phoneTab)
            assertEquals(DashMode.BROWSER, state.mode)
        }
        DashBridgeController.selectPhoneTab(PhoneTab.HOME)
        assertEquals(PhoneTab.HOME, state.phoneTab)
        assertEquals(DashMode.HOME, state.mode)
    }

    @Test
    fun theCarGoingHomeDoesNotPullThePhoneOffItsOwnTabs() {
        DashBridgeController.selectPhoneTab(PhoneTab.QURAN)
        DashBridgeController.setMode(DashMode.HOME)
        assertEquals(PhoneTab.QURAN, state.phoneTab)

        DashBridgeController.setMode(DashMode.BROWSER)
        assertEquals(PhoneTab.BROWSER, state.phoneTab)
        DashBridgeController.setMode(DashMode.HOME)
        assertEquals(PhoneTab.HOME, state.phoneTab)
    }
}
