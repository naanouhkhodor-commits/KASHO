package com.kasho.app.data.update

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class GitHubAsset(
    val name: String,
    @SerialName("browser_download_url") val downloadUrl: String,
    val size: Long = 0,
)

@Serializable
data class GitHubRelease(
    @SerialName("tag_name") val tagName: String,
    val name: String? = null,
    val body: String? = null,
    @SerialName("html_url") val htmlUrl: String? = null,
    val draft: Boolean = false,
    val prerelease: Boolean = false,
    @SerialName("published_at") val publishedAt: String? = null,
    val assets: List<GitHubAsset> = emptyList(),
)

data class UpdateInfo(
    val version: String,
    val changelog: String,
    val apkUrl: String,
    val apkSize: Long,
    val checksumUrl: String,
    val pageUrl: String?,
)

object ReleaseParser {
    private val json = Json { ignoreUnknownKeys = true }

    fun parse(body: String): GitHubRelease = json.decodeFromString(GitHubRelease.serializer(), body)

    /**
     * Returns update info when [release] is newer than [currentVersion] and contains an APK
     * plus its SHA-256 checksum file. Releases without a checksum are refused.
     */
    fun toUpdate(release: GitHubRelease, currentVersion: String): UpdateInfo? {
        if (release.draft || release.prerelease) return null
        val version = release.tagName.removePrefix("v").removePrefix("V")
        if (Version.compare(version, currentVersion) <= 0) return null
        val apk = release.assets.firstOrNull { it.name.endsWith(".apk", ignoreCase = true) } ?: return null
        val sum = release.assets.firstOrNull { it.name.equals(apk.name + ".sha256", ignoreCase = true) }
            ?: release.assets.firstOrNull { it.name.equals("SHA256SUMS", ignoreCase = true) || it.name.endsWith(".sha256") }
            ?: return null
        if (!UpdateSecurity.isOfficialUrl(apk.downloadUrl) || !UpdateSecurity.isOfficialUrl(sum.downloadUrl)) return null
        return UpdateInfo(
            version = version,
            changelog = release.body?.trim().orEmpty(),
            apkUrl = apk.downloadUrl,
            apkSize = apk.size,
            checksumUrl = sum.downloadUrl,
            pageUrl = release.htmlUrl,
        )
    }
}

object Version {
    /** Semantic version compare of "1.2.3" style strings (suffixes such as "-debug" ignored). */
    fun compare(a: String, b: String): Int {
        val pa = parts(a)
        val pb = parts(b)
        for (i in 0 until maxOf(pa.size, pb.size)) {
            val x = pa.getOrElse(i) { 0 }
            val y = pb.getOrElse(i) { 0 }
            if (x != y) return x.compareTo(y)
        }
        return 0
    }

    private fun parts(v: String): List<Int> =
        v.trim().removePrefix("v").substringBefore('-').substringBefore('+').split('.').map { it.toIntOrNull() ?: 0 }
}

object UpdateSecurity {
    private val OFFICIAL_HOSTS = setOf(
        "github.com",
        "api.github.com",
        "objects.githubusercontent.com",
        "release-assets.githubusercontent.com",
    )

    fun isOfficialUrl(url: String): Boolean {
        val uri = runCatching { java.net.URI(url) }.getOrNull() ?: return false
        return uri.scheme == "https" && uri.host?.lowercase() in OFFICIAL_HOSTS
    }

    /** Extracts the hex SHA-256 for [fileName] from a checksum file ("<hash>  <name>" or just "<hash>"). */
    fun parseChecksum(content: String, fileName: String): String? {
        val lines = content.lines().map { it.trim() }.filter { it.isNotEmpty() }
        val hex = Regex("^[a-fA-F0-9]{64}")
        for (line in lines) {
            val m = hex.find(line) ?: continue
            val rest = line.substring(64).trim().removePrefix("*")
            if (rest.isEmpty() || rest == fileName || rest.endsWith("/$fileName")) return m.value.lowercase()
        }
        return null
    }

    fun sha256Hex(bytes: ByteArray): String =
        java.security.MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
}
