package com.example.freetvremote.network

import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONException
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

data class GitHubRelease(
    val version: String,
    val name: String,
    val notes: String,
    val releaseUrl: String,
    val apkUrl: String,
    val apkSha256: String
)

class GitHubReleaseClient(
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .callTimeout(30, TimeUnit.SECONDS)
        .build()
) {
    fun fetchLatestRelease(): GitHubRelease {
        val request = Request.Builder()
            .url(LATEST_RELEASE_URL)
            .header("Accept", "application/vnd.github+json")
            .header("X-GitHub-Api-Version", "2022-11-28")
            .build()

        val json = httpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IOException("GitHub release request failed with HTTP ${response.code}")
            }
            if (!response.request.url.isHttps ||
                response.request.url.host != "api.github.com"
            ) {
                throw IOException("GitHub release request redirected to an untrusted host")
            }
            response.body.string()
        }

        return try {
            val release = JSONObject(json)
            if (release.optBoolean("draft") || release.optBoolean("prerelease")) {
                throw IOException("Latest GitHub release is not a stable release")
            }

            val version = release.getString("tag_name")
            if (com.example.freetvremote.model.compareReleaseVersions(version, version) == null) {
                throw IOException("GitHub release tag is not a supported version")
            }

            val asset = release.getJSONArray("assets").let { assets ->
                (0 until assets.length())
                    .asSequence()
                    .map { assets.getJSONObject(it) }
                    .firstOrNull { it.optString("name") == APK_ASSET_NAME }
                    ?: throw IOException("GitHub release does not contain $APK_ASSET_NAME")
            }

            val digest = asset.optString("digest")
            val sha256 = digest.takeIf { it.startsWith("sha256:") }
                ?.removePrefix("sha256:")
                ?.takeIf { it.matches(Regex("[a-fA-F0-9]{64}")) }
                ?: throw IOException("GitHub release APK does not have a SHA-256 digest")
            val apkUrl = asset.getString("browser_download_url")
            if (!apkUrl.startsWith("https://github.com/Zelmask/z-free-tv/releases/download/")) {
                throw IOException("GitHub release APK URL is not trusted")
            }
            val releaseUrl = release.getString("html_url")
            if (!releaseUrl.startsWith("https://github.com/Zelmask/z-free-tv/releases/")) {
                throw IOException("GitHub release URL is not trusted")
            }

            GitHubRelease(
                version = version,
                name = release.optString("name").ifBlank { version },
                notes = release.optString("body").take(4_000),
                releaseUrl = releaseUrl,
                apkUrl = apkUrl,
                apkSha256 = sha256.lowercase()
            )
        } catch (exception: JSONException) {
            throw IOException("GitHub returned an invalid release response", exception)
        }
    }

    fun downloadApk(release: GitHubRelease, destination: java.io.File) {
        val request = Request.Builder().url(release.apkUrl).build()
        httpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IOException("GitHub APK download failed with HTTP ${response.code}")
            }
            if (response.request.url.isHttps.not() ||
                response.request.url.host !in TRUSTED_DOWNLOAD_HOSTS
            ) {
                throw IOException("GitHub APK download redirected to an untrusted host")
            }
            val body = response.body
            if (body.contentLength() > MAX_APK_SIZE_BYTES) {
                throw IOException("GitHub APK exceeds the maximum allowed size")
            }

            val digest = java.security.MessageDigest.getInstance("SHA-256")
            body.byteStream().use { input ->
                destination.outputStream().buffered().use { output ->
                    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                    var totalBytes = 0L
                    while (true) {
                        val read = input.read(buffer)
                        if (read < 0) break
                        totalBytes += read
                        if (totalBytes > MAX_APK_SIZE_BYTES) {
                            throw IOException("GitHub APK exceeds the maximum allowed size")
                        }
                        digest.update(buffer, 0, read)
                        output.write(buffer, 0, read)
                    }
                }
            }

            val actualHash = digest.digest().joinToString("") { "%02x".format(it) }
            if (!actualHash.equals(release.apkSha256, ignoreCase = true)) {
                throw IOException("GitHub APK SHA-256 verification failed")
            }
        }
    }

    companion object {
        private const val LATEST_RELEASE_URL =
            "https://api.github.com/repos/Zelmask/z-free-tv/releases/latest"
        private const val APK_ASSET_NAME = "z-free-tv.apk"
        private const val MAX_APK_SIZE_BYTES = 100L * 1024 * 1024
        private val TRUSTED_DOWNLOAD_HOSTS = setOf(
            "github.com",
            "release-assets.githubusercontent.com",
            "objects.githubusercontent.com"
        )
    }
}
