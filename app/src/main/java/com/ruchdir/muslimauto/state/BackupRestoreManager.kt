package com.ruchdir.muslimauto.state

import android.content.Context
import com.ruchdir.muslimauto.browser.WebAdBlockManager
import com.ruchdir.muslimauto.car.CarAutomationManager
import com.ruchdir.muslimauto.car.CarVoiceCommandManager
import com.ruchdir.muslimauto.car.DrivingSafetyManager
import com.ruchdir.muslimauto.car.NightDimmerManager
import com.ruchdir.muslimauto.home.DuaRepository
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant

/**
 * Exports and imports the user's settings, Qur'an favourites, wake words and automation rules as a
 * single portable JSON file.
 * Secret credentials are intentionally excluded from exports.
 */
object BackupRestoreManager {

    private val BACKUP_PREF_NAMES = listOf(
        AppPrefs.NAME,
        "muslimauto_daily_quran",
        "muslimauto_quran_surahs",
        "muslimauto_dua_prefs",
        "muslimauto_driving_safety",
        "muslimauto_voice_prefs",
        "muslimauto_car_automation",
        "muslimauto_web_adblock",
        "muslimauto_night_dimmer",
        "muslimauto_car_ui"
    )

    private val EXCLUDED_SECRET_KEYS = setOf(
        "gemini_api_key",
        "api_key",
        "token"
    )

    fun exportToJson(context: Context): String {
        val app = context.applicationContext
        val storesObj = JSONObject()

        for (prefName in BACKUP_PREF_NAMES) {
            val prefs = app.getSharedPreferences(prefName, Context.MODE_PRIVATE)
            val all = prefs.all
            if (all.isEmpty()) continue

            val entriesObj = JSONObject()
            for ((key, value) in all) {
                if (key.lowercase() in EXCLUDED_SECRET_KEYS) continue
                val encoded = encodeTypedValue(value) ?: continue
                entriesObj.put(key, encoded)
            }
            if (entriesObj.length() > 0) {
                storesObj.put(prefName, entriesObj)
            }
        }

        return JSONObject()
            .put("app", "com.ruchdir.muslimauto")
            .put("schemaVersion", 1)
            .put("exportedAt", Instant.now().toString())
            .put("stores", storesObj)
            .toString(2)
    }

    fun importFromJson(context: Context, rawJson: String): Result<Int> {
        return runCatching {
            val app = context.applicationContext
            val root = JSONObject(rawJson)
            require(root.optString("app") == "com.ruchdir.muslimauto") {
                "Invalid Muslim Auto backup file"
            }
            val storesObj = root.getJSONObject("stores")
            var restoredKeys = 0

            val storeNames = storesObj.keys()
            while (storeNames.hasNext()) {
                val prefName = storeNames.next()
                if (prefName !in BACKUP_PREF_NAMES) continue
                val entriesObj = storesObj.optJSONObject(prefName) ?: continue
                val editor = app.getSharedPreferences(prefName, Context.MODE_PRIVATE).edit()
                val keys = entriesObj.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    if (key.lowercase() in EXCLUDED_SECRET_KEYS) continue
                    val entry = entriesObj.optJSONObject(key) ?: continue
                    if (applyTypedValue(editor, key, entry)) {
                        restoredKeys++
                    }
                }
                editor.commit()
            }

            // Reload all live singleton managers so restored settings take effect immediately
            runCatching { DashBridgeController.reloadFromPrefs() }
            runCatching { DrivingSafetyManager.init(app) }
            runCatching { CarAutomationManager.init(app) }
            runCatching { DuaRepository.reloadFromPrefs(app) }
            runCatching { WebAdBlockManager.init(app) }
            runCatching { NightDimmerManager.reloadFromPrefs(app) }
            runCatching { CarVoiceCommandManager.init(app) }

            restoredKeys
        }
    }

    private fun encodeTypedValue(value: Any?): JSONObject? {
        return when (value) {
            is Boolean -> JSONObject().put("t", "b").put("v", value)
            is Int -> JSONObject().put("t", "i").put("v", value)
            is Long -> JSONObject().put("t", "l").put("v", value)
            is Float -> JSONObject().put("t", "f").put("v", value.toDouble())
            is String -> JSONObject().put("t", "s").put("v", value)
            is Set<*> -> {
                val arr = JSONArray()
                value.filterIsInstance<String>().forEach { arr.put(it) }
                JSONObject().put("t", "ss").put("v", arr)
            }
            else -> null
        }
    }

    private fun applyTypedValue(
        editor: android.content.SharedPreferences.Editor,
        key: String,
        entry: JSONObject
    ): Boolean {
        return when (entry.optString("t")) {
            "b" -> {
                editor.putBoolean(key, entry.optBoolean("v"))
                true
            }
            "i" -> {
                editor.putInt(key, entry.optInt("v"))
                true
            }
            "l" -> {
                editor.putLong(key, entry.optLong("v"))
                true
            }
            "f" -> {
                editor.putFloat(key, entry.optDouble("v", 0.0).toFloat())
                true
            }
            "s" -> {
                editor.putString(key, entry.optString("v"))
                true
            }
            "ss" -> {
                val arr = entry.optJSONArray("v") ?: JSONArray()
                val set = LinkedHashSet<String>(arr.length())
                for (i in 0 until arr.length()) {
                    set.add(arr.optString(i))
                }
                editor.putStringSet(key, set)
                true
            }
            else -> false
        }
    }
}
