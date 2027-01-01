package com.ruchdir.muslimauto.home

import android.app.Application
import android.media.AudioManager
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CarAudioFocusManagerTest {
    private val events = mutableListOf<String>()

    /** Behaves like the Surah player: pausing and resuming report back to the manager. */
    private val callbacks: CarAudioFocusManager.FocusCallbacks by lazy {
        CarAudioFocusManager.FocusCallbacks(
            onStopRequested = { userPause() },
            onPauseRequested = { userPause() },
            onPlayRequested = { play() }
        )
    }

    private fun play() {
        events += "play"
        CarAudioFocusManager.acquireFocus(
            ApplicationProvider.getApplicationContext<Application>(),
            OWNER, transient = false, title = "t", subtitle = "s", callbacks = callbacks
        )
    }

    private fun userPause() {
        events += "pause"
        CarAudioFocusManager.setPausedState(OWNER, paused = true)
    }

    private fun focus(change: Int) {
        CarAudioFocusManager.onFocusChange(change)
        shadowOf(Looper.getMainLooper()).idle()
    }

    @Before
    fun startPlaying() {
        play()
        events.clear()
    }

    @After
    fun release() {
        CarAudioFocusManager.releaseFocus(OWNER)
        shadowOf(Looper.getMainLooper()).idle()
    }

    @Test
    fun resumesAfterAShortInterruption() {
        focus(AudioManager.AUDIOFOCUS_LOSS_TRANSIENT)
        focus(AudioManager.AUDIOFOCUS_GAIN)
        assertEquals(listOf("pause", "play"), events)
    }

    @Test
    fun resumesAfterTwoInterruptionsInARow() {
        focus(AudioManager.AUDIOFOCUS_LOSS_TRANSIENT)
        focus(AudioManager.AUDIOFOCUS_LOSS_TRANSIENT)
        focus(AudioManager.AUDIOFOCUS_GAIN)
        assertEquals(listOf("pause", "pause", "play"), events)
    }

    @Test
    fun staysPausedWhenTheUserHadPaused() {
        userPause()
        focus(AudioManager.AUDIOFOCUS_LOSS_TRANSIENT)
        focus(AudioManager.AUDIOFOCUS_GAIN)
        assertEquals(listOf("pause", "pause"), events)
    }

    @Test
    fun staysPausedWhenTheUserPausesDuringTheInterruption() {
        focus(AudioManager.AUDIOFOCUS_LOSS_TRANSIENT)
        userPause()
        focus(AudioManager.AUDIOFOCUS_GAIN)
        assertEquals(listOf("pause", "pause"), events)
    }

    @Test
    fun staysPausedWhenAnotherPlayerTakesOver() {
        focus(AudioManager.AUDIOFOCUS_LOSS)
        focus(AudioManager.AUDIOFOCUS_GAIN)
        assertEquals(listOf("pause"), events)
    }

    private companion object {
        const val OWNER = "test"
    }
}
