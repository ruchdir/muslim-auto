package com.ruchdir.muslimauto

import com.ruchdir.muslimauto.home.KaraokeVerseTiming
import com.ruchdir.muslimauto.home.KaraokeWordSegment
import com.ruchdir.muslimauto.home.QuranKaraokeSyncRepository
import com.ruchdir.muslimauto.home.SurahVerseItem
import com.ruchdir.muslimauto.home.TafsirPart
import com.ruchdir.muslimauto.home.TafsirPassage
import com.ruchdir.muslimauto.home.TafsirRepository
import com.ruchdir.muslimauto.home.TafsirSurah
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertNull
import kotlinx.coroutines.runBlocking
import java.security.MessageDigest
import com.ruchdir.muslimauto.home.TafsirStep
import com.ruchdir.muslimauto.home.TafsirAudioStore
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class TafsirTest {

    @Test
    fun theWholeOfJuz30IsBundled() {
        val surahs = TafsirRepository.load(RuntimeEnvironment.getApplication())
        assertEquals((78..114).toList(), surahs.map { it.number })
        for (surah in surahs) {
            var next = 1
            for (passage in surah.passages) {
                assertEquals("surah ${surah.number}", next, passage.from)
                assertTrue("surah ${surah.number}", passage.text.isNotBlank())
                assertFalse("footnote left in ${surah.number}", passage.text.contains("[^"))
                next = passage.to + 1
            }
        }
    }

    @Test
    fun eachAyahIsFollowedByItsMeaningAndTheTafsirComesLast() {
        val surah = TafsirSurah(112, "อัลอิคลาศ", listOf(TafsirPassage(1, 2, "คำอธิบาย")))
        val verses = mapOf(1 to verse(1, "หนึ่ง"), 2 to verse(2, "สอง"))
        val all = TafsirRepository.steps(surah, TafsirPart.entries.toSet(), verses)
        assertEquals(listOf("112:1", "หนึ่ง", "112:2", "สอง", "คำอธิบาย"), all.map { it.text })
        assertEquals(listOf(0, 0, 1, 1, 2), all.map { it.unit })
        val only = TafsirRepository.steps(surah, setOf(TafsirPart.TAFSIR), verses)
        assertEquals(listOf(TafsirPart.TAFSIR), only.map { it.part })
    }

    @Test
    fun theLitWordMovesThroughTheAyah() {
        val words = listOf("aa", "bb", "cc")
        assertEquals(0, QuranKaraokeSyncRepository.wordAt(words, null, 0f))
        assertEquals(2, QuranKaraokeSyncRepository.wordAt(words, null, 0.9f))
        val timing = KaraokeVerseTiming(
            1, "112:1", 1000, 2000,
            listOf(KaraokeWordSegment(0, 1000, 1100), KaraokeWordSegment(1, 1100, 2000))
        )
        assertEquals(1, QuranKaraokeSyncRepository.wordAt(words, timing, 0.5f))
    }

    private fun verse(number: Int, thai: String) =
        SurahVerseItem(number, "112:$number", "كلمة", listOf("كلمة"), thai, "")

    @Test
    fun longTextIsCutIntoPiecesWithoutLosingAny() {
        val text = (1..200).joinToString(" ") { "คำที่$it" } + "\nย่อหน้าใหม่"
        val chunks = TafsirRepository.chunks(text)
        assertTrue(chunks.all { it.length <= 260 })
        assertEquals(text.replace('\n', ' '), chunks.joinToString(" "))
    }

    @Test
    fun arabicScriptAndSymbolsAreNotSpelledOutInThai() {
        val spoken = TafsirRepository.spoken("ท่านนบี ﷺ กล่าวว่า \"قُلْ\" ﴿อัลลอฮฺ﴾")
        assertEquals("ท่านนบี ศ็อลลัลลอฮุอะลัยฮิวะสัลลัม กล่าวว่า อัลลอฮ", spoken)
    }

    @Test
    fun recordingsAreListedByTheirSurahNumber() {
        val listing = TafsirAudioStore.parseListing(
            """[{"name":"103.mp3","sha":"abc","size":10},{"name":"notes.txt","sha":"x","size":1}]"""
        )
        assertEquals(setOf(103), listing.keys)
        assertEquals("abc", listing.getValue(103).sha)
    }

    @Test
    fun aRecordingIsKeptOnlyWhenItArrivedWhole() = runBlocking {
        val app = RuntimeEnvironment.getApplication()
        TafsirAudioStore.resetForTest()
        val bytes = "not really sound".toByteArray()
        val sha = MessageDigest.getInstance("SHA-1")
            .digest("blob ${bytes.size}\u0000".toByteArray() + bytes)
            .joinToString("") { "%02x".format(it) }
        var sent = bytes.copyOf(4)
        TafsirAudioStore.fetch = { _, _, raw ->
            if (raw) sent.inputStream()
            else """[{"name":"103.mp3","sha":"$sha","size":${bytes.size}}]""".byteInputStream()
        }
        TafsirAudioStore.setToken(app, "test-token")
        assertNull(TafsirAudioStore.file(app, 103))
        sent = bytes
        assertArrayEquals(bytes, TafsirAudioStore.file(app, 103)!!.readBytes())
        assertEquals(setOf(103), TafsirAudioStore.state.value.downloaded)
        assertNull(TafsirAudioStore.file(app, 104))
        TafsirAudioStore.resetForTest()
    }

    @Test
    fun theRecordedTextMovesByItsShareOfTheLetters() {
        val steps = listOf(
            TafsirStep(TafsirPart.ARABIC, 0, 1, 1, "103:1"),
            TafsirStep(TafsirPart.TAFSIR, 1, 1, 3, "aaaaaaaaaa"),
            TafsirStep(TafsirPart.TAFSIR, 1, 1, 3, "bbbbbbbbbbbbbbbbbbbbbbbbbbbbbb")
        )
        assertEquals(mapOf(1 to 0f, 2 to 0.25f), TafsirRepository.shares(steps))
    }
}
