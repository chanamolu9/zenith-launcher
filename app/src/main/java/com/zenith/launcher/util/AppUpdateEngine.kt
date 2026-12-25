package com.zenith.launcher.util

import androidx.compose.runtime.Immutable
import java.util.Locale

@Immutable
data class AppUpdateRelease(
    val versionCode: Int,
    val versionName: String,
    val releaseTitle: String,
    val publishedAt: String,
    val apkUrl: String,
    val fallbackWebUrl: String,
    val releaseNotesUrl: String,
    val sha256: String,
    val fileSizeBytes: Long,
    val changelog: List<String>,
)

/**
 * Pure-Kotlin OTA update manifest parser, SemVer comparator, and APK integrity verifier.
 * Runs identically on Android and JVM unit tests with zero external dependencies.
 */
object AppUpdateEngine {

    const val DEFAULT_MANIFEST_URL =
        "https://raw.githubusercontent.com/chanamolu9/zenith-launcher/main/update.json"
    const val GITHUB_LATEST_RELEASE_API =
        "https://api.github.com/repos/chanamolu9/zenith-launcher/releases/latest"
    const val GITHUB_RELEASES_URL =
        "https://github.com/chanamolu9/zenith-launcher/releases"

    fun isNewerVersion(
        currentVersionCode: Int,
        currentVersionName: String,
        remoteVersionCode: Int,
        remoteVersionName: String,
    ): Boolean {
        if (remoteVersionCode > 0 && currentVersionCode > 0) {
            if (remoteVersionCode > currentVersionCode) return true
            if (remoteVersionCode < currentVersionCode) return false
        }
        return compareSemVer(remoteVersionName, currentVersionName) > 0
    }

    fun compareSemVer(a: String, b: String): Int {
        val partsA = normalizeSemVer(a)
        val partsB = normalizeSemVer(b)
        val maxLen = maxOf(partsA.size, partsB.size)
        for (i in 0 until maxLen) {
            val va = partsA.getOrElse(i) { 0 }
            val vb = partsB.getOrElse(i) { 0 }
            if (va != vb) return va.compareTo(vb)
        }
        return 0
    }

    private fun normalizeSemVer(version: String): List<Int> {
        val cleaned = version.trim().removePrefix("v").removePrefix("V").substringBefore('-')
        if (cleaned.isEmpty()) return emptyList()
        return cleaned.split('.').map { token ->
            token.takeWhile { it.isDigit() }.toIntOrNull() ?: 0
        }
    }

    /** Verifies ZIP/APK magic bytes (`PK\x03\x04`) to reject HTML redirect/error pages. */
    fun isValidApkMagicHeader(header: ByteArray): Boolean {
        if (header.size < 4) return false
        return header[0] == 0x50.toByte() &&
            header[1] == 0x4B.toByte() &&
            header[2] == 0x03.toByte() &&
            header[3] == 0x04.toByte()
    }

    fun matchesExpectedSha256(actualHex: String, expectedHex: String): Boolean {
        val expected = expectedHex.trim()
        if (expected.isEmpty()) return true
        return actualHex.trim().equals(expected, ignoreCase = true)
    }

    /**
     * Picks the best release between `update.json` and GitHub Releases API,
     * preferring whichever has a usable direct `.apk` URL and the newest SemVer.
     */
    fun selectBestRelease(
        manifest: AppUpdateRelease?,
        github: AppUpdateRelease?,
    ): AppUpdateRelease? {
        val usableManifest = manifest?.takeIf { it.apkUrl.isNotBlank() }
        val usableGithub = github?.takeIf { it.apkUrl.isNotBlank() }
        if (usableManifest == null && usableGithub == null) return manifest ?: github
        if (usableManifest == null) return usableGithub
        if (usableGithub == null) return usableManifest
        val semVerCmp = compareSemVer(usableGithub.versionName, usableManifest.versionName)
        return if (semVerCmp > 0) usableGithub else usableManifest
    }

    /** Appends a cache-busting timestamp query parameter to bypass raw CDN caches. */
    fun appendCacheBuster(url: String, timestampMillis: Long): String {
        val trimmed = url.trim()
        if (trimmed.isEmpty()) return trimmed
        val sep = if (trimmed.contains('?')) '&' else '?'
        return "$trimmed${sep}t=$timestampMillis"
    }

    /**
     * Checks whether the downloaded APK shares at least one signing certificate digest with
     * the currently installed package. Returns true when either set is empty (unable to read).
     */
    fun hasMatchingSigningCertificate(
        installedDigests: Set<String>,
        archiveDigests: Set<String>,
    ): Boolean {
        if (installedDigests.isEmpty() || archiveDigests.isEmpty()) return true
        val normalizedInstalled = installedDigests.map { it.lowercase(Locale.US) }.toSet()
        return archiveDigests.any { it.lowercase(Locale.US) in normalizedInstalled }
    }

    fun formatBytes(bytes: Long): String {
        if (bytes <= 0L) return "0 B"
        val kb = bytes / 1024.0
        val mb = kb / 1024.0
        return when {
            mb >= 1.0 -> String.format(Locale.US, "%.1f MB", mb)
            kb >= 1.0 -> String.format(Locale.US, "%.0f KB", kb)
            else -> "$bytes B"
        }
    }

    /**
     * Parses a GitHub Releases API `/releases/latest` JSON payload so any contributor who
     * publishes a tagged GitHub Release with an attached `.apk` triggers OTA updates even
     * if `update.json` wasn't manually edited.
     */
    fun parseGitHubLatestRelease(json: String): AppUpdateRelease? {
        val root = runCatching { MiniJsonReader(json).parseObject() }.getOrNull() ?: return null
        val tagName = (root["tag_name"] as? String)?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        val versionName = tagName.removePrefix("v").removePrefix("V")
        val htmlUrl = (root["html_url"] as? String)?.trim()?.takeIf { it.isNotEmpty() }
            ?: GITHUB_RELEASES_URL
        val title = (root["name"] as? String)?.trim()?.takeIf { it.isNotEmpty() }
            ?: "Zenith Launcher v$versionName"
        val publishedAt = (root["published_at"] as? String)?.trim()?.take(10).orEmpty()
        val body = (root["body"] as? String).orEmpty()
        val changelog = body.lineSequence()
            .map { it.trim() }
            .filter { it.startsWith("- ") || it.startsWith("* ") }
            .map { it.removePrefix("- ").removePrefix("* ").replace("**", "").trim() }
            .filter { it.isNotEmpty() }
            .take(6)
            .toList()

        val assets = (root["assets"] as? List<*>)?.filterIsInstance<Map<*, *>>().orEmpty()
        val apkAsset = assets.firstOrNull { asset ->
            val name = (asset["name"] as? String)?.lowercase(Locale.US).orEmpty()
            name.endsWith(".apk")
        }
        val apkUrl = (apkAsset?.get("browser_download_url") as? String)?.trim().orEmpty()
        val apkSize = (apkAsset?.get("size") as? Number)?.toLong()?.coerceAtLeast(0L) ?: 0L

        return AppUpdateRelease(
            versionCode = 0, // SemVer comparison used when falling back to GitHub Releases API
            versionName = versionName,
            releaseTitle = title,
            publishedAt = publishedAt,
            apkUrl = apkUrl,
            fallbackWebUrl = htmlUrl,
            releaseNotesUrl = htmlUrl,
            sha256 = "",
            fileSizeBytes = apkSize,
            changelog = changelog,
        )
    }

    fun parseUpdateManifest(json: String): AppUpdateRelease? {
        val root = runCatching { MiniJsonReader(json).parseObject() }.getOrNull() ?: return null
        val versionCode = (root["versionCode"] as? Number)?.toInt() ?: return null
        val versionName = (root["versionName"] as? String)?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        val apkUrl = (root["apkUrl"] as? String)?.trim().orEmpty()
        val fallbackWebUrl = (root["fallbackWebUrl"] as? String)?.trim()?.takeIf { it.isNotEmpty() }
            ?: apkUrl.ifEmpty { GITHUB_RELEASES_URL }
        val releaseNotesUrl = (root["releaseNotesUrl"] as? String)?.trim()?.takeIf { it.isNotEmpty() }
            ?: GITHUB_RELEASES_URL
        val releaseTitle = (root["releaseTitle"] as? String)?.trim()?.takeIf { it.isNotEmpty() }
            ?: "Zenith Launcher v$versionName"
        val publishedAt = (root["publishedAt"] as? String)?.trim().orEmpty()
        val sha256 = (root["sha256"] as? String)?.trim().orEmpty()
        val fileSizeBytes = (root["fileSizeBytes"] as? Number)?.toLong()?.coerceAtLeast(0L) ?: 0L
        val changelog = (root["changelog"] as? List<*>)
            ?.filterIsInstance<String>()
            ?.map { it.trim() }
            ?.filter { it.isNotEmpty() }
            .orEmpty()

        return AppUpdateRelease(
            versionCode = versionCode,
            versionName = versionName,
            releaseTitle = releaseTitle,
            publishedAt = publishedAt,
            apkUrl = apkUrl,
            fallbackWebUrl = fallbackWebUrl,
            releaseNotesUrl = releaseNotesUrl,
            sha256 = sha256,
            fileSizeBytes = fileSizeBytes,
            changelog = changelog,
        )
    }

    private class MiniJsonReader(private val src: String) {
        private var pos = 0

        fun parseObject(): Map<String, Any?> {
            skipWs()
            expect('{')
            val map = linkedMapOf<String, Any?>()
            skipWs()
            if (peek() == '}') {
                pos++
                return map
            }
            while (true) {
                skipWs()
                val key = parseString()
                skipWs()
                expect(':')
                map[key] = parseValue()
                skipWs()
                when (peek()) {
                    ',' -> pos++
                    '}' -> {
                        pos++
                        return map
                    }
                    else -> error("Expected ',' or '}' at $pos")
                }
            }
        }

        private fun parseArray(): List<Any?> {
            expect('[')
            val list = mutableListOf<Any?>()
            skipWs()
            if (peek() == ']') {
                pos++
                return list
            }
            while (true) {
                list += parseValue()
                skipWs()
                when (peek()) {
                    ',' -> pos++
                    ']' -> {
                        pos++
                        return list
                    }
                    else -> error("Expected ',' or ']' at $pos")
                }
            }
        }

        private fun parseValue(): Any? {
            skipWs()
            return when (peek()) {
                '{' -> parseObject()
                '[' -> parseArray()
                '"' -> parseString()
                't' -> {
                    expectLiteral("true")
                    true
                }
                'f' -> {
                    expectLiteral("false")
                    false
                }
                'n' -> {
                    expectLiteral("null")
                    null
                }
                else -> parseNumber()
            }
        }

        private fun parseString(): String {
            expect('"')
            val sb = StringBuilder()
            while (pos < src.length) {
                val ch = src[pos++]
                when (ch) {
                    '"' -> return sb.toString()
                    '\\' -> {
                        if (pos >= src.length) error("Unterminated escape")
                        when (val esc = src[pos++]) {
                            '"' -> sb.append('"')
                            '\\' -> sb.append('\\')
                            '/' -> sb.append('/')
                            'n' -> sb.append('\n')
                            'r' -> sb.append('\r')
                            't' -> sb.append('\t')
                            'u' -> {
                                val hex = src.substring(pos, pos + 4)
                                sb.append(hex.toInt(16).toChar())
                                pos += 4
                            }
                            else -> sb.append(esc)
                        }
                    }
                    else -> sb.append(ch)
                }
            }
            error("Unterminated string")
        }

        private fun parseNumber(): Number {
            val start = pos
            if (pos < src.length && src[pos] == '-') pos++
            while (pos < src.length && (src[pos].isDigit() || src[pos] in ".eE+-")) pos++
            val token = src.substring(start, pos)
            return if (token.contains('.') || token.contains('e', true)) {
                token.toDouble()
            } else {
                token.toLong()
            }
        }

        private fun expect(ch: Char) {
            if (pos >= src.length || src[pos] != ch) error("Expected '$ch' at $pos")
            pos++
        }

        private fun expectLiteral(lit: String) {
            if (!src.startsWith(lit, pos)) error("Expected $lit at $pos")
            pos += lit.length
        }

        private fun peek(): Char = if (pos < src.length) src[pos] else '\u0000'

        private fun skipWs() {
            while (pos < src.length && src[pos].isWhitespace()) pos++
        }
    }
}
