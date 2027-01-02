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

data class AllahName(
    val number: Int,
    val arabic: String,
    val transliteration: String,
    val english: String,
    val meaning: String
)

data class AllahNamesState(
    val names: List<AllahName> = emptyList(),
    val loading: Boolean = false,
    val failed: Boolean = false
)

/** The 99 names from [UmmahApi]. */
object AsmaulHusnaRepository {

    private const val CACHE_FILE = "asma_ul_husna.json"

    /** Slips in the source's Arabic, by number: a missing shadda, and a missing space. */
    private val corrections = mapOf(
        80 to "التَّوَّابُ",
        85 to "ذُو الجَلاَلِ وَالإِكْرَامِ"
    )

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _state = MutableStateFlow(AllahNamesState())
    val state: StateFlow<AllahNamesState> = _state.asStateFlow()

    fun load(context: Context) {
        val before = _state.value
        if (before.loading || before.names.isNotEmpty()) return
        if (!_state.compareAndSet(before, AllahNamesState(loading = true))) return
        val appContext = context.applicationContext
        scope.launch {
            val names = UmmahApi.cached(appContext, "asma-ul-husna", CACHE_FILE, ::parse)
            _state.update { AllahNamesState(names = names.orEmpty(), failed = names == null) }
        }
    }

    /** All 99 in order, or null: a partial or changed reply is not shown or kept. */
    internal fun parse(body: String): List<AllahName>? = runCatching {
        val array = JSONObject(body).getJSONObject("data").getJSONArray("names")
        val names = List(array.length()) { i ->
            val item = array.getJSONObject(i)
            val number = item.getInt("number")
            val arabic = item.getString("arabic")
            val corrected = corrections[number]
                ?.takeIf { AsmaulHusnaThai.letters(it) == AsmaulHusnaThai.letters(arabic) }
            AllahName(
                number = number,
                arabic = corrected ?: arabic,
                transliteration = item.getString("transliteration"),
                english = item.getString("english"),
                meaning = item.optString("meaning")
            )
        }
        names.takeIf { list ->
            list.map { it.number } == (1..99).toList() && list.none { it.arabic.isBlank() }
        }
    }.getOrNull()
}
