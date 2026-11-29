package com.kasho.app.data

import com.kasho.app.data.update.GitHubAsset
import com.kasho.app.data.update.GitHubRelease
import com.kasho.app.data.update.ReleaseParser
import com.kasho.app.data.update.UpdateSecurity
import com.kasho.app.data.update.Version
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateLogicTest {
    private val base = "https://github.com/naanouhkhodor-commits/kasho/releases/download/v1.2.0"

    private fun release(tag: String, withSum: Boolean = true, apkUrl: String = "$base/KASHO-1.2.0.apk") = GitHubRelease(
        tagName = tag,
        body = "- New reports\n- Fixes",
        assets = listOfNotNull(
            GitHubAsset("KASHO-1.2.0.apk", apkUrl, 1000),
            if (withSum) GitHubAsset("KASHO-1.2.0.apk.sha256", "$base/KASHO-1.2.0.apk.sha256", 90) else null,
        ),
    )

    @Test fun comparesSemanticVersions() {
        assertTrue(Version.compare("1.2.0", "1.1.9") > 0)
        assertTrue(Version.compare("1.10.0", "1.9.0") > 0)
        assertEquals(0, Version.compare("v1.0.0", "1.0.0-debug"))
        assertTrue(Version.compare("2.0", "1.99.99") > 0)
        assertTrue(Version.compare("1.0.0", "1.0.1") < 0)
    }

    @Test fun newerReleaseWithChecksumIsOffered() {
        val info = ReleaseParser.toUpdate(release("v1.2.0"), "1.1.0")
        assertNotNull(info)
        assertEquals("1.2.0", info!!.version)
        assertTrue(info.changelog.contains("New reports"))
    }

    @Test fun playBundleNextToTheApkIsNeverPickedForInAppUpdates() {
        // 1.4.0+ releases also carry the Google Play .aab: the updater must take the APK and its own checksum.
        val r = GitHubRelease(
            tagName = "v1.4.0",
            body = "notes",
            assets = listOf(
                GitHubAsset("KASHO-1.4.0-play.aab", "$base/KASHO-1.4.0-play.aab", 3000),
                GitHubAsset("KASHO-1.4.0-play.aab.sha256", "$base/KASHO-1.4.0-play.aab.sha256", 90),
                GitHubAsset("KASHO-1.4.0.apk", "$base/KASHO-1.4.0.apk", 2000),
                GitHubAsset("KASHO-1.4.0.apk.sha256", "$base/KASHO-1.4.0.apk.sha256", 90),
            ),
        )
        val info = ReleaseParser.toUpdate(r, "1.3.0")!!
        assertEquals("$base/KASHO-1.4.0.apk", info.apkUrl)
        assertEquals("$base/KASHO-1.4.0.apk.sha256", info.checksumUrl)
    }

    @Test fun sameOrOlderReleaseIsIgnored() {
        assertNull(ReleaseParser.toUpdate(release("v1.2.0"), "1.2.0"))
        assertNull(ReleaseParser.toUpdate(release("v1.2.0"), "1.3.0"))
    }

    @Test fun releaseWithoutChecksumIsRefused() {
        assertNull(ReleaseParser.toUpdate(release("v1.2.0", withSum = false), "1.0.0"))
    }

    @Test fun nonOfficialDownloadIsRefused() {
        assertNull(ReleaseParser.toUpdate(release("v1.2.0", apkUrl = "https://evil.example.com/KASHO.apk"), "1.0.0"))
        assertNull(ReleaseParser.toUpdate(release("v1.2.0", apkUrl = "http://github.com/x.apk"), "1.0.0"))
        assertTrue(UpdateSecurity.isOfficialUrl("https://objects.githubusercontent.com/abc"))
        assertFalse(UpdateSecurity.isOfficialUrl("https://github.com.evil.io/abc"))
    }

    @Test fun prereleasesAndDraftsAreIgnored() {
        assertNull(ReleaseParser.toUpdate(release("v9.0.0").copy(prerelease = true), "1.0.0"))
        assertNull(ReleaseParser.toUpdate(release("v9.0.0").copy(draft = true), "1.0.0"))
    }

    @Test fun parsesGitHubJson() {
        val json = """{"tag_name":"v1.3.0","name":"KASHO 1.3.0","body":"Notes","html_url":"https://github.com/x","draft":false,
            "prerelease":false,"assets":[{"name":"KASHO-1.3.0.apk","browser_download_url":"https://github.com/a/KASHO-1.3.0.apk","size":5,"extra":1}]}"""
        val r = ReleaseParser.parse(json)
        assertEquals("v1.3.0", r.tagName)
        assertEquals(1, r.assets.size)
    }

    @Test fun parsesChecksumFiles() {
        val h = "a".repeat(64)
        assertEquals(h, UpdateSecurity.parseChecksum("$h  KASHO-1.2.0.apk\n", "KASHO-1.2.0.apk"))
        assertEquals(h, UpdateSecurity.parseChecksum("$h *KASHO-1.2.0.apk", "KASHO-1.2.0.apk"))
        assertEquals(h, UpdateSecurity.parseChecksum(h.uppercase(), "KASHO-1.2.0.apk"))
        assertNull(UpdateSecurity.parseChecksum("$h  other.apk", "KASHO-1.2.0.apk"))
        assertNull(UpdateSecurity.parseChecksum("not a hash", "KASHO-1.2.0.apk"))
    }

    @Test fun sha256IsCorrect() {
        assertEquals(
            "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad",
            UpdateSecurity.sha256Hex("abc".toByteArray()),
        )
    }
}
