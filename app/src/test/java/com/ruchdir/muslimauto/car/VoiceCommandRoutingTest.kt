package com.ruchdir.muslimauto.car

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VoiceCommandRoutingTest {

    @Test
    fun plainQuery_doesNotTriggerYouTubeWithoutKeyword() {
        assertFalse(CarVoiceCommandManager.hasExplicitYouTubeKeyword("เปิดเพลงขับรถ"))
        assertNull(CarVoiceCommandManager.extractExplicitYouTubeQuery("เปิดเพลงขับรถ"))
        assertNull(CarVoiceCommandManager.extractExplicitYouTubeQuery("ค้นหาข่าววันนี้"))
        assertNull(CarVoiceCommandManager.extractExplicitYouTubeQuery("play relaxing jazz"))
    }

    @Test
    fun explicitYouTubeKeyword_extractsCleanSearchQuery() {
        assertTrue(CarVoiceCommandManager.hasExplicitYouTubeKeyword("ค้นหายูทูป ข่าววันนี้"))
        assertEquals("ข่าววันนี้", CarVoiceCommandManager.extractExplicitYouTubeQuery("ค้นหายูทูป ข่าววันนี้"))
        assertEquals("lofi beats", CarVoiceCommandManager.extractExplicitYouTubeQuery("YouTube lofi beats"))
        assertEquals("เพลงขับรถ", CarVoiceCommandManager.extractExplicitYouTubeQuery("เปิดเพลงขับรถ ในยูทูป"))
    }

    @Test
    fun bareYouTubeKeyword_returnsNullQueryForHomeLaunch() {
        assertTrue(CarVoiceCommandManager.hasExplicitYouTubeKeyword("เปิดยูทูป"))
        assertNull(CarVoiceCommandManager.extractExplicitYouTubeQuery("เปิดยูทูป"))
        assertNull(CarVoiceCommandManager.extractExplicitYouTubeQuery("open youtube"))
    }

    @Test
    fun turnOnPhrases_doNotMatchTurnOffKeywords() {
        assertFalse(CarVoiceCommandManager.matchesAny("เปิดกุรอาน", "ปิดกุรอาน"))
        assertFalse(CarVoiceCommandManager.matchesAny("เปิดล็อกภาพ", "ปิดล็อกภาพ"))
        assertTrue(CarVoiceCommandManager.matchesAny("ปิดล็อกภาพ", "ปิดล็อกภาพ"))
        assertTrue(CarVoiceCommandManager.matchesAny("ช่วยปิดอะซาน", "ปิดอะซาน"))
    }

    @Test
    fun shortCommandWords_onlyMatchAsWholeUtterance() {
        assertTrue(CarVoiceCommandManager.isCommandPhrase("ถัดไปครับ", "ถัดไป"))
        assertTrue(CarVoiceCommandManager.isCommandPhrase("next please", "next"))
        assertFalse(CarVoiceCommandManager.isCommandPhrase("ละหมาดถัดไปกี่โมง", "ถัดไป"))
        assertFalse(CarVoiceCommandManager.isCommandPhrase("หาที่พักใกล้ฉัน", "พัก"))
    }

    @Test
    fun youTubeSearch_isRecognisedBeforeGenericKeywords() {
        assertTrue(CarVoiceCommandManager.isYouTubeSearchRequest("ค้นหายูทูป เพลงเบส"))
        assertTrue(CarVoiceCommandManager.isYouTubeSearchRequest("youtube next level"))
        assertFalse(CarVoiceCommandManager.isYouTubeSearchRequest("open youtube"))
        assertFalse(CarVoiceCommandManager.isYouTubeSearchRequest("หยุดยูทูป"))
    }


    @Test
    fun latinSurahAliases_doNotMatchInsideOtherWords() {
        assertNull(CarVoiceCommandManager.parseSurahNumber("nasa documentary"))
        assertEquals(114, CarVoiceCommandManager.parseSurahNumber("an-nas"))
        assertEquals(36, CarVoiceCommandManager.parseSurahNumber("surah yasin"))
    }

    @Test
    fun aSurahNamedOnItsOwn_isPlayed_butOtherSentencesAreNot() {
        assertEquals(36, CarVoiceCommandManager.surahSaidAlone("ยาซีน"))
        assertEquals(36, CarVoiceCommandManager.surahSaidAlone("เปิดยาซีน"))
        assertEquals(18, CarVoiceCommandManager.surahSaidAlone("play al-kahf"))
        assertEquals(2, CarVoiceCommandManager.surahSaidAlone("2"))
        assertNull(CarVoiceCommandManager.surahSaidAlone("เปิดเพลงขับรถ"))
        assertNull(CarVoiceCommandManager.surahSaidAlone("อีก 2 นาที"))
    }

    @Test
    fun namedDua_isTheOneRead() {
        val parse = CarVoiceCommandManager::parseDuaRequest
        assertEquals("leaving_home", parse("ดุอาออกจากบ้าน"))
        assertEquals("leaving_home", parse("อ่านดุอาอฺ ออกจากบ้าน"))
        assertEquals("leaving_home", parse("ดูอาออกจากบ้าน"))
        assertEquals("leaving_home", parse("dua for leaving home"))
        assertEquals("returning_home", parse("ดุอาอ์กลับบ้าน"))
        assertEquals("riding_vehicle", parse("ดุอาขึ้นรถ"))
        assertEquals("rain_dua", parse("ดุอาฝนตก"))
        assertEquals("morning_adhkar", parse("อัซการยามเช้า"))
        assertEquals("evening_adhkar", parse("อัซการเย็น"))
        assertEquals("", parse("เปิดดุอา"))
    }

    @Test
    fun otherRequests_areNotTakenForDua() {
        val parse = CarVoiceCommandManager::parseDuaRequest
        assertNull(parse("ดูอากาศวันนี้"))
        assertNull(parse("ดูอาหารฮาลาล"))
        assertNull(parse("ออกจากบ้าน"))
        assertNull(parse("play an individual song"))
    }
}
