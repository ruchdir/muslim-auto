package com.ruchdir.muslimauto.ui

import com.ruchdir.muslimauto.update.ReleaseInfo
import com.ruchdir.muslimauto.update.UpdateCheckResult
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateNoticeTest {

    private val hour = 60 * 60 * 1000L

    private fun newer(tag: String) = UpdateCheckResult.UpdateAvailable(
        "0.0.1", ReleaseInfo(tag, tag, "", "", null, null, 0L)
    )

    @After
    fun tearDown() = UpdateNotice.reset()

    @Test
    fun looksAgainOnlyAfterSomeHours() {
        assertTrue(UpdateNotice.isDue(0))
        UpdateNotice.started()
        assertFalse(UpdateNotice.isDue(0))
        UpdateNotice.take(UpdateCheckResult.UpToDate("0.0.1", "v0.0.1"), 0)
        assertNull(UpdateNotice.available)
        assertFalse(UpdateNotice.isDue(5 * hour))
        assertTrue(UpdateNotice.isDue(6 * hour))
    }

    @Test
    fun aFailedCheckSaysNothingAndIsTriedAgain() {
        UpdateNotice.started()
        UpdateNotice.take(UpdateCheckResult.Error("offline"), 0)
        assertNull(UpdateNotice.available)
        assertTrue(UpdateNotice.isDue(1))
    }

    @Test
    fun puttingItOffClosesTheWindowAndKeepsTheIcon() {
        UpdateNotice.take(newer("v0.0.2"), 0)
        assertTrue(UpdateNotice.isAsking)
        UpdateNotice.dismiss()
        assertFalse(UpdateNotice.isAsking)
        assertEquals("v0.0.2", UpdateNotice.available?.tagName)

        // Looking again does not reopen the window for the same version, but does for a later one.
        UpdateNotice.take(newer("v0.0.2"), 6 * hour)
        assertFalse(UpdateNotice.isAsking)
        assertEquals("v0.0.2", UpdateNotice.available?.tagName)
        UpdateNotice.take(newer("v0.0.3"), 12 * hour)
        assertTrue(UpdateNotice.isAsking)
    }

    @Test
    fun onceDownloadedThereIsNothingLeftToSay() {
        UpdateNotice.take(newer("v0.0.2"), 0)
        UpdateNotice.downloaded("v0.0.2")
        UpdateNotice.dismiss()
        assertNull(UpdateNotice.available)
        UpdateNotice.take(newer("v0.0.2"), 6 * hour)
        assertNull(UpdateNotice.available)
        assertFalse(UpdateNotice.isAsking)
    }
}
