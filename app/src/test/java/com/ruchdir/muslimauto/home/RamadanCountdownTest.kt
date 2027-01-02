package com.ruchdir.muslimauto.home

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class RamadanCountdownTest {
    @Test
    fun countsTheDaysToTheNextRamadan() {
        val status = RamadanCountdown.on(LocalDate.of(2027, 1, 2))
        assertEquals(RamadanStatus.Ahead(37, LocalDate.of(2027, 2, 8)), status)
        assertEquals(RamadanStatus.Ahead(1, LocalDate.of(2027, 2, 8)), RamadanCountdown.on(LocalDate.of(2027, 2, 7)))
    }

    @Test
    fun saysWhichDayOfRamadanItIsAndHowFarEidIs() {
        assertEquals(RamadanStatus.During(1, 29), RamadanCountdown.on(LocalDate.of(2027, 2, 8)))
    }

    @Test
    fun afterEidItCountsToTheYearAfter() {
        val status = RamadanCountdown.on(LocalDate.of(2027, 3, 20)) as RamadanStatus.Ahead
        assertEquals(2028, status.startsOn.year)
        assertEquals(1, status.startsOn.monthValue)
    }
}
