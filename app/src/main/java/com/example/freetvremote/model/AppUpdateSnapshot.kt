package com.example.freetvremote.model

data class AppUpdateSnapshot(
    val autoCheckEnabled: Boolean = true,
    val releaseVersion: String? = null,
    val releaseName: String? = null,
    val releaseNotes: String? = null,
    val releaseUrl: String? = null,
    val apkUrl: String? = null,
    val apkSha256: String? = null,
    val lastCheckedMs: Long? = null,
    val lastCheckFailed: Boolean = false
) {
    val updateAvailable: Boolean
        get() = releaseVersion?.let {
            compareReleaseVersions(it, com.example.freetvremote.BuildConfig.VERSION_NAME)
                ?.let { comparison -> comparison > 0 }
        } ?: false
}

fun compareReleaseVersions(left: String, right: String): Int? {
    fun components(version: String): List<Int>? {
        val normalized = version.removePrefix("v")
        if (!normalized.matches(Regex("""\d+(?:\.\d+){0,3}"""))) return null
        return normalized.split('.').map { it.toIntOrNull() ?: return null }
    }

    val leftParts = components(left) ?: return null
    val rightParts = components(right) ?: return null
    val count = maxOf(leftParts.size, rightParts.size)
    for (index in 0 until count) {
        val comparison = (leftParts.getOrElse(index) { 0 })
            .compareTo(rightParts.getOrElse(index) { 0 })
        if (comparison != 0) return comparison
    }
    return 0
}
