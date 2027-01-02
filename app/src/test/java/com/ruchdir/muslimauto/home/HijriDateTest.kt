package com.ruchdir.muslimauto.home

import org.junit.Assert.assertEquals
import org.junit.Test

class HijriDateTest {
    @Test
    fun thaiMonthNamesGoByTheMonthNumber() {
        assertEquals("23 เราะญับ 1448", AmbientDashboardRepository.thaiHijriLabel("23", 7, "1448"))
        assertEquals("3 มุฮัรรอม 1448", AmbientDashboardRepository.thaiHijriLabel("03", 1, "1448"))
        assertEquals("30 ซุลฮิจญะฮ์ 1447", AmbientDashboardRepository.thaiHijriLabel("30", 12, "1447"))
        assertEquals("", AmbientDashboardRepository.thaiHijriLabel("1", 0, "1448"))
        assertEquals("", AmbientDashboardRepository.thaiHijriLabel("", 7, "1448"))
    }

    @Test
    fun theDateFollowsTheLanguageOnScreen() {
        val state = AmbientDashboardState(hijriDateLabel = "23 Rajab 1448", hijriDateLabelTh = "23 เราะญับ 1448")
        assertEquals("23 เราะญับ 1448", state.hijriDate(isThai = true))
        assertEquals("23 Rajab 1448", state.hijriDate(isThai = false))
        assertEquals("23 Rajab 1448", state.copy(hijriDateLabelTh = "").hijriDate(isThai = true))
    }
}
