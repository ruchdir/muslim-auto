package com.ruchdir.muslimauto.car

import com.ruchdir.muslimauto.home.QuranSurahUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SurahNameAndWakeTest {

    private fun surah(text: String) = CarVoiceCommandManager.parseSurahNumber(text)

    @Test
    fun thaiAndLatinNamesOfEverySurahAreFound() {
        QuranSurahUiState.BUILTIN_SURAHS.forEach {
            assertEquals(it.nameSimple, it.number, surah("surah " + it.nameSimple.lowercase()))
        }
        mapOf(
            "เปิดซูเราะห์อัลมุลก์" to 67, "เปิดซูเราะฮ์ อันนะบะอ์ หน่อยครับ" to 78, "ซูเราะมุลก์" to 67,
            "เปิดซูเราะห์ลุกมาน" to 31, "ฟังซูเราะห์อัลวากิอะฮ์" to 56, "เปิดซูเราะห์ฮูด" to 11,
            "เปิดซูเราะห์นูฮ์" to 71, "เปิดซูเราะห์อัรเราะหฺมาน" to 55, "เปิดซูเราะห์อัลกะห์ฟี" to 18,
            "เปิดซูเราะห์อันนาส" to 114, "เปิดซูเราะห์อัศศ็อฟ" to 61, "เปิดซูเราะห์อัศศ็อฟฟาต" to 37,
            "เปิดซูเราะห์อิคลาส" to 112, "อัลกุรอาน ซูเราะห์ยาซีน" to 36, "เปิดซูเราะห์ที่ ๓๖" to 36,
            "เปิดซูเราะห์ที่สามสิบหก" to 36, "เปิดซูเราะห์ 18" to 18, "เปิดยาซีน" to 36, "อ่านมุลก์" to 67,
            "surah yasin" to 36, "an-nas" to 114
        ).forEach { (text, number) -> assertEquals(text, number, surah(text)) }
    }

    @Test
    fun otherRequestsAreNotTakenForASurah() {
        listOf("nasa documentary", "เปิดเพลงขับรถ", "เปิดช่อง 7", "เปิดกุรอาน", "เล่นกุรอานต่อ", "หามัสยิด")
            .forEach { assertNull(it, surah(it)) }
    }

    @Test
    fun wakePhraseWorksAloneOrFollowedByACommandWithoutSpaces() {
        fun command(text: String) = CarVoiceCommandManager.matchWake(text, listOf("ฮาน", "han"))?.trailingCommand
        assertEquals("", command("สวัสดี ฮาน"))
        assertEquals("", command("สวัสดีฮั่น"))
        assertEquals("", command("ไฮฮาน"))
        assertEquals("", command("ไฮ ฮาน"))
        assertEquals("", command("ฮัลโหลฮาน"))
        assertEquals("", command("hi han"))
        assertEquals("", command("ดีฮาน"))
        assertEquals("เปิดยาซีน", command("ดีฮันเปิดยาซีน"))
        assertNull(command("ดีใจด้วย"))
        assertNull(command("อากาศ ดีมาก"))
        assertNull(command("ดีฮาล์ฟ"))
        assertEquals("เปิดซูเราะห์ยาซีน", command("สวัสดีฮานเปิดซูเราะห์ยาซีน"))
        assertEquals("bass boost", command("hello han bass boost"))
        assertNull(command("สวัสดีฮานอย"))
        assertNull(command("สวัสดีครับทุกคน"))
        assertNull(command("hello handsome"))
    }
}
