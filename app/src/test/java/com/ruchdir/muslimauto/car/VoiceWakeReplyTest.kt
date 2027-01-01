package com.ruchdir.muslimauto.car

import android.Manifest
import android.app.Application
import android.content.ComponentName
import android.content.Context
import android.content.IntentFilter
import android.os.Looper
import android.speech.RecognitionService
import android.speech.RecognizerIntent
import androidx.test.core.app.ApplicationProvider
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowSpeechRecognizer
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class VoiceWakeReplyTest {

    private class FakeReply : VoiceReply {
        var said: String? = null
        var finished: ((Boolean) -> Unit)? = null
        override fun warmUp(context: Context) = Unit
        override fun say(context: Context, text: String, locale: Locale, onFinished: (Boolean) -> Unit) {
            said = text
            finished = onFinished
        }
        override fun stop() = Unit
        override fun shutdown() = Unit
    }

    private val app: Application = ApplicationProvider.getApplicationContext()
    private val reply = FakeReply()
    private lateinit var real: VoiceReply

    @Before
    fun setUp() {
        shadowOf(app).grantPermissions(Manifest.permission.RECORD_AUDIO)
        val service = ComponentName(app, "FakeRecognitionService")
        shadowOf(app.packageManager).addServiceIfNotPresent(service)
        shadowOf(app.packageManager)
            .addIntentFilterForService(service, IntentFilter(RecognitionService.SERVICE_INTERFACE))
        ShadowSpeechRecognizer.reset()
        real = CarVoiceCommandManager.voiceReply
        CarVoiceCommandManager.voiceReply = reply
    }

    @After
    fun tearDown() {
        CarVoiceCommandManager.dismiss()
        shadowOf(Looper.getMainLooper()).idle()
        CarVoiceCommandManager.voiceReply = real
    }

    private fun wake(phrase: String) {
        CarVoiceCommandManager.handleWakeUtteranceLocked(app, phrase, fromPartial = false)
        shadowOf(Looper.getMainLooper()).idle()
    }

    private fun answered() {
        reply.finished!!.invoke(true)
        shadowOf(Looper.getMainLooper()).idle()
    }

    private fun heardLanguage(): String? =
        shadowOf(ShadowSpeechRecognizer.getLatestSpeechRecognizer())
            .lastRecognizerIntent
            .getStringExtra(RecognizerIntent.EXTRA_LANGUAGE)

    @Test
    fun wakeNameAloneIsAnsweredBeforeTheMicrophoneOpens() {
        wake("ไฮฮาน")

        assertEquals("พร้อมแล้ว สั่งได้เลย", reply.said)
        assertTrue(CarVoiceCommandManager.state.value.speaking)
        assertEquals(VoicePhase.LISTENING, CarVoiceCommandManager.state.value.phase)
        assertNull("opened while still answering", ShadowSpeechRecognizer.getLatestSpeechRecognizer())

        answered()

        assertFalse(CarVoiceCommandManager.state.value.speaking)
        assertEquals("th-TH", heardLanguage())
    }

    @Test
    fun englishCallIsAnsweredAndHeardInEnglish() {
        wake("hi han")
        assertEquals("Yes, go ahead.", reply.said)
        answered()
        assertEquals("en-US", heardLanguage())
    }

    @Test
    fun closingTheWindowWhileItAnswersKeepsTheMicrophoneShut() {
        wake("สวัสดีฮาน")
        CarVoiceCommandManager.dismiss()
        shadowOf(Looper.getMainLooper()).idle()
        answered()

        assertNull(ShadowSpeechRecognizer.getLatestSpeechRecognizer())
        assertEquals(VoicePhase.IDLE, CarVoiceCommandManager.state.value.phase)
    }
}
