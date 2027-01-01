package com.ruchdir.muslimauto.update

import android.app.Application
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.ApplicationInfo
import android.content.pm.ResolveInfo
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CarListingTest {

    @Test
    fun onlyAnInstallRecordedAsGooglePlayShowsOnTheCar() {
        assertTrue(CarListing.Source("com.android.vending", null).shownOnCar)
        assertFalse(CarListing.Source("com.google.android.packageinstaller", null).shownOnCar)
        assertFalse(CarListing.Source(null, null).shownOnCar)
    }

    @Test
    fun theInstallRequestNamesGooglePlayAndLetsTheInstallerReadTheCopy() {
        val apk = Uri.parse("content://com.ruchdir.muslimauto.carinstall/car_install/muslimauto.apk")
        val intent = CarListing.installIntent(apk)

        assertEquals(apk, intent.data)
        assertEquals("application/vnd.android.package-archive", intent.type)
        assertEquals("com.android.vending", intent.getStringExtra(Intent.EXTRA_INSTALLER_PACKAGE_NAME))
        assertTrue(intent.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION != 0)
    }

    @Test
    fun theCopyOfTheAppGoesOnlyToTheSystemInstaller() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val apk = File.createTempFile("base", ".apk").apply { writeText("apk bytes") }
        context.applicationInfo.sourceDir = apk.absolutePath
        val installer = ResolveInfo().apply {
            activityInfo = ActivityInfo().apply {
                packageName = "com.google.android.packageinstaller"
                name = "com.android.packageinstaller.InstallStart"
                applicationInfo = ApplicationInfo().apply { flags = ApplicationInfo.FLAG_SYSTEM }
            }
        }
        val uri = Uri.parse("content://${context.packageName}.carinstall/car_install/muslimauto.apk")
        @Suppress("DEPRECATION")
        shadowOf(context.packageManager).addResolveInfoForIntent(CarListing.installIntent(uri), installer)

        val request = CarListing.reinstallIntent(context)

        assertEquals(uri, request?.data)
        assertEquals("com.google.android.packageinstaller", request?.component?.packageName)
        assertEquals("apk bytes", context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() })
    }
}
