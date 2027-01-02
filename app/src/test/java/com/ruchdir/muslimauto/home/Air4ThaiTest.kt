package com.ruchdir.muslimauto.home

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDateTime

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class Air4ThaiTest {
    private val now = LocalDateTime.of(2027, 1, 2, 7, 30)

    private fun station(id: String, lat: Double, value: String, time: String = "07:00", date: String = "2027-01-02") =
        """{"stationID":"$id","nameTH":"สถานี $id","nameEN":"Station $id","lat":"$lat","long":"100.5",
           "AQILast":{"date":"$date","time":"$time","PM25":{"value":"$value"}}}"""

    private fun feed(vararg stations: String) = JSONObject("""{"stations":[${stations.joinToString(",")}]}""")

    @Test
    fun takesTheNearestStationThatHasReportedLately() {
        val feed = feed(
            station("silent", 13.75, "-1"),
            station("stale", 13.751, "20.0", time = "17:00", date = "2027-01-01"),
            station("near", 13.76, "48.8"),
            station("farther", 13.80, "30.0")
        )
        val found = Air4Thai.nearest(feed, 13.75, 100.5, now)
        assertEquals("near", found?.id)
        assertEquals(48.8, found!!.dayMean, 0.001)
    }

    @Test
    fun aStationTooFarAwayIsNotUsed() {
        assertNull(Air4Thai.nearest(feed(station("north", 14.5, "30.0")), 13.75, 100.5, now))
    }

    @Test
    fun readsTheLatestHourThatHasAFigure() {
        val history = JSONObject(
            """{"stations":[{"data":[
                {"DATETIMEDATA":"2027-01-02 05:00:00","PM25":41.9},
                {"DATETIMEDATA":"2027-01-02 06:00:00","PM25":37.9},
                {"DATETIMEDATA":"2027-01-02 07:00:00","PM25":null}]}]}"""
        )
        assertEquals(37.9 to LocalDateTime.of(2027, 1, 2, 6, 0), Air4Thai.latestHour(history, now))
        assertNull(Air4Thai.latestHour(history, now.plusHours(5)))
    }

    @Test
    fun keepsOnlyWhatTheStationMeasures() {
        val feed = JSONObject(
            """{"stations":[{"stationID":"a","lat":"13.75","long":"100.5","AQILast":{
                "date":"2027-01-02","time":"07:00","PM25":{"value":"48.8"},"O3":{"value":"26"},
                "PM10":{"value":"-1"},"AQI":{"aqi":"131"}}}]}"""
        )
        val found = Air4Thai.nearest(feed, 13.75, 100.5, now)!!
        assertEquals(mapOf(Pollutant.O3 to 26.0), found.gases)
        assertEquals(131, found.thaiAqi)
    }

    @Test
    fun worksOutTheUsIndexFromPm25() {
        assertEquals(0, usAqiFromPm25(0.0))
        assertEquals(50, usAqiFromPm25(9.0))
        assertEquals(107, usAqiFromPm25(37.9))
        assertEquals(151, usAqiFromPm25(55.5))
        assertEquals(500, usAqiFromPm25(900.0))
    }

    @Test
    fun isOnlyAskedInAndAroundThailand() {
        assertTrue(Air4Thai.covers(13.75, 100.5))
        assertTrue(Air4Thai.covers(7.0, 100.47))
        assertFalse(Air4Thai.covers(3.139, 101.687))
        assertFalse(Air4Thai.covers(21.42, 39.83))
    }
}
