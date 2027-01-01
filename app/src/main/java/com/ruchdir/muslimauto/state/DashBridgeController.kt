package com.ruchdir.muslimauto.state

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** What the car screen shows. */
enum class DashMode {
    HOME,
    BROWSER
}

/** The phone's tabs, in the order of the bottom bar. The Qur'an and car tabs exist only on the phone. */
enum class PhoneTab {
    HOME,
    QURAN,
    BROWSER,
    CAR
}

data class StatusBanner(
    val message: String,
    val isError: Boolean = true
)

data class DashBridgeUiState(
    val language: AppLanguage = AppLanguage.TH,
    val themeMode: AppThemeMode = AppThemeMode.DARK,
    val mode: DashMode = DashMode.HOME,
    val phoneTab: PhoneTab = PhoneTab.HOME,
    val currentUrl: String = DashBridgeController.DEFAULT_HOME_URL,
    val isDesktopUserAgent: Boolean = false,
    val isCarConnected: Boolean = false,
    val carSurfaceWidth: Int = 0,
    val carSurfaceHeight: Int = 0,
    val statusBanner: StatusBanner? = null
)

/** The single source of truth for what the phone and the car show. */
object DashBridgeController {
    const val DEFAULT_HOME_URL = "https://m.youtube.com"
    const val YOUTUBE_TV_URL = "https://www.youtube.com/tv"
    const val YOUTUBE_ACTIVATE_URL = "https://yt.be/activate"
    const val MOBILE_USER_AGENT =
        "Mozilla/5.0 (Linux; Android 15; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"

    private var prefs: AppPrefs? = null

    private val _uiState = MutableStateFlow(DashBridgeUiState())
    val uiState: StateFlow<DashBridgeUiState> = _uiState.asStateFlow()

    private val _urlNavigationRequests = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val urlNavigationRequests: SharedFlow<String> = _urlNavigationRequests.asSharedFlow()

    private val _reloadRequests = MutableSharedFlow<Unit>(extraBufferCapacity = 4)
    val reloadRequests: SharedFlow<Unit> = _reloadRequests.asSharedFlow()


    fun init(context: Context) {
        prefs = AppPrefs(context)
        reloadFromPrefs()
    }

    /** Re-reads saved choices, e.g. after a backup is restored. */
    fun reloadFromPrefs() {
        val saved = prefs ?: return
        _uiState.update {
            it.copy(
                language = saved.language,
                themeMode = saved.themeMode,
                currentUrl = saved.lastUrl,
                isDesktopUserAgent = saved.desktopUserAgent
            )
        }
    }

    fun setLanguage(language: AppLanguage) {
        prefs?.language = language
        _uiState.update { it.copy(language = language) }
    }

    fun setThemeMode(themeMode: AppThemeMode) {
        prefs?.themeMode = themeMode
        _uiState.update { it.copy(themeMode = themeMode) }
    }

    /** Home and YouTube are shared with the car; the other tabs leave the car screen as it is. */
    fun selectPhoneTab(tab: PhoneTab) {
        when (tab) {
            PhoneTab.HOME -> setMode(DashMode.HOME)
            PhoneTab.BROWSER -> setMode(DashMode.BROWSER)
            PhoneTab.QURAN, PhoneTab.CAR -> _uiState.update { it.copy(phoneTab = tab, statusBanner = null) }
        }
        if (tab == PhoneTab.HOME) _uiState.update { it.copy(phoneTab = PhoneTab.HOME) }
    }

    fun setMode(mode: DashMode) {
        _uiState.update {
            // The car going home must not pull the phone off a tab the car does not have.
            val phoneTab = when {
                mode == DashMode.BROWSER -> PhoneTab.BROWSER
                it.phoneTab == PhoneTab.BROWSER -> PhoneTab.HOME
                else -> it.phoneTab
            }
            it.copy(mode = mode, phoneTab = phoneTab, statusBanner = null)
        }
    }

    /** Records where the page has gone by itself. */
    fun setCurrentUrl(url: String) {
        prefs?.lastUrl = url
        _uiState.update { it.copy(currentUrl = url) }
    }

    /** Opens a YouTube address, or searches YouTube for anything else. */
    fun requestLoadUrl(rawInput: String) {
        val url = normalizeUrlOrSearch(rawInput)
        val banner = if (!_uiState.value.isCarConnected) {
            StatusBanner("Android Auto ยังไม่เชื่อมต่อ — แสดงบนจอมือถือ", isError = false)
        } else {
            null
        }
        prefs?.lastUrl = url
        _uiState.update {
            it.copy(mode = DashMode.BROWSER, phoneTab = PhoneTab.BROWSER, currentUrl = url, statusBanner = banner)
        }
        _urlNavigationRequests.tryEmit(url)
    }

    fun requestReload() {
        _reloadRequests.tryEmit(Unit)
    }

    fun setDesktopUserAgent(enabled: Boolean) {
        prefs?.desktopUserAgent = enabled
        _uiState.update { it.copy(isDesktopUserAgent = enabled) }
    }

    fun setCarSurfaceState(connected: Boolean, width: Int = 0, height: Int = 0) {
        _uiState.update {
            it.copy(isCarConnected = connected, carSurfaceWidth = width, carSurfaceHeight = height)
        }
    }

    fun setStatusBanner(message: String?, isError: Boolean = true) {
        _uiState.update {
            it.copy(statusBanner = message?.let { text -> StatusBanner(text, isError) })
        }
    }

    /** Whether the app may open this address: YouTube, and the Google pages that sign you in to it. */
    /** YouTube, the Google sign-in pages it uses, and Google Maps for map links handed to the app. */
    fun isAllowedUrl(url: String): Boolean {
        val uri = runCatching { Uri.parse(url) }.getOrNull() ?: return false
        val host = uri.host.orEmpty().lowercase()
        if (host == "www.google.com" && uri.pathSegments.firstOrNull() == "maps") return true
        return ALLOWED_HOSTS.any { host == it || host.endsWith(".$it") }
    }

    fun normalizeUrlOrSearch(input: String): String {
        val text = input.trim()
        if (text.isEmpty()) return DEFAULT_HOME_URL
        val address = when {
            text.startsWith("http://", ignoreCase = true) || text.startsWith("https://", ignoreCase = true) -> text
            text.contains('.') && !text.contains(' ') -> "https://$text"
            else -> null
        }
        if (address != null && isAllowedUrl(address)) return address
        return "https://m.youtube.com/results?search_query=${Uri.encode(text)}"
    }

    private val ALLOWED_HOSTS = listOf(
        "youtube.com", "youtu.be", "yt.be", "accounts.google.com", "consent.google.com", "myaccount.google.com"
    )
}
