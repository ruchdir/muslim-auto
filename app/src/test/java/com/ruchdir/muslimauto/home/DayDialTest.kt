package com.ruchdir.muslimauto.home

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DayDialTest {

    private fun entry(key: PrayerKey, hour: Int, minute: Int) =
        PrayerTimeEntry(key, "%02d:%02d".format(hour, minute), hour * 60 + minute)

    private val day = listOf(
        entry(PrayerKey.FAJR, 5, 25),
        entry(PrayerKey.SUNRISE, 6, 43),
        entry(PrayerKey.DHUHR, 12, 22),
        entry(PrayerKey.ASR, 15, 38),
        entry(PrayerKey.MAGHRIB, 18, 1),
        entry(PrayerKey.ISHA, 19, 14)
    )

    @Test
    fun noonIsAtTheTopAndMidnightAtTheBottom() {
        assertEquals(270f, DayDial.angle(12 * 60), 0.001f)
        assertEquals(90f, DayDial.angle(0), 0.001f)
        assertEquals(180f, DayDial.angle(6 * 60), 0.001f)
        assertEquals(0f, DayDial.angle(18 * 60), 0.001f)
    }

    @Test
    fun aSweepGoesOnPastMidnight() {
        assertEquals(90f, DayDial.sweep(9 * 60, 15 * 60), 0.001f)
        assertEquals(180f, DayDial.sweep(18 * 60, 6 * 60), 0.001f)
    }

    @Test
    fun daylightRunsFromSunriseToMaghrib() {
        val period = DayDial.period(day, 14 * 60 + 26)
        assertEquals(DayDial.Period(6 * 60 + 43, 18 * 60 + 1, night = false), period)
    }

    @Test
    fun theNightRunsFromMaghribToSunriseOnBothSidesOfMidnight() {
        val night = DayDial.Period(18 * 60 + 1, 6 * 60 + 43, night = true)
        assertEquals(night, DayDial.period(day, 22 * 60))
        assertEquals(night, DayDial.period(day, 3 * 60))
        assertEquals(night, DayDial.period(day, 18 * 60 + 1))
    }

    @Test
    fun thereIsNoArcBeforeTheTimesLoad() {
        assertNull(DayDial.period(emptyList(), 600))
    }

    @Test
    fun sunriseIsNotAPrayerOnTheRing() {
        assertEquals(
            listOf(PrayerKey.FAJR, PrayerKey.DHUHR, PrayerKey.ASR, PrayerKey.MAGHRIB, PrayerKey.ISHA),
            DayDial.prayers(day).map { it.key }
        )
    }

    @Test
    fun theArcRunsFromJustBeforeFajrToAfterIsha() {
        val fajr = 5 * 60 + 20
        val isha = 19 * 60 + 15
        assertEquals(0f, DayDial.along(fajr - 30, fajr, isha), 0.001f)
        assertEquals(1f, DayDial.along(isha + 45, fajr, isha), 0.001f)
        assertTrue(DayDial.along(2 * 60, fajr, isha) < 0f)
        assertTrue(DayDial.along(23 * 60, fajr, isha) > 1f)
    }
}
