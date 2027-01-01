package com.ruchdir.muslimauto.playback

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.webkit.JavascriptInterface
import android.webkit.WebView
import androidx.core.content.ContextCompat
import com.ruchdir.muslimauto.home.CarAudioFocusManager
import com.ruchdir.muslimauto.home.QuranSurahRepository
import com.ruchdir.muslimauto.state.DashBridgeController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import java.lang.ref.WeakReference
import java.util.Collections
import java.util.WeakHashMap

/**
 * Keeps Qur'an and web (YouTube) audio alive after the app is swiped away, by running
 * [PlaybackKeepAliveService] while something is playing. Main thread only, except the
 * JavaScript callback which hops onto it.
 */
object BackgroundPlayback {

    private const val JS_NAME = "MuslimAutoMedia"

    private val mainHandler = Handler(Looper.getMainLooper())
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var appContext: Context? = null

    /** WebViews that have played something since their last Stop; value = playing right now. */
    private val webSessions: MutableMap<WebView, Boolean> =
        Collections.synchronizedMap(WeakHashMap())
    private val showingVideo: MutableSet<WebView> =
        Collections.newSetFromMap(WeakHashMap<WebView, Boolean>())

    /** The page the car's media buttons control. */
    private var controlledWeb = WeakReference<WebView>(null)

    data class Snapshot(
        val surahNumber: Int?,
        val surahPaused: Boolean,
        val webPlaying: Boolean,
        val hasWebSession: Boolean
    ) {
        val anythingPlaying: Boolean get() = webPlaying || (surahNumber != null && !surahPaused)

        /** Once running, the service also stays for a paused session so it can be resumed. */
        fun needsService(running: Boolean): Boolean =
            anythingPlaying || (running && (surahNumber != null || hasWebSession))
    }

    fun init(context: Context) {
        if (appContext != null) return
        appContext = context.applicationContext
        scope.launch {
            QuranSurahRepository.state
                .map { it.playingSurahNumber to it.isPaused }
                .distinctUntilChanged()
                .collect { sync() }
        }
        scope.launch {
            // The car takes over the picture and sound; don't keep a hidden phone page playing too.
            DashBridgeController.uiState
                .map { it.isCarConnected }
                .distinctUntilChanged()
                .collect { connected -> if (connected) PhoneWebViewHolder.pauseIfDetached() }
        }
    }

    fun snapshot(): Snapshot {
        val surah = QuranSurahRepository.state.value
        val sessions = synchronized(webSessions) { webSessions.values.toList() }
        return Snapshot(
            surahNumber = surah.playingSurahNumber,
            surahPaused = surah.isPaused,
            webPlaying = sessions.any { it },
            hasWebSession = sessions.isNotEmpty()
        )
    }

    /** Registers the bridge; call once, before the WebView loads its first page. */
    @SuppressLint("JavascriptInterface")
    fun attach(webView: WebView) {
        webView.addJavascriptInterface(object {
            @JavascriptInterface
            fun onState(playing: Boolean, hasVideo: Boolean) {
                mainHandler.post { onWebState(webView, playing, hasVideo) }
            }
        }, JS_NAME)
    }

    /**
     * Watches the page's media elements. With [keepVisible] the page is also never told it
     * was hidden, which is what makes YouTube pause when the app leaves the screen.
     */
    fun injectMediaScript(webView: WebView?, keepVisible: Boolean) {
        webView?.evaluateJavascript(mediaScript(keepVisible), null)
    }

    private fun mediaScript(keepVisible: Boolean): String = """
        (function() {
          if (window.__muslimautoMedia) return;
          window.__muslimautoMedia = true;
          var report = function() {
            setTimeout(function() {
              var live = Array.prototype.filter.call(document.querySelectorAll('video,audio'), function(m) {
                return !m.paused && !m.ended && !m.muted && m.volume > 0;
              });
              var video = live.some(function(m) { return m.videoWidth > 0; });
              try { $JS_NAME.onState(live.length > 0, video); } catch (e) {}
            }, 150);
          };
          ['play', 'playing', 'pause', 'ended', 'emptied', 'volumechange'].forEach(function(n) {
            document.addEventListener(n, report, true);
          });
          window.addEventListener('pagehide', function() {
            try { $JS_NAME.onState(false, false); } catch (e) {}
          });
          if ($keepVisible) {
            Object.defineProperty(document, 'hidden', { configurable: true, get: function() { return false; } });
            Object.defineProperty(document, 'visibilityState', { configurable: true, get: function() { return 'visible'; } });
            var swallow = function(e) { e.stopImmediatePropagation(); };
            window.addEventListener('visibilitychange', swallow, true);
            window.addEventListener('webkitvisibilitychange', swallow, true);
          }
          report();
        })();
    """.trimIndent()

    private fun onWebState(webView: WebView, playing: Boolean, hasVideo: Boolean) {
        if (hasVideo) showingVideo.add(webView) else if (playing) showingVideo.remove(webView)
        if (playing || webSessions.containsKey(webView)) {
            webSessions[webView] = playing
            if (playing) controlledWeb = WeakReference(webView)
            publishWebControls()
            sync()
        }
    }

    /** Lets the steering wheel play, pause and change the clip of the page that played last. */
    private fun publishWebControls() {
        val context = appContext ?: return
        val view = controlledWeb.get()?.takeIf { webSessions.containsKey(it) }
        if (view == null) {
            CarAudioFocusManager.clearWebPlayback()
            return
        }
        val page = WeakReference(view)
        CarAudioFocusManager.setWebPlayback(
            context = context,
            playing = isWebPlaying(view),
            title = view.title.orEmpty(),
            callbacks = CarAudioFocusManager.FocusCallbacks(
                onStopRequested = { page.get()?.let(::pauseWeb) },
                onPlayRequested = { page.get()?.let(::resumeWeb) },
                onPauseRequested = { page.get()?.let(::pauseWeb) },
                onSkipNext = { page.get()?.evaluateJavascript(skipScript(forward = true), null) },
                onSkipPrevious = { page.get()?.evaluateJavascript(skipScript(forward = false), null) }
            )
        )
    }

    /**
     * YouTube only: next is the playlist's next clip or else the first suggestion, previous is
     * the playlist's previous clip or else the one watched before.
     */
    internal fun skipScript(forward: Boolean): String = """
        (function(forward) {
          if (!/(^|\.)youtube\.com$/.test(location.hostname)) return;
          var player = document.getElementById('movie_player');
          if (location.pathname.indexOf('/shorts') === 0) {
            var button = document.querySelector(forward
              ? 'button[aria-label*="Next"], button[aria-label*="ถัดไป"]'
              : 'button[aria-label*="Previous"], button[aria-label*="ก่อนหน้า"]');
            if (button) button.click(); else window.scrollBy(0, forward ? innerHeight : -innerHeight);
            return;
          }
          var query = new URLSearchParams(location.search);
          if (query.get('list') && player && player.nextVideo) {
            if (forward) player.nextVideo(); else player.previousVideo();
            return;
          }
          if (!forward) { history.back(); return; }
          var links = document.querySelectorAll(
            'ytm-watch-next-secondary-results-renderer a[href*="/watch?v="], ' +
            '#related a[href*="/watch?v="], #secondary a[href*="/watch?v="], ' +
            'ytm-item-section-renderer a[href*="/watch?v="]');
          for (var i = 0; i < links.length; i++) {
            var next = new URL(links[i].href, location.href).searchParams.get('v');
            if (next && next !== query.get('v')) { links[i].click(); return; }
          }
          if (player && player.nextVideo) player.nextVideo();
        })($forward);
    """.trimIndent()

    fun isWebPlaying(webView: WebView): Boolean = webSessions[webView] == true

    fun isWatchingVideo(webView: WebView): Boolean =
        isWebPlaying(webView) && webView in showingVideo

    fun forget(webView: WebView) {
        showingVideo.remove(webView)
        if (webSessions.remove(webView) != null) {
            publishWebControls()
            sync()
        }
    }

    fun pauseWeb(webView: WebView) {
        webView.evaluateJavascript(
            "document.querySelectorAll('video,audio').forEach(function(m){m.pause()})",
            null
        )
    }

    private fun resumeWeb(webView: WebView) {
        webView.onResume()
        webView.evaluateJavascript(
            "(function(){var m=document.querySelector('video,audio');if(m)m.play();})()",
            null
        )
    }

    /** Notification Play/Pause button. */
    fun toggle() {
        val context = appContext ?: return
        val now = snapshot()
        val webViews = synchronized(webSessions) { webSessions.keys.toList() }
        if (now.anythingPlaying) {
            if (now.surahNumber != null && !now.surahPaused) QuranSurahRepository.pausePlayback()
            webViews.filter(::isWebPlaying).forEach(::pauseWeb)
        } else if (now.surahNumber != null) {
            QuranSurahRepository.resumePlayback(context)
        } else {
            webViews.forEach(::resumeWeb)
        }
    }

    /** Notification Stop button. */
    fun stopAll() {
        val webViews = synchronized(webSessions) { webSessions.keys.toList() }
        webViews.forEach(::pauseWeb)
        webSessions.clear()
        publishWebControls()
        FloatingPlayer.dismiss()
        if (QuranSurahRepository.state.value.playingSurahNumber != null) {
            QuranSurahRepository.stopPlayback()
        }
        PhoneWebViewHolder.destroyIfDetached()
        sync()
    }

    /** Starts, refreshes or stops the foreground service to match what is playing. */
    fun sync() {
        val context = appContext ?: return
        val now = snapshot()
        val running = PlaybackKeepAliveService.isRunning
        if (now.needsService(running)) {
            if (running) {
                PlaybackKeepAliveService.refresh(context)
            } else {
                // Refused when started from the background; the next change in the app retries.
                runCatching {
                    ContextCompat.startForegroundService(
                        context,
                        Intent(context, PlaybackKeepAliveService::class.java)
                    )
                }
            }
        } else if (running) {
            context.stopService(Intent(context, PlaybackKeepAliveService::class.java))
        }
    }
}
