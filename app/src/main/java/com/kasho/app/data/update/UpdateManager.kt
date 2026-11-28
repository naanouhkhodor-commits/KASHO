package com.kasho.app.data.update

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.kasho.app.BuildConfig
import com.kasho.app.data.settings.SettingsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

sealed interface UpdateCheckResult {
    data class Available(val info: UpdateInfo) : UpdateCheckResult
    data object UpToDate : UpdateCheckResult
    data class Failed(val reason: Reason) : UpdateCheckResult
    enum class Reason { NETWORK, NOT_FOUND, INVALID }
}

class UpdateVerificationException(val reason: Reason) : Exception(reason.name) {
    enum class Reason { CHECKSUM, SIGNATURE, PACKAGE, VERSION, SOURCE }
}

/**
 * In-app updater backed by GitHub Releases of [BuildConfig.UPDATE_REPO].
 *
 * Only the release metadata is requested; no user data is ever sent. The APK is downloaded
 * from GitHub only, then verified before the system installer is opened:
 *  1. SHA-256 matches the checksum published with the release.
 *  2. Package name is this app's package name.
 *  3. versionCode is higher than the installed one.
 *  4. Signing certificate is identical to the installed app's certificate.
 * Installation always goes through the Android package installer, which asks the user.
 */
class UpdateManager(private val context: Context, private val settings: SettingsRepository) {

    val currentVersion: String get() = BuildConfig.VERSION_NAME.substringBefore("-")

    suspend fun check(): UpdateCheckResult = withContext(Dispatchers.IO) {
        try {
            val url = "https://api.github.com/repos/${BuildConfig.UPDATE_REPO}/releases/latest"
            val conn = open(url).apply {
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
            }
            try {
                when (conn.responseCode) {
                    200 -> {
                        val body = conn.inputStream.bufferedReader().use { it.readText() }
                        settings.setLastUpdateCheck(System.currentTimeMillis())
                        val release = runCatching { ReleaseParser.parse(body) }.getOrNull()
                            ?: return@withContext UpdateCheckResult.Failed(UpdateCheckResult.Reason.INVALID)
                        ReleaseParser.toUpdate(release, currentVersion)
                            ?.let { UpdateCheckResult.Available(it) } ?: UpdateCheckResult.UpToDate
                    }
                    404 -> UpdateCheckResult.Failed(UpdateCheckResult.Reason.NOT_FOUND)
                    else -> UpdateCheckResult.Failed(UpdateCheckResult.Reason.NETWORK)
                }
            } finally {
                conn.disconnect()
            }
        } catch (e: IOException) {
            UpdateCheckResult.Failed(UpdateCheckResult.Reason.NETWORK)
        }
    }

    /** Downloads and fully verifies the update. Returns the verified APK file. */
    suspend fun download(info: UpdateInfo, onProgress: (Float) -> Unit): File = withContext(Dispatchers.IO) {
        if (!UpdateSecurity.isOfficialUrl(info.apkUrl) || !UpdateSecurity.isOfficialUrl(info.checksumUrl)) {
            throw UpdateVerificationException(UpdateVerificationException.Reason.SOURCE)
        }
        val dir = File(context.cacheDir, "updates").apply { mkdirs() }
        dir.listFiles()?.forEach { it.delete() }
        val apkName = info.apkUrl.substringAfterLast('/')
        val expected = run {
            val c = open(info.checksumUrl)
            try {
                if (c.responseCode != 200) throw IOException("checksum http ${c.responseCode}")
                ensureOfficial(c)
                UpdateSecurity.parseChecksum(c.inputStream.bufferedReader().use { it.readText() }, apkName)
            } finally {
                c.disconnect()
            }
        } ?: throw UpdateVerificationException(UpdateVerificationException.Reason.CHECKSUM)

        val target = File(dir, "kasho-update.apk")
        val digest = MessageDigest.getInstance("SHA-256")
        val conn = open(info.apkUrl)
        try {
            if (conn.responseCode != 200) throw IOException("apk http ${conn.responseCode}")
            ensureOfficial(conn)
            val total = conn.contentLengthLong.takeIf { it > 0 } ?: info.apkSize
            conn.inputStream.use { input ->
                target.outputStream().use { out ->
                    val buf = ByteArray(64 * 1024)
                    var read: Int
                    var done = 0L
                    while (input.read(buf).also { read = it } != -1) {
                        out.write(buf, 0, read)
                        digest.update(buf, 0, read)
                        done += read
                        if (total > 0) onProgress((done.toFloat() / total).coerceIn(0f, 1f))
                    }
                }
            }
        } finally {
            conn.disconnect()
        }
        val actual = digest.digest().joinToString("") { "%02x".format(it) }
        if (!actual.equals(expected, ignoreCase = true)) {
            target.delete()
            throw UpdateVerificationException(UpdateVerificationException.Reason.CHECKSUM)
        }
        verifyPackage(target)
        target
    }

    @SuppressLint("PackageManagerGetSignatures")
    private fun verifyPackage(apk: File) {
        val pm = context.packageManager
        val flags = if (Build.VERSION.SDK_INT >= 28) PackageManager.GET_SIGNING_CERTIFICATES else @Suppress("DEPRECATION") PackageManager.GET_SIGNATURES
        val archive: PackageInfo = pm.getPackageArchiveInfo(apk.absolutePath, flags)
            ?: fail(apk, UpdateVerificationException.Reason.PACKAGE)
        if (archive.packageName != context.packageName) fail(apk, UpdateVerificationException.Reason.PACKAGE)
        val installed = pm.getPackageInfo(context.packageName, flags)
        if (versionCode(archive) <= versionCode(installed)) fail(apk, UpdateVerificationException.Reason.VERSION)
        val a = certDigests(archive)
        val b = certDigests(installed)
        if (a.isEmpty() || a != b) fail(apk, UpdateVerificationException.Reason.SIGNATURE)
    }

    private fun fail(apk: File, r: UpdateVerificationException.Reason): Nothing {
        apk.delete()
        throw UpdateVerificationException(r)
    }

    @Suppress("DEPRECATION")
    private fun versionCode(p: PackageInfo): Long = if (Build.VERSION.SDK_INT >= 28) p.longVersionCode else p.versionCode.toLong()

    @Suppress("DEPRECATION")
    private fun certDigests(p: PackageInfo): Set<String> {
        val sigs = if (Build.VERSION.SDK_INT >= 28) {
            val info = p.signingInfo ?: return emptySet()
            if (info.hasMultipleSigners()) info.apkContentsSigners else info.signingCertificateHistory
        } else {
            p.signatures
        } ?: return emptySet()
        return sigs.map { UpdateSecurity.sha256Hex(it.toByteArray()) }.toSet()
    }

    fun canInstall(): Boolean = context.packageManager.canRequestPackageInstalls()

    fun installPermissionIntent(): Intent =
        Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    /** Opens the system installer; the user confirms the update there. */
    fun installIntent(apk: File): Intent {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", apk)
        return Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    private fun open(url: String): HttpURLConnection =
        (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15_000
            readTimeout = 30_000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", "KASHO-Android/${BuildConfig.VERSION_NAME}")
        }

    private fun ensureOfficial(conn: HttpURLConnection) {
        if (!UpdateSecurity.isOfficialUrl(conn.url.toString())) {
            throw UpdateVerificationException(UpdateVerificationException.Reason.SOURCE)
        }
    }
}
