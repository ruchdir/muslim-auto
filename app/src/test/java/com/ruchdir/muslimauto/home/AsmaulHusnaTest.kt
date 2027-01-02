package com.ruchdir.muslimauto.home

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AsmaulHusnaTest {

    private fun reply(count: Int, arabic: (Int) -> String = { "اسم" }): String {
        val names = JSONArray()
        for (n in 1..count) {
            names.put(
                JSONObject().put("number", n).put("arabic", arabic(n))
                    .put("transliteration", "name $n").put("english", "english $n").put("meaning", "meaning $n")
            )
        }
        return JSONObject().put("data", JSONObject().put("names", names)).toString()
    }

    @Test
    fun onlyAllNinetyNineAreAccepted() {
        assertEquals(99, AsmaulHusnaRepository.parse(reply(99))?.size)
        assertNull(AsmaulHusnaRepository.parse(reply(98)))
        assertNull(AsmaulHusnaRepository.parse("""{"success":false}"""))
    }

    @Test
    fun theMissingShaddaIsPutBack() {
        val names = AsmaulHusnaRepository.parse(reply(99) { if (it == 80) "التَّوَابُ" else "اسم" })!!
        assertEquals("التَّوَّابُ", names[79].arabic)
        // A different name in that place is left as it came.
        assertEquals("اسم", AsmaulHusnaRepository.parse(reply(99))!![79].arabic)
    }

    @Test
    fun aThaiMeaningIsShownOnlyBesideItsOwnName() {
        assertNotNull(AsmaulHusnaThai.meaning(1, "الرَّحْمٰنُ"))
        assertNull(AsmaulHusnaThai.meaning(2, "الرَّحْمٰنُ"))
        assertNull(AsmaulHusnaThai.meaning(100, "اسم"))
    }
}
