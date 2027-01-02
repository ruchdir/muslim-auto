package com.ruchdir.muslimauto.home

import java.time.LocalDate
import java.time.chrono.HijrahDate
import java.time.temporal.ChronoField
import java.time.temporal.ChronoUnit

/** Where a day stands against Ramadan. */
sealed interface RamadanStatus {
    data class Ahead(val days: Int, val startsOn: LocalDate) : RamadanStatus
    data class During(val day: Int, val daysToEid: Int) : RamadanStatus
}

/**
 * Counted by the Umm al-Qura calendar, which works offline. The month that is announced after the
 * moon is sighted can differ from it by a day or two, and the screen says so.
 */
object RamadanCountdown {
    private const val RAMADAN = 9
    private const val SHAWWAL = 10

    /** Null only for a date the calendar does not reach. */
    fun on(today: LocalDate): RamadanStatus? = runCatching {
        val hijri = HijrahDate.from(today)
        val year = hijri.get(ChronoField.YEAR)
        val month = hijri.get(ChronoField.MONTH_OF_YEAR)
        if (month == RAMADAN) {
            RamadanStatus.During(
                day = hijri.get(ChronoField.DAY_OF_MONTH),
                daysToEid = daysBetween(today, HijrahDate.of(year, SHAWWAL, 1))
            )
        } else {
            val start = HijrahDate.of(if (month < RAMADAN) year else year + 1, RAMADAN, 1)
            RamadanStatus.Ahead(daysBetween(today, start), LocalDate.ofEpochDay(start.toEpochDay()))
        }
    }.getOrNull()

    private fun daysBetween(from: LocalDate, to: HijrahDate): Int =
        ChronoUnit.DAYS.between(from, LocalDate.ofEpochDay(to.toEpochDay())).toInt()
}
