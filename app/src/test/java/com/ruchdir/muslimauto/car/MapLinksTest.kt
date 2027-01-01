package com.ruchdir.muslimauto.car

import org.junit.Assert.assertEquals
import org.junit.Test

class MapLinksTest {

    @Test
    fun aPlaceOpensDirectionsToIt() {
        assertEquals(
            "https://www.google.com/maps/dir/?api=1&destination=13.750000,100.500000",
            MapLinks.forBrowser("geo:13.750000,100.500000?q=13.750000,100.500000(Mosque)")
        )
    }

    @Test
    fun aSearchStaysASearchNearTheCar() {
        assertEquals(
            "https://www.google.com/maps/search/EV+charging+station/@13.75000,100.50000,14z",
            MapLinks.forBrowser("geo:13.75000,100.50000?q=EV%20charging%20station")
        )
        assertEquals(
            "https://www.google.com/maps/search/?api=1&query=%E0%B8%A1%E0%B8%B1%E0%B8%AA",
            MapLinks.forBrowser("geo:0,0?q=%E0%B8%A1%E0%B8%B1%E0%B8%AA")
        )
    }

    @Test
    fun webLinksAreLeftAlone() {
        assertEquals("https://m.youtube.com/", MapLinks.forBrowser("https://m.youtube.com/"))
    }
}
