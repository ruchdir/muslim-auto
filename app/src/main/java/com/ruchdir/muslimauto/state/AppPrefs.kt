package com.ruchdir.muslimauto.state

import android.content.Context

/** The few app-wide choices kept between launches. */
class AppPrefs(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(NAME, Context.MODE_PRIVATE)

    var language: AppLanguage
        get() = AppLanguage.entries.firstOrNull { it.code == prefs.getString(KEY_LANGUAGE, null) }
            ?: AppLanguage.TH
        set(value) = prefs.edit().putString(KEY_LANGUAGE, value.code).apply()

    var themeMode: AppThemeMode
        get() = AppThemeMode.entries.firstOrNull { it.code == prefs.getString(KEY_THEME, null) }
            ?: AppThemeMode.DARK
        set(value) = prefs.edit().putString(KEY_THEME, value.code).apply()

    /** The page the browser was last on. */
    var lastUrl: String
        get() = prefs.getString(KEY_URL, null) ?: DashBridgeController.DEFAULT_HOME_URL
        set(value) = prefs.edit().putString(KEY_URL, value).apply()

    var desktopUserAgent: Boolean
        get() = prefs.getBoolean(KEY_DESKTOP, false)
        set(value) = prefs.edit().putBoolean(KEY_DESKTOP, value).apply()

    companion object {
        const val NAME = "muslimauto_app_prefs"
        private const val KEY_LANGUAGE = "app_language"
        private const val KEY_THEME = "app_theme_mode"
        private const val KEY_URL = "last_url"
        private const val KEY_DESKTOP = "desktop_user_agent"
    }
}
