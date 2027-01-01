package com.ruchdir.muslimauto.home

import com.ruchdir.muslimauto.car.SurahNameMatcher

/** A Surah and, when one was asked for, an Ayah in it: "1:1", "ฟาติฮะ อายะที่ 1", "อายะกุรซี". */
data class AyahQuery(val surah: Int, val ayah: Int?) {
    companion object {
        private val kursi = Regex("กุรซ|กุรสี|kursi")
        private val numbers = Regex("^(\\d{1,3})\\s*(?:[:/.]|\\s)\\s*(\\d{1,3})$")
        private val ayahWord = Regex("(?:อายะ(?:ห์|ฮ์|ฮ|ห)?|ayah|ayat|aya|verse)\\s*(?:ที่|number|no\\.?)?\\s*(\\d{1,3})")
        private val trailingNumber = Regex("^(.*?\\D)\\s+(\\d{1,3})$")
        private val commandWords = Regex("^(?:เปิด|ฟัง|อ่าน|เล่น|ค้นหา|หา|play|open|read|search|find)\\s*")
        private val surahWords = Regex("ซูเราะ(?:ห์|ฮ์)?|สุเราะ(?:ห์|ฮ์)?|ซุเราะ(?:ห์|ฮ์)?|\\bsurah\\b|\\bsura\\b")

        /** Null when [text] names no Surah, or an Ayah that the Surah does not have. */
        fun parse(text: String): AyahQuery? {
            val clean = text.lowercase()
                .map { if (it in '๐'..'๙') '0' + (it - '๐') else it }.joinToString("")
                .trim()
                .replace(commandWords, "")
            if (kursi.containsMatchIn(clean)) return AyahQuery(2, 255)
            val bare = clean.replace(surahWords, " ").trim()
            numbers.find(bare)?.let { return valid(it.groupValues[1].toInt(), it.groupValues[2].toInt()) }

            val worded = ayahWord.find(bare)
            if (worded != null) {
                val surah = surahNamed(bare.substring(0, worded.range.first)) ?: return null
                return valid(surah, worded.groupValues[1].toInt())
            }
            trailingNumber.find(bare)?.let { match ->
                surahNamed(match.groupValues[1])?.let { return valid(it, match.groupValues[2].toInt()) }
            }
            return surahNamed(bare)?.let { AyahQuery(it, null) }
        }

        private fun valid(surah: Int, ayah: Int): AyahQuery? {
            val info = QuranSurahUiState.BUILTIN_SURAHS.getOrNull(surah - 1) ?: return null
            return if (ayah in 1..info.versesCount) AyahQuery(surah, ayah) else null
        }

        /** A Surah by number, by its Thai name, or by its English one. */
        private fun surahNamed(name: String): Int? {
            val wanted = name.trim().removeSuffix("ที่").trim()
            if (wanted.isEmpty()) return null
            wanted.toIntOrNull()?.let { return it.takeIf { n -> n in 1..114 } }
            fun plain(value: String) = value.lowercase().replace(Regex("^(al|an|ar|as|at|ad|az|ash)-"), "")
                .filter { it in 'a'..'z' }
            val english = plain(wanted)
            if (english.length >= 3) {
                QuranSurahUiState.BUILTIN_SURAHS.firstOrNull { plain(it.nameSimple) == english }
                    ?.let { return it.number }
            }
            return SurahNameMatcher.find("ซูเราะห์ $wanted")
        }
    }
}
