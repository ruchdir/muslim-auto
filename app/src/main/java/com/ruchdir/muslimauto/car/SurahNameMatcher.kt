package com.ruchdir.muslimauto.car

import com.ruchdir.muslimauto.home.QuranSurahUiState
import java.util.Locale

/**
 * Finds which Surah a spoken phrase names. Speech recognition spells Arabic names in Thai in many
 * ways, so names are compared after folding those spelling differences away.
 */
object SurahNameMatcher {

    // In Surah order; "|" separates other common spellings.
    private val THAI_NAMES = listOf(
        "อัลฟาติฮะห์|บิสมิลลาฮ์", "อัลบะเกาะเราะห์|บากอเราะห์|บากอเราะ", "อาลิอิมรอน|อาลีอิมรอน|อิมรอน", "อันนิสาอ์",
        "อัลมาอิดะห์", "อัลอันอาม", "อัลอะอ์รอฟ|อัลอะรอฟ", "อัลอันฟาล", "อัตเตาบะห์|บะรออะห์", "ยูนุส",
        "ฮูด", "ยูซุฟ", "อัรเราะอ์ด|อัรเราะด์", "อิบรอฮีม|อิบรอฮิม", "อัลฮิจร์", "อันนะห์ล", "อัลอิสรออ์|บนีอิสรออีล",
        "อัลกะฮ์ฟิ|กะฟี|กัฮฟี|อัลกะห์ฟี", "มัรยัม|มัรยำ", "ฏอฮา|ตอฮา|ฏอฮา", "อัลอันบิยาอ์", "อัลฮัจญ์",
        "อัลมุอ์มินูน|อัลมุมินูน", "อันนูร", "อัลฟุรกอน", "อัชชุอะรออ์", "อันนัมล์", "อัลเกาะศ็อศ|อัลกอศอศ",
        "อัลอังกะบูต", "อัรรูม", "ลุกมาน|ลุคมาน", "อัสสัจดะห์|สัจดะห์", "อัลอะห์ซาบ", "สะบะอ์|ซาบะ", "ฟาฏิร|ฟาตีร",
        "ยาซีน|ยาสีน|ยาซิน", "อัศศ็อฟฟาต", "ศอด|ซอด", "อัซซุมัร", "ฆอฟิร|มุอ์มิน", "ฟุศศิลัต", "อัชชูรอ",
        "อัซซุครุฟ", "อัดดุคอน", "อัลญาษิยะห์", "อัลอะห์กอฟ", "มุหัมมัด|มูฮัมหมัด", "อัลฟัตห์", "อัลหุญุรอต",
        "กอฟ", "อัซซาริยาต", "อัฏฏูร|อัตตูร", "อันนัจม์", "อัลเกาะมัร|อัลกอมัร", "อัรเราะห์มาน|เราะมาน|อัรเราะหมาน",
        "อัลวากิอะห์|วากีอะห์", "อัลหะดีด", "อัลมุญาดะละห์", "อัลหัชร์", "อัลมุมตะหะนะห์", "อัศศ็อฟ",
        "อัลญุมุอะห์", "อัลมุนาฟิกูน", "อัตตะฆอบุน", "อัฏเฏาะลาก|อัตตอลาก", "อัตตะห์รีม", "อัลมุลก์|มุล์ก|ตะบาร็อก",
        "อัลเกาะลัม|อัลกอลัม", "อัลหากเกาะห์", "อัลมะอาริจญ์", "นูห์", "อัลญิน", "อัลมุซซัมมิล",
        "อัลมุดดัษษิร", "อัลกิยามะห์", "อัลอินซาน", "อัลมุรสะลาต", "อันนะบะอ์|นาบะ|อัมมะ", "อันนาซิอาต", "อะบะสะ",
        "อัตตักวีร", "อัลอินฟิฏอร", "อัลมุฏ็อฟฟิฟีน", "อัลอินชิกอก", "อัลบุรูจญ์", "อัฏฏอริก|อัตตอริก", "อัลอะอ์ลา",
        "อัลฆอชิยะห์", "อัลฟัจร์", "อัลบะลัด", "อัชชัมส์", "อัลลัยล์", "อัฎฎุฮา|ดุฮา", "อัชชัรห์|อินชิเราะห์",
        "อัตตีน", "อัลอะลัก|อิกเราะ", "อัลก็อดร์|อัลกอดัร", "อัลบัยยินะห์", "อัซซัลซะละห์", "อัลอาดิยาต",
        "อัลกอริอะห์", "อัตตะกาษุร", "อัลอัศร์|วัลอัศร์", "อัลฮุมะซะห์", "อัลฟีล", "กุรอยช์|กุเรช",
        "อัลมาอูน", "อัลเกาษัร|อัลเกาซัร", "อัลกาฟิรูน", "อันนัศร์", "อัลมะสัด|อัลละฮับ",
        "อัลอิคลาศ|กุลฮุวัลลอฮ์", "อัลฟะลัก", "อันนาส"
    )

    private val surahWord = Regex("ซูเราะ(?:ห์|ฮ์)?|สุเราะ(?:ห์|ฮ์)?|ซุเราะ(?:ห์|ฮ์)?|อัลกุรอาน|กุรอาน|\\bsurah\\b|\\bsura\\b|\\bquran\\b")
    private val leadingWords = Regex("^\\s*(เปิด|ฟัง|อ่าน|เล่น|ขอ|ช่วย|play|open|read|listen to|บท|ที่|หมายเลข|ลำดับ|number)\\s*")
    private val trailingWords = Regex("\\s*(ครับ|คับ|ค่ะ|คะ|หน่อย|ด้วย|ให้|เลย|ที|นะ|please)\\s*$")

    fun namesASurahRequest(lower: String): Boolean = surahWord.containsMatchIn(lower)

    /** The part of [utterance] that names the Surah, without command words and politeness. */
    fun spokenName(utterance: String): String {
        var text = utterance.lowercase(Locale.ROOT).trim()
        surahWord.findAll(text).lastOrNull()?.let { text = text.substring(it.range.last + 1) }
        var previous: String
        do {
            previous = text
            text = text.replace(leadingWords, "").replace(trailingWords, "").trim()
        } while (text != previous)
        return text.substringBefore("อายะ").trim()
    }

    /**
     * The Surah number named in [utterance], or null. Without the word "Surah" or "Qur'an" the rest
     * of the phrase must be exactly a number or a name, so ordinary requests are not taken over.
     */
    fun find(utterance: String): Int? {
        val lower = utterance.lowercase(Locale.ROOT)
        val strict = !namesASurahRequest(lower)
        val name = spokenName(lower)
        val digits = name.map { if (it in '๐'..'๙') '0' + (it - '๐') else it }.joinToString("")
        val number = if (strict) digits.toIntOrNull()
        else Regex("\\d{1,3}").find(digits)?.value?.toIntOrNull()
        if (number != null) return number.takeIf { it in 1..114 }
        thaiNumber(name)?.let { return it.takeIf { n -> n in 1..114 } }
        if (name.isBlank()) return null

        val queries = variants(name)
        candidates.firstOrNull { candidate -> candidate.first in queries }?.let { return it.second }
        if (strict) return null

        // A longer phrase that contains a whole name, e.g. a name followed by the reciter.
        val contained = candidates
            .filter { (key, _) -> key.length >= 4 && queries.any { it.contains(key) } }
            .maxByOrNull { it.first.length }
        if (contained != null) return contained.second

        // Close spellings; give up when two different Surahs are equally close.
        val scored = candidates
            .filter { it.first.length >= 4 }
            .map { (key, surah) -> surah to queries.minOf { distance(it, key) }.toFloat() / key.length }
            .filter { it.second <= 0.25f }
        val best = scored.minByOrNull { it.second } ?: return null
        return best.first.takeIf { scored.none { it.first != best.first && it.second == best.second } }
    }

    private val candidates: List<Pair<String, Int>> by lazy {
        val thai = THAI_NAMES.flatMapIndexed { index, names ->
            names.split('|').flatMap { name -> variants(name).map { it to index + 1 } }
        }
        val latin = QuranSurahUiState.BUILTIN_SURAHS.flatMap { surah ->
            variants(surah.nameSimple.lowercase(Locale.ROOT)).map { it to surah.number }
        }
        // A full name wins over another Surah's name with its article removed.
        (thai + latin).filter { it.first.length >= 2 }.distinct()
    }

    /** The folded name with and without its Arabic article. */
    private fun variants(name: String): List<String> {
        val bare = when {
            name.startsWith("อัล") -> name.drop(3)
            // Before some letters the article is heard as that letter: อันนิสาอ์, อัรเราะห์มาน.
            name.startsWith("อั") && name.length > 4 -> name.drop(3)
            else -> name.replace(Regex("^(al|an|ar|as|at|ad|az|ash|adh)[- ]"), "")
        }
        return listOf(fold(name), fold(bare)).filter { it.isNotEmpty() }.distinct()
    }

    private fun fold(text: String): String {
        val thai = text
            .replace(Regex("[หฮอ]์"), "")
            .replace(Regex("[\\u0E47-\\u0E4E\\u0E3A\\u0E30\\u0E31\\s'’\\-]"), "")
        val folded = buildString {
            for (c in thai) append(
                when (c) {
                    'ศ', 'ษ', 'ซ' -> 'ส'
                    'ฏ' -> 'ต'
                    'ฎ' -> 'ด'
                    'ณ' -> 'น'
                    'ฑ', 'ฒ' -> 'ท'
                    'ฐ' -> 'ถ'
                    'ฬ' -> 'ล'
                    'ญ' -> 'ย'
                    'ฆ' -> 'ค'
                    'ภ' -> 'พ'
                    'ฮ' -> 'ห'
                    'ี' -> 'ิ'
                    'ื' -> 'ึ'
                    'ู' -> 'ุ'
                    else -> c
                }
            )
        }
        return if (folded.length > 2) folded.removeSuffix("ห") else folded
    }

    private fun thaiNumber(text: String): Int? {
        val digits = mapOf(
            "หนึ่ง" to 1, "เอ็ด" to 1, "สอง" to 2, "ยี่" to 2, "สาม" to 3, "สี่" to 4,
            "ห้า" to 5, "หก" to 6, "เจ็ด" to 7, "แปด" to 8, "เก้า" to 9
        )
        var rest = text.replace(" ", "")
        if (rest.isEmpty()) return null
        var total = 0
        var digit = 0
        while (rest.isNotEmpty()) {
            val word = digits.keys.firstOrNull { rest.startsWith(it) }
            when {
                word != null -> { digit = digits.getValue(word); rest = rest.removePrefix(word) }
                rest.startsWith("สิบ") -> { total += (if (digit == 0) 1 else digit) * 10; digit = 0; rest = rest.removePrefix("สิบ") }
                rest.startsWith("ร้อย") -> { total += (if (digit == 0) 1 else digit) * 100; digit = 0; rest = rest.removePrefix("ร้อย") }
                else -> return null
            }
        }
        return total + digit
    }

    private fun distance(a: String, b: String): Int {
        var previous = IntArray(b.length + 1) { it }
        for (i in 1..a.length) {
            val current = IntArray(b.length + 1)
            current[0] = i
            for (j in 1..b.length) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                current[j] = minOf(current[j - 1] + 1, previous[j] + 1, previous[j - 1] + cost)
            }
            previous = current
        }
        return previous[b.length]
    }
}
