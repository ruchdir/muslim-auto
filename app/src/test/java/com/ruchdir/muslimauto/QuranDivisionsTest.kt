package com.ruchdir.muslimauto

import androidx.test.core.app.ApplicationProvider
import com.ruchdir.muslimauto.home.QuranDivision
import com.ruchdir.muslimauto.home.QuranDivisions
import com.ruchdir.muslimauto.home.QuranPlace
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class QuranDivisionsTest {
    @Test
    fun divisionsStartWhereTheMadaniMushafStartsThem() {
        val app = ApplicationProvider.getApplicationContext<android.app.Application>()
        fun places(d: QuranDivision) = QuranDivisions.places(app, d)
        assertEquals(604, places(QuranDivision.PAGE).size)
        assertEquals(30, places(QuranDivision.JUZ).size)
        assertEquals(60, places(QuranDivision.HIZB).size)
        assertEquals(556, places(QuranDivision.RUKU).size)
        assertEquals(QuranPlace(2, 2, 1), places(QuranDivision.PAGE)[1])
        assertEquals(QuranPlace(604, 112, 1), places(QuranDivision.PAGE).last())
        assertEquals(QuranPlace(2, 2, 142), places(QuranDivision.JUZ)[1])
        assertEquals(QuranPlace(30, 78, 1), places(QuranDivision.JUZ).last())
        assertEquals(QuranPlace(2, 2, 75), places(QuranDivision.HIZB)[1])
    }
}
