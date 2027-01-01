package com.ruchdir.muslimauto.playback

import android.annotation.SuppressLint
import android.content.Context
import android.content.MutableContextWrapper
import android.view.View
import android.view.ViewGroup
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import com.ruchdir.muslimauto.browser.WebAdBlockManager
import com.ruchdir.muslimauto.state.BrowserWebViewConfig
import com.ruchdir.muslimauto.state.DashBridgeController

/**
 * Owns the phone browser's WebView for the whole process, so a playing page survives the
 * activity being swiped away and is shown again (still playing) when the app reopens.
 */
@SuppressLint("StaticFieldLeak") // Holds only the application context while no activity is attached.
object PhoneWebViewHolder {

    private var webView: WebView? = null

    /** Bumped when the floating player returns the WebView, so Compose attaches it again. */
    var attachGeneration by mutableIntStateOf(0)
        private set

    /** True when a page is still playing from an earlier activity. */
    fun isPlaying(): Boolean = webView?.let(BackgroundPlayback::isWebPlaying) == true

    /** The caller sets its clients on the returned view every time. */
    fun obtain(activityContext: Context, isDesktopUserAgent: Boolean): WebView {
        webView?.let { existing ->
            FloatingPlayer.dismiss()
            (existing.context as? MutableContextWrapper)?.baseContext = activityContext
            (existing.parent as? ViewGroup)?.removeView(existing)
            return existing
        }
        return BackgroundWebView(MutableContextWrapper(activityContext)).also { created ->
            BrowserWebViewConfig.configure(created, isDesktopUserAgent)
            created.setRendererPriorityPolicy(WebView.RENDERER_PRIORITY_IMPORTANT, false)
            BackgroundPlayback.attach(created)
            webView = created
        }
    }

    /** The app left the screen: float a playing video above other apps, if allowed. */
    fun floatIfWatching(context: Context) {
        val view = webView ?: return
        if (!BackgroundPlayback.isWatchingVideo(view)) return
        if (DashBridgeController.uiState.value.isCarConnected) return
        val wrapper = view.context as? MutableContextWrapper ?: return
        val activity = wrapper.baseContext
        wrapper.baseContext = context.applicationContext
        if (!FloatingPlayer.show(context, view)) wrapper.baseContext = activity
    }

    /** The app is visible again: take the WebView back from the floating window. */
    fun returnToApp(activityContext: Context) {
        val view = webView ?: return
        if (!FloatingPlayer.isShowing) return
        FloatingPlayer.dismiss()
        (view.context as? MutableContextWrapper)?.baseContext = activityContext
        attachGeneration++
    }

    /** The activity is going away: keep a playing page, destroy an idle one. */
    fun release() {
        val view = webView ?: return
        if (!FloatingPlayer.isShowing) {
            (view.parent as? ViewGroup)?.removeView(view)
            if (!BackgroundPlayback.isWebPlaying(view)) {
                destroy()
                return
            }
        }
        // Drop everything that references the dead activity.
        view.setOnTouchListener(null)
        view.webChromeClient = WebChromeClient()
        view.webViewClient = DetachedClient()
        (view.context as? MutableContextWrapper)?.let { it.baseContext = it.baseContext.applicationContext }
    }

    fun pauseIfDetached() {
        val view = webView ?: return
        if (FloatingPlayer.isShowing) FloatingPlayer.dismiss()
        if (!view.isAttachedToWindow) BackgroundPlayback.pauseWeb(view)
    }

    fun destroyIfDetached() {
        if (webView?.isAttachedToWindow == false) destroy()
    }

    private fun destroy() {
        val view = webView ?: return
        webView = null
        BackgroundPlayback.forget(view)
        view.stopLoading()
        view.destroy()
    }

    /** Chromium stops media work for hidden windows; stay "visible" while something plays. */
    private class BackgroundWebView(context: Context) : WebView(context) {
        override fun onWindowVisibilityChanged(visibility: Int) {
            val keep = BackgroundPlayback.isWebPlaying(this)
            super.onWindowVisibilityChanged(if (keep) View.VISIBLE else visibility)
        }
    }

    /** Ad blocking and in-app navigation still apply while nothing is on screen. */
    private class DetachedClient : WebViewClient() {
        override fun shouldInterceptRequest(view: WebView?, request: WebResourceRequest?): WebResourceResponse? =
            WebAdBlockManager.interceptRequest(request) ?: super.shouldInterceptRequest(view, request)

        override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean =
            !BrowserWebViewConfig.shouldKeepInWebView(request?.url?.toString())

        override fun doUpdateVisitedHistory(view: WebView?, url: String?, isReload: Boolean) {
            super.doUpdateVisitedHistory(view, url, isReload)
            BrowserWebViewConfig.flushCookies()
            if (view != null) {
                WebAdBlockManager.injectScriptsIfNeeded(view, url)
                if (!url.isNullOrBlank() && !DashBridgeController.uiState.value.isCarConnected) {
                    DashBridgeController.setCurrentUrl(url)
                }
            }
        }

        override fun onPageFinished(view: WebView?, url: String?) {
            super.onPageFinished(view, url)
            BackgroundPlayback.injectMediaScript(view, keepVisible = true)
            if (view != null) WebAdBlockManager.injectScriptsIfNeeded(view, url)
        }
    }
}
