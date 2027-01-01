package com.ruchdir.muslimauto

import com.ruchdir.muslimauto.home.AyahQuery
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AyahQueryTest {
    @Test
    fun findsASurahAndAyahHoweverItIsWritten() {
        assertEquals(AyahQuery(1, 1), AyahQuery.parse("1:1"))
        assertEquals(AyahQuery(2, 255), AyahQuery.parse("2 255"))
        assertEquals(AyahQuery(2, 255), AyahQuery.parse("๒:๒๕๕"))
        assertEquals(AyahQuery(1, 1), AyahQuery.parse("ฟาติฮะ อายะที่1"))
        assertEquals(AyahQuery(36, 9), AyahQuery.parse("เปิดซูเราะ ยาซีน อายะฮ์ 9"))
        assertEquals(AyahQuery(2, 255), AyahQuery.parse("อายะกุรซี"))
        assertEquals(AyahQuery(18, 10), AyahQuery.parse("kahf 10"))
        assertEquals(AyahQuery(36, null), AyahQuery.parse("ยาซีน"))
        assertNull(AyahQuery.parse("1:8"))
        assertNull(AyahQuery.parse("115:1"))
        assertNull(AyahQuery.parse("เปิดแอร์"))
    }
}
