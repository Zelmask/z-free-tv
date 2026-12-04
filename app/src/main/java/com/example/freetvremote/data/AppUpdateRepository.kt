package com.example.freetvremote.data

import android.content.Context
import android.content.pm.PackageManager
import androidx.core.content.pm.PackageInfoCompat
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.freetvremote.model.AppUpdateSnapshot
import com.example.freetvremote.model.compareReleaseVersions
import com.example.freetvremote.network.GitHubRelease
import com.example.freetvremote.network.GitHubReleaseClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException

private val Context.updateDataStore by preferencesDataStore(name = "app_update_prefs")

class AppUpdateRepository(
    private val context: Context,
    private val releaseClient: GitHubReleaseClient = GitHubReleaseClient()
) {
    private object Keys {
        val AUTO_CHECK = booleanPreferencesKey("auto_check")
        val RELEASE_VERSION = stringPreferencesKey("release_version")
        val RELEASE_NAME = stringPreferencesKey("release_name")
        val RELEASE_NOTES = stringPreferencesKey("release_notes")
        val RELEASE_URL = stringPreferencesKey("release_url")
        val APK_URL = stringPreferencesKey("apk_url")
        val APK_SHA256 = stringPreferencesKey("apk_sha256")
        val LAST_CHECKED = longPreferencesKey("last_checked")
        val CHECK_FAILED = booleanPreferencesKey("check_failed")
    }

    val snapshotFlow: Flow<AppUpdateSnapshot> = context.updateDataStore.data.map { preferences ->
        AppUpdateSnapshot(
            autoCheckEnabled = preferences[Keys.AUTO_CHECK] ?: true,
            releaseVersion = preferences[Keys.RELEASE_VERSION],
            releaseName = preferences[Keys.RELEASE_NAME],
            releaseNotes = preferences[Keys.RELEASE_NOTES],
            releaseUrl = preferences[Keys.RELEASE_URL],
            apkUrl = preferences[Keys.APK_URL],
            apkSha256 = preferences[Keys.APK_SHA256],
            lastCheckedMs = preferences[Keys.LAST_CHECKED],
            lastCheckFailed = preferences[Keys.CHECK_FAILED] ?: false
        )
    }

    suspend fun setAutoCheckEnabled(enabled: Boolean) {
        context.updateDataStore.edit { it[Keys.AUTO_CHECK] = enabled }
    }

    suspend fun checkForUpdates() = withContext(Dispatchers.IO) {
        try {
            val release = releaseClient.fetchLatestRelease()
            context.updateDataStore.edit { preferences ->
                preferences[Keys.RELEASE_VERSION] = release.version
                preferences[Keys.RELEASE_NAME] = release.name
                preferences[Keys.RELEASE_NOTES] = release.notes
                preferences[Keys.RELEASE_URL] = release.releaseUrl
                preferences[Keys.APK_URL] = release.apkUrl
                preferences[Keys.APK_SHA256] = release.apkSha256
                preferences[Keys.LAST_CHECKED] = System.currentTimeMillis()
                preferences[Keys.CHECK_FAILED] = false
            }
        } catch (exception: IOException) {
            context.updateDataStore.edit { preferences ->
                preferences[Keys.LAST_CHECKED] = System.currentTimeMillis()
                preferences[Keys.CHECK_FAILED] = true
            }
            throw exception
        }
    }

    suspend fun downloadLatestApk(): File = withContext(Dispatchers.IO) {
        val snapshot = snapshotFlow.first()
        val version = snapshot.releaseVersion
        val apkUrl = snapshot.apkUrl
        val sha256 = snapshot.apkSha256
        if (!snapshot.updateAvailable || version == null || apkUrl == null || sha256 == null) {
            throw IOException("No verified app update is available")
        }

        val updatesDirectory = File(context.cacheDir, UPDATE_DIRECTORY)
        if (!updatesDirectory.exists() && !updatesDirectory.mkdirs()) {
            throw IOException("Could not create update download directory")
        }
        val apkFile = File(updatesDirectory, APK_FILE_NAME)
        val temporaryFile = File(updatesDirectory, "$APK_FILE_NAME.part")
        temporaryFile.delete()

        val release = GitHubRelease(
            version = version,
            name = snapshot.releaseName ?: version,
            notes = snapshot.releaseNotes.orEmpty(),
            releaseUrl = snapshot.releaseUrl.orEmpty(),
            apkUrl = apkUrl,
            apkSha256 = sha256
        )
        try {
            releaseClient.downloadApk(release, temporaryFile)
            validatePackage(temporaryFile, version)
            if (apkFile.exists() && !apkFile.delete()) {
                throw IOException("Could not replace the previous downloaded APK")
            }
            if (!temporaryFile.renameTo(apkFile)) {
                throw IOException("Could not prepare the downloaded APK for installation")
            }
            apkFile
        } catch (exception: IOException) {
            temporaryFile.delete()
            throw exception
        } finally {
            temporaryFile.delete()
        }
    }

    private fun validatePackage(apkFile: File, releaseVersion: String) {
        val archiveInfo = context.packageManager.getPackageArchiveInfo(apkFile.absolutePath, 0)
            ?: throw IOException("Downloaded file is not a valid Android package")
        if (archiveInfo.packageName != context.packageName) {
            throw IOException("Downloaded APK belongs to a different app")
        }
        if (compareReleaseVersions(releaseVersion, archiveInfo.versionName.orEmpty()) != 0) {
            throw IOException("Downloaded APK version does not match the GitHub release")
        }

        val installedInfo = try {
            context.packageManager.getPackageInfo(context.packageName, 0)
        } catch (exception: PackageManager.NameNotFoundException) {
            throw IOException("Installed app package could not be verified", exception)
        }
        if (PackageInfoCompat.getLongVersionCode(archiveInfo) <=
            PackageInfoCompat.getLongVersionCode(installedInfo)
        ) {
            throw IOException("Downloaded APK is not newer than the installed app")
        }
    }

    companion object {
        private const val UPDATE_DIRECTORY = "updates"
        private const val APK_FILE_NAME = "z-free-tv.apk"
    }
}
