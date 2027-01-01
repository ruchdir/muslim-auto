package com.ruchdir.muslimauto.ui

import com.ruchdir.muslimauto.home.DuaRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DuaSearchTest {

    private fun ids(query: String) = searchDuas(DuaRepository.items, query).map { it.id }

    @Test
    fun anEmptySearchShowsEveryDua() {
        assertEquals(DuaRepository.items.map { it.id }, ids("  "))
    }

    @Test
    fun findsByThaiOrEnglishTitle() {
        assertTrue("leaving_home" in ids("ออกจากบ้าน"))
        assertTrue("leaving_home" in ids("LEAVING"))
    }

    @Test
    fun findsArabicTypedWithoutVowelMarks() {
        assertTrue("leaving_home" in ids("بسم الله توكلت"))
    }

    @Test
    fun nothingMatchesNonsense() {
        assertTrue(ids("zzzz").isEmpty())
    }
}
