package com.ruchdir.muslimauto.home

import android.content.Context
import org.json.JSONObject

/** Where one page, Juz, Hizb or Ruku of the Madani mushaf begins. */
data class QuranPlace(val number: Int, val surah: Int, val ayah: Int)

enum class QuranDivision(val key: String) { PAGE("page"), JUZ("juz"), HIZB("hizb"), RUKU("ruku") }

/** The starting Ayah of every division, from the quran-meta package (MIT, see the asset's licence). */
object QuranDivisions {

    private val cache = mutableMapOf<QuranDivision, List<QuranPlace>>()

    @Synchronized
    fun places(context: Context, division: QuranDivision): List<QuranPlace> = cache.getOrPut(division) {
        val text = context.applicationContext.assets.open("quran_divisions.json").bufferedReader().use { it.readText() }
        val ids = JSONObject(text).getJSONArray(division.key)
        (0 until ids.length()).map { place(it + 1, ids.getInt(it)) }
    }

    /** [id] counts the Ayahs from the start of the Qur'an, 1 being 1:1. */
    private fun place(number: Int, id: Int): QuranPlace {
        var left = id
        for (surah in QuranSurahUiState.BUILTIN_SURAHS) {
            if (left <= surah.versesCount) return QuranPlace(number, surah.number, left)
            left -= surah.versesCount
        }
        error("No Ayah $id")
    }
}
