package com.ruchdir.muslimauto.home

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.json.JSONObject

/** A group of Du'as; [words] are what else a person might type to find it. */
data class DuaCategory(val id: String, val nameTh: String, val nameEn: String, val words: String)

data class DuaLibraryState(
    val categories: List<DuaCategory> = emptyList(),
    val duas: List<DuaItem> = emptyList(),
    val loading: Boolean = false,
    val failed: Boolean = false
)

/**
 * The longer collection of Du'as on the phone, from [UmmahApi]. Arabic, how it is said and the
 * English are the service's; the Thai in the app's own asset was translated from the Arabic by AI
 * and has not been reviewed, which the page says. The car shows only [DuaRepository.items].
 */
object DuaLibraryRepository {

    private const val CACHE_FILE = "ummah_duas.json"
    private const val THAI_ASSET = "dua_library_th.json"

    /** Vowel marks, Qur'an signs, spaces and punctuation: left out when matching the Thai. */
    private val marks = Regex("[\\u0610-\\u061A\\u064B-\\u065F\\u0670\\u06D6-\\u06ED\\s\\u060C,.]")

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _state = MutableStateFlow(DuaLibraryState())
    val state: StateFlow<DuaLibraryState> = _state.asStateFlow()

    fun load(context: Context) {
        val before = _state.value
        if (before.loading || before.duas.isNotEmpty()) return
        if (!_state.compareAndSet(before, DuaLibraryState(loading = true))) return
        val appContext = context.applicationContext
        scope.launch {
            val thai = runCatching {
                JSONObject(appContext.assets.open(THAI_ASSET).bufferedReader().use { it.readText() })
            }.getOrNull()
            val library = UmmahApi.cached(appContext, "duas", CACHE_FILE) { parse(it, thai) }
            _state.update { library ?: DuaLibraryState(failed = true) }
        }
    }

    /**
     * A Thai entry is used only beside the Arabic it was translated from; a Du'a the asset does not
     * know, or whose text has changed, shows its English alone.
     */
    internal fun parse(body: String, thai: JSONObject?): DuaLibraryState? = runCatching {
        val data = JSONObject(body).getJSONObject("data")
        val thaiCategories = thai?.optJSONObject("categories")
        val thaiDuas = thai?.optJSONObject("duas")

        val categoryArray = data.getJSONArray("categories")
        val categories = List(categoryArray.length()) { i ->
            val item = categoryArray.getJSONObject(i)
            val id = item.getString("id")
            val name = item.getString("name")
            val own = thaiCategories?.optJSONObject(id)
            DuaCategory(
                id = id,
                nameTh = own?.optString("name").orEmpty().ifBlank { name },
                nameEn = name,
                words = own?.optString("words").orEmpty()
            )
        }

        val duaArray = data.getJSONArray("duas")
        val duas = List(duaArray.length()) { i ->
            val item = duaArray.getJSONObject(i)
            val id = item.getInt("id")
            val arabic = item.getString("arabic").trim()
            val title = item.getString("title")
            val own = thaiDuas?.optJSONObject(id.toString())
                ?.takeIf { it.getInt("check") == arabic.replace(marks, "").hashCode() }
            DuaItem(
                id = "ummah_$id",
                titleTh = own?.optString("title").orEmpty().ifBlank { title },
                titleEn = title,
                arabicText = arabic,
                transliteration = item.text("transliteration"),
                translationTh = own?.optString("text").orEmpty(),
                translationEn = item.text("translation"),
                categoryId = item.getString("category"),
                reference = item.text("reference").ifBlank { item.text("source") },
                repeat = item.optInt("repeat", 1),
                noteTh = own?.optString("note").orEmpty(),
                noteEn = item.text("authenticity_note")
            )
        }
        DuaLibraryState(categories, duas).takeIf { duas.isNotEmpty() && duas.none { it.arabicText.isBlank() } }
    }.getOrNull()

    /** A string field, empty where the reply says null. */
    private fun JSONObject.text(name: String) = if (isNull(name)) "" else optString(name)
}
