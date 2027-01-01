package com.ruchdir.muslimauto.car

import android.app.Application
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.TextView
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CarKeyboardTargetTest {
    @Test
    fun typedTextCannotBreakOutOfTheScript() {
        val script = WebFieldTarget.insertScript("a'\"\\b\n</script>ก")
        assertTrue(script, script.contains("""'insertText',false,"a'\"\\b\n<\/script>ก")"""))
    }

    @Test
    fun scriptResultsAreDecoded() {
        assertEquals("password", WebFieldTarget.decode("\"password\""))
        assertEquals("", WebFieldTarget.decode("null"))
        assertEquals("", WebFieldTarget.decode(null))
    }

    private class FakeSpeech : CarDictation {
        var language = ""
        var listener: CarDictation.Listener? = null
        var cancelled = 0
        override fun start(languageTag: String, listener: CarDictation.Listener) {
            language = languageTag
            this.listener = listener
        }
        override fun stop() = Unit
        override fun cancel() { cancelled++ }
    }

    private class FieldTarget(private val field: EditText) : CarKeyboardTarget {
        override fun type(text: String) { field.append(text) }
        override fun backspace() = Unit
        override fun submit() = Unit
        override fun preview(result: (String) -> Unit) = result(field.text.toString())
    }

    private val app = ApplicationProvider.getApplicationContext<Application>()
    private val speech = FakeSpeech()
    private val field = EditText(app)
    private val keyboard = CarKeyboardView(app, speech)

    private fun tap(label: String) {
        fun find(view: View): View? {
            if (view.contentDescription == label || (view as? TextView)?.text?.toString() == label) return view
            val group = view as? ViewGroup ?: return null
            return (0 until group.childCount).firstNotNullOfOrNull { find(group.getChildAt(it)) }
        }
        requireNotNull(find(keyboard)) { "no key $label" }.performClick()
    }

    @Test
    fun spokenWordsAreTypedInTheLanguageOfTheKeys() {
        keyboard.open(FieldTarget(field), thaiUi = false)
        tap("Speak to type")
        assertEquals("en-US", speech.language)
        speech.listener!!.onPartial("you")
        assertEquals("partial words are not typed yet", "", field.text.toString())
        speech.listener!!.onDone("youtube")
        assertEquals("youtube", field.text.toString())
        assertFalse(keyboard.isListening)

        tap("ไทย")
        tap("Speak to type")
        assertEquals("th-TH", speech.language)
        speech.listener!!.onError("no speech")
        assertEquals("youtube", field.text.toString())
        assertFalse(keyboard.isListening)
    }

    @Test
    fun closingTheKeyboardDropsWhatArrivesAfterwards() {
        keyboard.open(FieldTarget(field), thaiUi = false)
        tap("Speak to type")
        keyboard.close()
        assertEquals(1, speech.cancelled)
        speech.listener!!.onDone("late words")
        assertEquals("", field.text.toString())
    }

}
