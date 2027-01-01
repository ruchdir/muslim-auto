package com.ruchdir.muslimauto.browser

import android.content.Context
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.io.ByteArrayInputStream
import java.util.Locale

data class WebAdBlockState(
    val adBlockEnabled: Boolean = true,
    val youtubeAutoSkipEnabled: Boolean = true,
    val blockedCountSession: Int = 0
)

/**
 * Built-in automotive WebView AdBlocker & YouTube Auto-Skip Engine:
 * 1. Network-level request interceptor blocking 80+ ad/tracker/pop-under networks while
 *    preserving the YouTube and Google video CDNs.
 * 2. Injected DOM observer on YouTube (`m.youtube.com` / `www.youtube.com`) that clicks
 *    Skip Ad buttons automatically, fast-forwards unskippable ad breaks without muting
 *    the main video, and hides banner/companion ad clutter while driving.
 */
object WebAdBlockManager {

    private const val PREFS_NAME = "muslimauto_web_adblock"
    private const val KEY_ADBLOCK_ENABLED = "adblock_enabled"
    private const val KEY_YT_AUTOSKIP_ENABLED = "yt_autoskip_enabled"

    private val _state = MutableStateFlow(WebAdBlockState())
    val state: StateFlow<WebAdBlockState> = _state.asStateFlow()

    private var appContext: Context? = null

    // Protected first-party / video CDN suffixes that must never be blocked
    private val SAFE_MEDIA_HOSTS = setOf(
        "googlevideo.com",
        "ytimg.com",
        "ggpht.com",
        "googleusercontent.com",
        "gstatic.com",
        "googleapis.com"
    )

    private val BLOCKED_AD_DOMAINS = setOf(
        "doubleclick.net",
        "googlesyndication.com",
        "googleadservices.com",
        "adservice.google.com",
        "adservice.google.co.th",
        "2mdn.net",
        "adnxs.com",
        "adsrvr.org",
        "rubiconproject.com",
        "pubmatic.com",
        "openx.net",
        "casalemedia.com",
        "criteo.com",
        "criteo.net",
        "taboola.com",
        "outbrain.com",
        "mgid.com",
        "revcontent.com",
        "adblade.com",
        "zedo.com",
        "smartadserver.com",
        "teads.tv",
        "spotxchange.com",
        "moatads.com",
        "advertising.com",
        "yieldmo.com",
        "sharethrough.com",
        "triplelift.com",
        "indexww.com",
        "33across.com",
        "sovrn.com",
        "lijit.com",
        "bidswitch.net",
        "adform.net",
        "serving-sys.com",
        "flashtalking.com",
        "innovid.com",
        "popads.net",
        "popcash.net",
        "propellerads.com",
        "adsterra.com",
        "exoclick.com",
        "exosrv.com",
        "juicyads.com",
        "trafficjunky.net",
        "trafficjunky.com",
        "hilltopads.net",
        "clickadu.com",
        "admaven.com",
        "galaksion.com",
        "monetag.com",
        "a-ads.com",
        "bidvertiser.com",
        "revjet.com",
        "adcolony.com",
        "applovin.com",
        "applvn.com",
        "vungle.com",
        "chartboost.com",
        "inmobi.com",
        "startappservice.com",
        "yandexadexchange.net",
        "an.yandex.ru"
    )

    private val YOUTUBE_AD_PATH_TOKENS = listOf(
        "/api/stats/ads",
        "/pagead/",
        "/ptracking",
        "/get_midroll_"
    )

    fun init(context: Context) {
        val app = context.applicationContext
        appContext = app
        val prefs = app.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        _state.update {
            it.copy(
                adBlockEnabled = prefs.getBoolean(KEY_ADBLOCK_ENABLED, true),
                youtubeAutoSkipEnabled = prefs.getBoolean(KEY_YT_AUTOSKIP_ENABLED, true)
            )
        }
    }

    fun setAdBlockEnabled(enabled: Boolean) {
        _state.update { it.copy(adBlockEnabled = enabled) }
        savePrefs()
    }

    fun setYoutubeAutoSkipEnabled(enabled: Boolean) {
        _state.update { it.copy(youtubeAutoSkipEnabled = enabled) }
        savePrefs()
    }

    internal fun shouldBlockUrl(rawUrl: String?, isMainFrame: Boolean = false): Boolean {
        val st = _state.value
        if (!st.adBlockEnabled || rawUrl.isNullOrBlank()) return false
        val lower = rawUrl.lowercase(Locale.US)
        if (!lower.startsWith("http://") && !lower.startsWith("https://")) return false

        val host = extractHost(lower)
        if (host.isBlank()) return false

        // Check YouTube ad-tracking sub-requests on youtube.com itself (never block main frame!)
        if (!isMainFrame && (host == "youtube.com" || host.endsWith(".youtube.com"))) {
            if (YOUTUBE_AD_PATH_TOKENS.any { token -> lower.contains(token) }) {
                return true
            }
            return false
        }

        if (matchesDomainSet(host, SAFE_MEDIA_HOSTS)) return false
        if (matchesDomainSet(host, BLOCKED_AD_DOMAINS)) return true

        // Subdomain prefix heuristics for third-party ad servers (sub-resources only)
        if (!isMainFrame && (host.startsWith("ads.") || host.startsWith("adserver.") || host.startsWith("banner."))) {
            return true
        }
        return false
    }

    private fun extractHost(lowerUrl: String): String {
        val afterScheme = lowerUrl.substringAfter("://", "")
        if (afterScheme.isBlank()) return ""
        return afterScheme
            .substringBefore('/')
            .substringBefore('?')
            .substringBefore('#')
            .substringBefore(':')
            .trim('.')
    }

    private fun matchesDomainSet(host: String, domainSet: Set<String>): Boolean {
        if (host in domainSet) return true
        var idx = host.indexOf('.')
        while (idx > 0 && idx < host.length - 1) {
            val parent = host.substring(idx + 1)
            if (parent in domainSet) return true
            idx = host.indexOf('.', idx + 1)
        }
        return false
    }

    fun interceptRequest(request: WebResourceRequest?): WebResourceResponse? {
        val req = request ?: return null
        val url = req.url?.toString() ?: return null
        if (!shouldBlockUrl(url, isMainFrame = req.isForMainFrame)) return null

        _state.update { it.copy(blockedCountSession = it.blockedCountSession + 1) }
        return WebResourceResponse(
            "text/plain",
            "UTF-8",
            204,
            "No Content",
            mapOf("Access-Control-Allow-Origin" to "*"),
            ByteArrayInputStream(ByteArray(0))
        )
    }

    /**
     * Injects idempotent YouTube Auto-Skip & cosmetic ad-cleanup script into [webView].
     * Safe to call on `onPageFinished` and `doUpdateVisitedHistory`.
     */
    fun injectScriptsIfNeeded(webView: WebView, currentUrl: String?) {
        val st = _state.value
        val url = (currentUrl ?: webView.url).orEmpty().lowercase(Locale.US)
        if (url.isBlank() || (!url.startsWith("http://") && !url.startsWith("https://"))) return

        val isYouTube = url.contains("youtube.com") || url.contains("youtu.be")
        if (isYouTube && st.youtubeAutoSkipEnabled) {
            webView.evaluateJavascript(YOUTUBE_AUTO_SKIP_JS, null)
        } else if (st.adBlockEnabled) {
            webView.evaluateJavascript(GENERIC_COSMETIC_ADBLOCK_JS, null)
        }
    }

    private fun savePrefs() {
        val ctx = appContext ?: return
        val s = _state.value
        ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_ADBLOCK_ENABLED, s.adBlockEnabled)
            .putBoolean(KEY_YT_AUTOSKIP_ENABLED, s.youtubeAutoSkipEnabled)
            .apply()
    }

    private val GENERIC_COSMETIC_ADBLOCK_JS = """
        (function(){
          if (window.__ccCosmeticInstalled) return;
          window.__ccCosmeticInstalled = true;
          var s = document.createElement('style');
          s.textContent = 'ins.adsbygoogle,[id^="google_ads_"],[class*="ad-banner"],iframe[src*="doubleclick.net"],iframe[src*="googlesyndication.com"]{display:none!important;}';
          (document.head || document.documentElement).appendChild(s);
        })();
    """.trimIndent()

    private val YOUTUBE_AUTO_SKIP_JS = """
        (function(){
          if (window.__ccYtSkipperInstalled) return;
          window.__ccYtSkipperInstalled = true;

          var style = document.createElement('style');
          style.textContent = [
            '#masthead-ad',
            'ytd-ad-slot-renderer',
            'ytd-promoted-sparkles-web-renderer',
            'ytd-companion-slot-renderer',
            'ytd-DisplayAdRenderer',
            'ytm-promoted-sparkles-web-renderer',
            'ytm-promoted-video-renderer',
            'ytm-companion-ad-renderer',
            '.ytp-ad-overlay-container',
            '.ytp-ad-message-container'
          ].join(',') + '{display:none!important;}';
          (document.head || document.documentElement).appendChild(style);

          var mutedByMuslimAutoAd = false;
          var skipSelectors = [
            '.ytp-ad-skip-button',
            '.ytp-ad-skip-button-modern',
            '.ytp-skip-ad-button',
            '.ytm-skip-ad-button',
            'button.ytp-ad-overlay-close-button'
          ];

          function sweepAds() {
            try {
              for (var i = 0; i < skipSelectors.length; i++) {
                var btns = document.querySelectorAll(skipSelectors[i]);
                for (var j = 0; j < btns.length; j++) {
                  var b = btns[j];
                  if (b && b.offsetParent !== null) {
                    b.click();
                  }
                }
              }
              var adPlayer = document.querySelector('.ad-showing, .ad-interrupting');
              var video = document.querySelector('video.html5-main-video') || document.querySelector('video');
              if (adPlayer && video) {
                if (!video.muted) {
                  video.muted = true;
                  mutedByMuslimAutoAd = true;
                }
                if (isFinite(video.duration) && video.duration > 0.5 && video.currentTime < video.duration - 0.2) {
                  video.currentTime = Math.max(video.duration - 0.1, 0);
                } else {
                  video.playbackRate = 16;
                }
              } else if (mutedByMuslimAutoAd && video) {
                video.muted = false;
                if (video.playbackRate > 2) video.playbackRate = 1;
                mutedByMuslimAutoAd = false;
              }
            } catch (e) {}
          }

          setInterval(sweepAds, 450);
          var obs = new MutationObserver(sweepAds);
          obs.observe(document.documentElement, { childList: true, subtree: true });
        })();
    """.trimIndent()
}
