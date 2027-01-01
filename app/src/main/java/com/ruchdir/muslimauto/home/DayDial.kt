package com.ruchdir.muslimauto.home

/**
 * Where things sit on the 24-hour dial, shared by the car and the phone: noon at the top,
 * midnight at the bottom, clockwise. Angles are measured as a Canvas does, from three o'clock.
 */
object DayDial {
    private const val DAY = 24 * 60

    fun angle(minutesOfDay: Int): Float = (minutesOfDay.mod(DAY) * 360f / DAY + 90f) % 360f

    fun sweep(fromMinutes: Int, toMinutes: Int): Float = (toMinutes - fromMinutes).mod(DAY) * 360f / DAY

    /** The stretch of the ring the present moment falls in: daylight, or the night. */
    data class Period(val fromMinutes: Int, val toMinutes: Int, val night: Boolean)

    /** Null until both ends of the day are known. */
    fun period(entries: List<PrayerTimeEntry>, nowMinutes: Int): Period? {
        fun at(key: PrayerKey) = entries.firstOrNull { it.key == key }?.minutesOfDay
        val rise = at(PrayerKey.SUNRISE) ?: at(PrayerKey.FAJR) ?: return null
        val set = at(PrayerKey.MAGHRIB) ?: return null
        return if (nowMinutes in rise until set) Period(rise, set, night = false)
        else Period(set, rise, night = true)
    }

    /** The five prayers, without sunrise, which is marked on the ring only by where daylight starts. */
    fun prayers(entries: List<PrayerTimeEntry>): List<PrayerTimeEntry> =
        entries.filter { it.key != PrayerKey.SUNRISE }
}
