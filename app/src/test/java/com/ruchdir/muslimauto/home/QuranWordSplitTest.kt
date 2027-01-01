package com.ruchdir.muslimauto.home

import org.junit.Assert.assertEquals
import org.junit.Test

class QuranWordSplitTest {

    @Test
    fun pauseMarksAreNotCountedAsWords() {
        val words = splitQuranWords("ذَٰلِكَ ٱلْكِتَـٰبُ لَا رَيْبَ ۛ فِيهِ ۛ هُدًى لِّلْمُتَّقِينَ")
        assertEquals(7, words.size)
        assertEquals("رَيْبَ\u00A0ۛ", words[3])
        assertEquals("هُدًى", words[5])
    }

    @Test
    fun leadingRubElHizbStaysWithTheFirstWord() {
        val words = splitQuranWords("۞ إِنَّ ٱللَّهَ")
        assertEquals(listOf("۞\u00A0إِنَّ", "ٱللَّهَ"), words)
    }
}
