package com.zenith.launcher.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppUpdateEngineTest {

    @Test
    fun `parses valid update manifest json with changelog and sha256`() {
        val json = """
            {
              "versionCode": 20,
              "versionName": "2.8.0",
              "releaseTitle": "Zenith Launcher v2.8.0",
              "publishedAt": "2026-12-26T00:00:00Z",
              "apkUrl": "https://github.com/chanamolu9/zenith-launcher/releases/download/v2.8.0/ZenithLauncher-v2.8.0.apk",
              "fallbackWebUrl": "https://github.com/chanamolu9/zenith-launcher/releases/tag/v2.8.0",
              "sha256": "ABCDEF0123456789",
              "fileSizeBytes": 16777216,
              "changelog": [
                "Collaborator OTA release support",
                "Faster icon caching"
              ]
            }
        """.trimIndent()

        val release = AppUpdateEngine.parseUpdateManifest(json)
        assertNotNull(release)
        assertEquals(20, release!!.versionCode)
        assertEquals("2.8.0", release.versionName)
        assertEquals("ABCDEF0123456789", release.sha256)
        assertEquals(16777216L, release.fileSizeBytes)
        assertEquals(listOf("Collaborator OTA release support", "Faster icon caching"), release.changelog)
        assertTrue(release.apkUrl.endsWith(".apk"))
    }

    @Test
    fun `rejects malformed or incomplete update manifest json`() {
        assertNull(AppUpdateEngine.parseUpdateManifest("not json"))
        assertNull(AppUpdateEngine.parseUpdateManifest("""{"versionName":"2.8.0"}"""))
        assertNull(AppUpdateEngine.parseUpdateManifest("""{"versionCode":20}"""))
    }

    @Test
    fun `parses GitHub Releases latest payload with apk asset and markdown bullets`() {
        val ghJson = """
            {
              "tag_name": "v2.9.0",
              "name": "Zenith Launcher v2.9.0",
              "html_url": "https://github.com/chanamolu9/zenith-launcher/releases/tag/v2.9.0",
              "published_at": "2026-12-27T12:34:56Z",
              "body": "## What's New\n- **New**: Custom glass themes\n* Fixed minor glitch",
              "assets": [
                {
                  "name": "checksums.txt",
                  "size": 128,
                  "browser_download_url": "https://example.com/checksums.txt"
                },
                {
                  "name": "ZenithLauncher-v2.9.0.apk",
                  "size": 15200000,
                  "browser_download_url": "https://github.com/chanamolu9/zenith-launcher/releases/download/v2.9.0/ZenithLauncher-v2.9.0.apk"
                }
              ]
            }
        """.trimIndent()

        val release = AppUpdateEngine.parseGitHubLatestRelease(ghJson)
        assertNotNull(release)
        assertEquals("2.9.0", release!!.versionName)
        assertEquals("2026-12-27", release.publishedAt)
        assertEquals(15200000L, release.fileSizeBytes)
        assertTrue(release.apkUrl.endsWith("ZenithLauncher-v2.9.0.apk"))
        assertEquals(listOf("New: Custom glass themes", "Fixed minor glitch"), release.changelog)
    }

    @Test
    fun `compares versionCode and SemVer accurately including multi-digit segments`() {
        assertTrue(AppUpdateEngine.compareSemVer("2.10.0", "2.9.0") > 0)
        assertTrue(AppUpdateEngine.compareSemVer("v2.7.1", "2.7.0") > 0)
        assertEquals(0, AppUpdateEngine.compareSemVer("v2.7.0", "2.7.0"))
        assertTrue(AppUpdateEngine.compareSemVer("2.6.9", "2.7.0") < 0)

        // versionCode takes precedence when both > 0
        assertTrue(AppUpdateEngine.isNewerVersion(19, "2.7.0", 20, "2.7.0"))
        assertFalse(AppUpdateEngine.isNewerVersion(19, "2.7.0", 19, "2.7.0"))
        assertFalse(AppUpdateEngine.isNewerVersion(19, "2.7.0", 18, "2.8.0"))

        // GitHub Releases fallback uses versionCode = 0 -> SemVer comparison
        assertTrue(AppUpdateEngine.isNewerVersion(19, "2.7.0", 0, "2.8.0"))
        assertFalse(AppUpdateEngine.isNewerVersion(19, "2.7.0", 0, "2.7.0"))
    }

    @Test
    fun `validates APK ZIP magic bytes and SHA-256 digest matching`() {
        val validZip = byteArrayOf(0x50, 0x4B, 0x03, 0x04)
        val htmlPage = "<htm".toByteArray(Charsets.US_ASCII)
        assertTrue(AppUpdateEngine.isValidApkMagicHeader(validZip))
        assertFalse(AppUpdateEngine.isValidApkMagicHeader(htmlPage))
        assertFalse(AppUpdateEngine.isValidApkMagicHeader(byteArrayOf(0x50, 0x4B)))

        assertTrue(AppUpdateEngine.matchesExpectedSha256("aabbcc", "AABBCC"))
        assertFalse(AppUpdateEngine.matchesExpectedSha256("aabbcc", "112233"))
        // Blank expected sha256 (e.g. GitHub Release without manifest) passes
        assertTrue(AppUpdateEngine.matchesExpectedSha256("aabbcc", ""))
    }

    @Test
    fun `formats byte sizes cleanly`() {
        assertEquals("0 B", AppUpdateEngine.formatBytes(0))
        assertEquals("512 B", AppUpdateEngine.formatBytes(512))
        assertEquals("4 KB", AppUpdateEngine.formatBytes(4096))
        assertEquals("16.0 MB", AppUpdateEngine.formatBytes(16L * 1024L * 1024L))
    }

    @Test
    fun `appends cache-buster cleanly and compares signing certificate digests`() {
        assertEquals(
            "https://example.com/update.json?t=12345",
            AppUpdateEngine.appendCacheBuster("https://example.com/update.json", 12345L),
        )
        assertEquals(
            "https://example.com/update.json?v=1&t=12345",
            AppUpdateEngine.appendCacheBuster("https://example.com/update.json?v=1", 12345L),
        )

        assertTrue(
            AppUpdateEngine.hasMatchingSigningCertificate(
                installedDigests = setOf("D967FF46"),
                archiveDigests = setOf("d967ff46"),
            )
        )
        assertFalse(
            AppUpdateEngine.hasMatchingSigningCertificate(
                installedDigests = setOf("d967ff46"),
                archiveDigests = setOf("b6e876a0"),
            )
        )
        // Graceful fallback if either side couldn't be queried
        assertTrue(AppUpdateEngine.hasMatchingSigningCertificate(emptySet(), setOf("b6e876a0")))
    }

    @Test
    fun `selectBestRelease falls back to GitHub release when manifest apkUrl is blank or older`() {
        val manifestMissingUrl = AppUpdateRelease(
            versionCode = 28,
            versionName = "2.10.4",
            releaseTitle = "Zenith 2.10.4",
            publishedAt = "",
            apkUrl = "",
            fallbackWebUrl = "https://github.com/chanamolu9/zenith-launcher/releases/tag/v2.10.4",
            releaseNotesUrl = "",
            sha256 = "",
            fileSizeBytes = 0L,
            changelog = emptyList(),
        )
        val ghValid = manifestMissingUrl.copy(
            versionCode = 0,
            apkUrl = "https://github.com/chanamolu9/zenith-launcher/releases/download/v2.10.4/ZenithLauncher-v2.10.4.apk",
        )
        assertEquals(ghValid, AppUpdateEngine.selectBestRelease(manifestMissingUrl, ghValid))

        val manifestValidOlder = manifestMissingUrl.copy(
            versionCode = 27,
            versionName = "2.10.3",
            apkUrl = "https://example.com/v2.10.3.apk",
            sha256 = "abc123",
        )
        assertEquals(ghValid, AppUpdateEngine.selectBestRelease(manifestValidOlder, ghValid))

        val manifestValidSame = manifestMissingUrl.copy(
            apkUrl = "https://example.com/v2.10.4.apk",
            sha256 = "eeb04c5c",
        )
        assertEquals(manifestValidSame, AppUpdateEngine.selectBestRelease(manifestValidSame, ghValid))
    }

    @Test
    fun `parses live v2_10_4 manifest format and detects upgrade from v2_9_2`() {
        val liveJson = """
            {
              "versionCode": 28,
              "versionName": "2.10.4",
              "apkUrl": "https://github.com/chanamolu9/zenith-launcher/releases/download/v2.10.4/ZenithLauncher-v2.10.4.apk",
              "fallbackWebUrl": "https://github.com/chanamolu9/zenith-launcher/releases/tag/v2.10.4",
              "sha256": "eeb04c5c3cc4bebf1c16758cb9413f802c441dfc8fd03380040d69cc43b942f7",
              "fileSizeBytes": 18329452,
              "publishedAt": "2026-12-25T13:59:05Z",
              "changelog": [
                "v2.10.4: Native 120Hz VSync lock, zero-judder sky cadence & eye-comfortable screen transitions"
              ]
            }
        """.trimIndent()
        val release = AppUpdateEngine.parseUpdateManifest(liveJson)
        assertNotNull(release)
        assertEquals(28, release!!.versionCode)
        assertEquals("2.10.4", release.versionName)
        assertTrue(AppUpdateEngine.isNewerVersion(22, "2.9.2", release.versionCode, release.versionName))
        assertFalse(AppUpdateEngine.isNewerVersion(28, "2.10.4", release.versionCode, release.versionName))
    }
}
