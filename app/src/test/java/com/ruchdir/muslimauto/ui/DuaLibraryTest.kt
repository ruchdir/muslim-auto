package com.ruchdir.muslimauto.ui

import com.ruchdir.muslimauto.home.DuaLibraryRepository
import com.ruchdir.muslimauto.home.DuaRepository
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class DuaLibraryTest {

    private val reply = """{"data":{
        "categories":[{"id":"travel","name":"Travel"}],
        "duas":[{"id":1,"category":"travel","title":"Setting out","arabic":"سَفَر","transliteration":"safar",
            "translation":"A journey","reference":null,"source":"Muslim","repeat":3,"authenticity_note":null}]}}"""

    private fun thai(check: Int) = JSONObject(
        """{"categories":{"travel":{"name":"การเดินทาง","words":"ขับรถ"}},
            "duas":{"1":{"check":$check,"title":"ออกเดินทาง","text":"การเดินทาง"}}}"""
    )

    @Test
    fun thaiIsShownOnlyBesideTheArabicItWasMadeFrom() {
        val own = DuaLibraryRepository.parse(reply, thai("سفر".hashCode()))!!.duas.single()
        assertEquals("ออกเดินทาง", own.titleTh)
        assertEquals("Muslim", own.reference)
        assertEquals("", own.noteEn)

        val changed = DuaLibraryRepository.parse(reply, thai(1))!!.duas.single()
        assertEquals("Setting out", changed.titleTh)
        assertEquals("", changed.translationTh)
    }

    @Test
    fun aReplyWithoutDuasIsNotKept() {
        assertNull(DuaLibraryRepository.parse("""{"success":false}""", null))
        assertNull(DuaLibraryRepository.parse("""{"data":{"categories":[],"duas":[]}}""", null))
    }

    @Test
    fun aGroupsWordsAndEveryTypedWordAreSearched() {
        val library = DuaLibraryRepository.parse(reply, thai("سفر".hashCode()))!!
        val all = duaGroups(DuaRepository.items, library).flatMap { it.duas }
        fun ids(query: String) = searchDuas(all, query, library.categories).map { it.id }
        assertTrue("ummah_1" in ids("ขับรถ"))
        assertTrue("riding_vehicle" in ids("ขับรถ"))
        assertTrue("ummah_1" in ids("journey SETTING"))
        assertTrue(ids("journey zzzz").isEmpty())
        assertEquals(listOf("daily", "travel"), duaGroups(DuaRepository.items, library).map { it.id })
    }
}
