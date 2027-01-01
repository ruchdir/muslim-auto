package com.ruchdir.muslimauto.update

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import androidx.core.net.toUri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Android Auto lists a sideloaded car app only when Android records Google Play as its installer.
 * A tapped APK records the phone's package installer instead, so the app can ask that installer to
 * install the app's own APK again, naming Google Play (what KingInstaller does for other apps).
 * The person confirms in the system's own window, and settings are kept.
 */
object CarListing {

    const val PLAY_STORE = "com.android.vending"
    private const val APK_MIME = "application/vnd.android.package-archive"

    /** [requester] is who asked for the install; Android records it from Android 11. */
    data class Source(val installer: String?, val requester: String?) {
        val shownOnCar: Boolean get() = installer == PLAY_STORE
    }

    fun source(context: Context): Source = runCatching {
        val manager = context.packageManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val info = manager.getInstallSourceInfo(context.packageName)
            Source(info.installingPackageName, info.initiatingPackageName)
        } else {
            @Suppress("DEPRECATION")
            Source(manager.getInstallerPackageName(context.packageName), null)
        }
    }.getOrDefault(Source(null, null))

    fun mayInstall(context: Context): Boolean = context.packageManager.canRequestPackageInstalls()

    /** The system page with "Allow from this source" for this app. */
    fun allowInstallIntent(context: Context): Intent =
        Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, "package:${context.packageName}".toUri())

    /** Copies the installed APK and returns the request to install it again, or null if this phone cannot. */
    suspend fun reinstallIntent(context: Context): Intent? = withContext(Dispatchers.IO) {
        runCatching {
            val app = context.applicationInfo
            // A single file is all that can be handed to the installer this way.
            if (!app.splitSourceDirs.isNullOrEmpty()) return@runCatching null
            val copy = apkCopy(context).apply { parentFile?.mkdirs() }
            File(app.sourceDir).copyTo(copy, overwrite = true)
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.carinstall", copy)
            val intent = installIntent(uri)
            systemInstaller(context, intent)?.let { intent.setComponent(it) }
        }.getOrNull()
    }

    @Suppress("DEPRECATION")
    internal fun installIntent(apk: Uri): Intent = Intent(Intent.ACTION_INSTALL_PACKAGE)
        .setDataAndType(apk, APK_MIME)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        .putExtra(Intent.EXTRA_INSTALLER_PACKAGE_NAME, PLAY_STORE)

    /** Only the phone's own installer: another app offering to open APKs must not get the request. */
    private fun systemInstaller(context: Context, intent: Intent): ComponentName? {
        val found = context.packageManager
            .queryIntentActivities(intent, PackageManager.MATCH_SYSTEM_ONLY)
            .map { it.activityInfo }
        val installer = found.firstOrNull { it.packageName == "com.google.android.packageinstaller" }
            ?: found.firstOrNull { "packageinstaller" in it.packageName }
        return installer?.let { ComponentName(it.packageName, it.name) }
    }

    /** Removes the copy once it has done its work. */
    fun clearCopy(context: Context) {
        apkCopy(context).delete()
    }

    private fun apkCopy(context: Context) = File(context.cacheDir, "car-install/muslimauto.apk")
}
