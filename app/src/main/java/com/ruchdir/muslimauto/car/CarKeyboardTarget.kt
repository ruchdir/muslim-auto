package com.ruchdir.muslimauto.car

import android.view.KeyCharacterMap
import android.view.KeyEvent
import android.webkit.WebView
import org.json.JSONObject
import org.json.JSONTokener

/** Where the car keyboard's keys go. */
internal interface CarKeyboardTarget {
    fun type(text: String)
    fun backspace()
    fun submit()

    /** The field's text for the line above the keys, with passwords masked. */
    fun preview(result: (String) -> Unit)
}

/** Speech to text for the keyboard's microphone key. */
internal interface CarDictation {
    interface Listener {
        fun onPartial(text: String)

        /** Listening ended; [text] is empty when nothing was heard. */
        fun onDone(text: String)
        fun onError(message: String)
    }

    fun start(languageTag: String, listener: Listener)

    /** The speaker has finished: deliver what was heard. */
    fun stop()

    fun cancel()
}

/**
 * The text field that has focus on a web page. The system keyboard cannot appear on the car
 * display, so text is inserted by script; fields inside a frame from another site, which script
 * cannot reach, get key events instead (Latin characters only).
 */
internal class WebFieldTarget(private val webView: WebView) : CarKeyboardTarget {

    override fun type(text: String) {
        webView.evaluateJavascript(insertScript(text)) { result ->
            if (decode(result) == FRAME) sendAsKeys(text)
        }
    }

    override fun backspace() = sendKey(KeyEvent.KEYCODE_DEL)

    override fun submit() = sendKey(KeyEvent.KEYCODE_ENTER)

    override fun preview(result: (String) -> Unit) {
        webView.evaluateJavascript(VALUE_SCRIPT) { raw ->
            val value = decode(raw)
            result(if (value == FRAME) "" else value)
        }
    }

    private fun sendKey(code: Int) {
        webView.requestFocus()
        webView.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, code))
        webView.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_UP, code))
    }

    private fun sendAsKeys(text: String) {
        val events = runCatching {
            KeyCharacterMap.load(KeyCharacterMap.VIRTUAL_KEYBOARD).getEvents(text.toCharArray())
        }.getOrNull() ?: return
        webView.requestFocus()
        events.forEach { webView.dispatchKeyEvent(it) }
    }

    companion object {
        const val FRAME = "frame"

        private const val ACTIVE = "var e=document.activeElement;" +
            "while(e&&e.shadowRoot&&e.shadowRoot.activeElement)e=e.shadowRoot.activeElement;"

        /** "text", "password", "frame", or empty when nothing that takes typing has focus. */
        const val KIND_SCRIPT = "(function(){$ACTIVE" +
            "if(!e)return '';if(e.tagName==='IFRAME')return '$FRAME';" +
            "if(e.isContentEditable||e.tagName==='TEXTAREA')return 'text';" +
            "if(e.tagName!=='INPUT')return '';" +
            "var t=(e.type||'').toLowerCase();" +
            "if(/^(button|checkbox|radio|submit|reset|file|image|range|color|hidden)$/.test(t))return '';" +
            "return t==='password'?'password':'text';})()"

        private const val VALUE_SCRIPT = "(function(){$ACTIVE" +
            "if(!e)return '';if(e.tagName==='IFRAME')return '$FRAME';" +
            "var v=e.isContentEditable?e.textContent:(e.value||'');" +
            "return (e.type||'').toLowerCase()==='password'?'•'.repeat(v.length):v;})()"

        internal fun insertScript(text: String): String =
            "(function(){$ACTIVE" +
                "if(e&&e.tagName==='IFRAME')return '$FRAME';" +
                "document.execCommand('insertText',false,${JSONObject.quote(text)});return 'ok';})()"

        /** evaluateJavascript hands results back as JSON. */
        fun decode(raw: String?): String =
            runCatching { JSONTokener(raw.orEmpty()).nextValue() as? String }.getOrNull().orEmpty()
    }
}
