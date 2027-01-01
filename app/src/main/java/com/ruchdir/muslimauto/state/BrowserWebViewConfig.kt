package com.ruchdir.muslimauto.state

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color
import android.webkit.CookieManager
import android.webkit.PermissionRequest
import android.webkit.WebSettings
import android.webkit.WebView
import androidx.webkit.UserAgentMetadata
import androidx.webkit.WebSettingsCompat
import androidx.webkit.WebViewFeature

/**
 * Shared WebView setup helper used by both the Android Auto [DashCarPresentation]
 * and the phone companion browser so YouTube and Google Sign-In
 * share the exact same persistent cookie store and session state across Phone <-> Car.
 */
object BrowserWebViewConfig {

    private val CHROME_VERSION_REGEX = Regex("""Chrome/(\d+\.\d+\.\d+\.\d+)""")
    private val VERSION_TOKEN_REGEX = Regex("""Version/\d+\.\d+\s*""")
    private const val FALLBACK_CHROME_VERSION = "131.0.0.0"

    @SuppressLint("SetJavaScriptEnabled")
    fun configure(webView: WebView, isDesktopUserAgent: Boolean) {
        webView.setBackgroundColor(Color.parseColor("#0B0E14"))
        webView.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            javaScriptCanOpenWindowsAutomatically = true
            setSupportMultipleWindows(false)
            mediaPlaybackRequiresUserGesture = false
            useWideViewPort = true
            loadWithOverviewMode = true
            loadsImagesAutomatically = true
            setSupportZoom(true)
            builtInZoomControls = true
            displayZoomControls = false
            mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
        }
        applyUserAgentForUrl(
            webView = webView,
            url = null,
            isDesktopUserAgent = isDesktopUserAgent,
            reloadIfChanged = false
        )
        runCatching {
            CookieManager.getInstance().apply {
                setAcceptCookie(true)
                setAcceptThirdPartyCookies(webView, true)
            }
        }
    }

    fun applyUserAgent(
        webView: WebView,
        isDesktopUserAgent: Boolean,
        reloadIfChanged: Boolean
    ) {
        applyUserAgentForUrl(
            webView = webView,
            url = webView.url,
            isDesktopUserAgent = isDesktopUserAgent,
            reloadIfChanged = reloadIfChanged
        )
    }

    fun loadUrl(
        webView: WebView,
        url: String,
        isDesktopUserAgent: Boolean
    ) {
        applyUserAgentForUrl(
            webView = webView,
            url = url,
            isDesktopUserAgent = isDesktopUserAgent,
            reloadIfChanged = false
        )
        webView.loadUrl(url)
    }

    fun applyUserAgentForUrl(
        webView: WebView,
        url: String?,
        isDesktopUserAgent: Boolean,
        reloadIfChanged: Boolean = false
    ) {
        val isTvUrl = isYouTubeTvUrl(url)
        val chromeVersion = extractChromeVersion(webView.context)
        val targetUa = userAgentFor(webView.context, isDesktopUserAgent, isTvUrl, chromeVersion)
        applyClientHints(
            webView = webView,
            chromeVersion = chromeVersion,
            isDesktop = isDesktopUserAgent || isTvUrl
        )
        if (webView.settings.userAgentString != targetUa) {
            webView.settings.userAgentString = targetUa
            if (reloadIfChanged) {
                webView.reload()
            }
        }
    }

    /**
     * Lets YouTube use protected (DRM) playback, which a WebView refuses unless its host
     * agrees. Camera, microphone and MIDI requests stay refused.
     */
    fun grantProtectedMedia(request: PermissionRequest) {
        val protectedMedia = PermissionRequest.RESOURCE_PROTECTED_MEDIA_ID
        if (protectedMedia in request.resources) {
            request.grant(arrayOf(protectedMedia))
        } else {
            request.deny()
        }
    }

    fun isYouTubeTvUrl(url: String?): Boolean {
        if (url.isNullOrBlank()) return false
        val lower = url.lowercase()
        return lower.contains("youtube.com/tv")
    }

    fun flushCookies() {
        runCatching {
            CookieManager.getInstance().flush()
        }
    }

    fun shouldKeepInWebView(url: String?): Boolean {
        if (url.isNullOrBlank()) return false
        return url.startsWith("http://", ignoreCase = true) ||
            url.startsWith("https://", ignoreCase = true)
    }

    private fun extractChromeVersion(context: Context): String {
        val defaultUa = runCatching { WebSettings.getDefaultUserAgent(context) }.getOrNull().orEmpty()
        return CHROME_VERSION_REGEX.find(defaultUa)?.groupValues?.getOrNull(1)
            ?.takeIf { it.isNotBlank() }
            ?: FALLBACK_CHROME_VERSION
    }

    private fun applyClientHints(
        webView: WebView,
        chromeVersion: String,
        isDesktop: Boolean
    ) {
        if (!WebViewFeature.isFeatureSupported(WebViewFeature.USER_AGENT_METADATA)) return
        val major = chromeVersion.substringBefore('.').ifBlank { "131" }
        runCatching {
            val brands = listOf(
                UserAgentMetadata.BrandVersion.Builder()
                    .setBrand("Not(A:Brand")
                    .setMajorVersion("99")
                    .setFullVersion("99.0.0.0")
                    .build(),
                UserAgentMetadata.BrandVersion.Builder()
                    .setBrand("Chromium")
                    .setMajorVersion(major)
                    .setFullVersion(chromeVersion)
                    .build(),
                UserAgentMetadata.BrandVersion.Builder()
                    .setBrand("Google Chrome")
                    .setMajorVersion(major)
                    .setFullVersion(chromeVersion)
                    .build()
            )
            val metadata = UserAgentMetadata.Builder()
                .setBrandVersionList(brands)
                .setFullVersion(chromeVersion)
                .setPlatform(if (isDesktop) "Windows" else "Android")
                .setPlatformVersion(if (isDesktop) "10.0.0" else "15.0.0")
                .setArchitecture(if (isDesktop) "x86" else "")
                .setModel(if (isDesktop) "" else "K")
                .setMobile(!isDesktop)
                .build()
            WebSettingsCompat.setUserAgentMetadata(webView.settings, metadata)
        }
    }

    private fun userAgentFor(
        context: Context,
        isDesktopUserAgent: Boolean,
        isYouTubeTv: Boolean,
        chromeVersion: String
    ): String {
        if (isYouTubeTv) {
            return "Mozilla/5.0 (SMART-TV; LINUX; Tizen 7.0) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/$chromeVersion TV Safari/537.36"
        }
        val defaultUa = runCatching { WebSettings.getDefaultUserAgent(context) }.getOrNull().orEmpty()
        return if (isDesktopUserAgent) {
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/$chromeVersion Safari/537.36"
        } else {
            if (defaultUa.isNotBlank()) {
                // Remove both `; wv` and `Version/4.0` so Google/YouTube see a clean Chrome Mobile UA.
                defaultUa
                    .replace("; wv)", ")")
                    .replace("; wv;", ";")
                    .replace(VERSION_TOKEN_REGEX, "")
            } else {
                DashBridgeController.MOBILE_USER_AGENT
            }
        }
    }
}
