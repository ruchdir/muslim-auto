package com.ruchdir.muslimauto.car

import android.os.Process
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class MuslimAutoMediaServiceTest {

    @Test
    fun androidAutoCanConnectAndStrangersCannot() {
        val service = Robolectric.buildService(MuslimAutoMediaService::class.java).create().get()
        assertNotNull("Android Auto needs a session token", service.sessionToken)
        val auto = "com.google.android.projection.gearhead"
        val root = service.onGetRoot(auto, Process.myUid() + 1, null)
        assertNotNull(root)
        assertNull(service.onGetRoot("com.example.stranger", Process.myUid() + 1, null))
    }
}
