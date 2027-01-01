package com.ruchdir.muslimauto.home

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class MediaButtonRoutingTest {

    private fun controls() = CarAudioFocusManager.FocusCallbacks(onStopRequested = {})

    @Test
    fun steeringWheelFollowsWhateverStartedLast() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val quran = controls()
        val youtube = controls()
        fun playQuran() = CarAudioFocusManager.acquireFocus(app, "test", false, "Ya-Sin", "", quran)

        playQuran()
        CarAudioFocusManager.setWebPlayback(app, true, "Clip", youtube)
        // The Qur'an pauses because the clip took the sound; the buttons stay with the clip.
        CarAudioFocusManager.setPausedState("test", paused = true)
        assertSame(youtube, CarAudioFocusManager.currentControls())
        CarAudioFocusManager.setWebPlayback(app, false, "Clip", youtube)
        assertSame(youtube, CarAudioFocusManager.currentControls())

        playQuran()
        CarAudioFocusManager.setWebPlayback(app, false, "Clip", youtube)
        assertSame(quran, CarAudioFocusManager.currentControls())

        CarAudioFocusManager.clearWebPlayback()
        CarAudioFocusManager.releaseFocus("test")
        assertNull(CarAudioFocusManager.currentControls())
    }
}
