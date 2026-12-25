package com.zenith.launcher.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.runtime.Immutable
import androidx.core.content.FileProvider
import com.zenith.launcher.BuildConfig
import com.zenith.launcher.util.AppUpdateEngine
import com.zenith.launcher.util.AppUpdateRelease
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

@Immutable
sealed interface AppUpdateStatus {
    data object Idle : AppUpdateStatus
    data object Checking : AppUpdateStatus
    data class UpToDate(val checkedAtMillis: Long) : AppUpdateStatus
    data class Available(val release: AppUpdateRelease) : AppUpdateStatus
    data class Downloading(
        val release: AppUpdateRelease,
        val downloadedBytes: Long,
        val totalBytes: Long,
    ) : AppUpdateStatus {
        val progress: Float
            get() = if (totalBytes > 0L) (downloadedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f) else -1f
    }
    data class ReadyToInstall(
        val release: AppUpdateRelease,
        val apkFilePath: String,
    ) : AppUpdateStatus
    data class Failed(
        val message: String,
        val fallbackUrl: String = AppUpdateEngine.GITHUB_RELEASES_URL,
    ) : AppUpdateStatus
}

/**
 * Handles checking Zenith's public update manifest (`update.json`), streaming the APK
 * download with live progress and SHA-256 integrity verification, and handing the verified
 * APK to Android's native Package Installer via FileProvider.
 */
class AppUpdateRepository(
    private val context: Context,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    private val _status = MutableStateFlow<AppUpdateStatus>(AppUpdateStatus.Idle)
    val status: StateFlow<AppUpdateStatus> = _status.asStateFlow()

    private var lastAutoCheckMillis: Long = 0L

    suspend fun checkForUpdates(
        force: Boolean = false,
        manifestUrl: String = AppUpdateEngine.DEFAULT_MANIFEST_URL,
    ): AppUpdateStatus = withContext(ioDispatcher) {
        val now = System.currentTimeMillis()
        if (!force && lastAutoCheckMillis > 0L && (now - lastAutoCheckMillis) < AUTO_CHECK_COOLDOWN_MS) {
            return@withContext _status.value
        }
        if (_status.value is AppUpdateStatus.Downloading) {
            return@withContext _status.value
        }

        _status.value = AppUpdateStatus.Checking
        val result = runCatching {
            val freshManifestUrl = AppUpdateEngine.appendCacheBuster(manifestUrl, now)
            val manifestRelease = runCatching {
                AppUpdateEngine.parseUpdateManifest(fetchText(freshManifestUrl))
            }.getOrNull()
            val githubRelease = runCatching {
                AppUpdateEngine.parseGitHubLatestRelease(fetchText(AppUpdateEngine.GITHUB_LATEST_RELEASE_API))
            }.getOrNull()

            val bestRelease = selectNewestRelease(manifestRelease, githubRelease)
                ?: error("Could not reach update feed")

            lastAutoCheckMillis = System.currentTimeMillis()
            val newer = AppUpdateEngine.isNewerVersion(
                currentVersionCode = BuildConfig.VERSION_CODE,
                currentVersionName = BuildConfig.VERSION_NAME,
                remoteVersionCode = bestRelease.versionCode,
                remoteVersionName = bestRelease.versionName,
            )
            if (newer) {
                AppUpdateStatus.Available(bestRelease)
            } else {
                AppUpdateStatus.UpToDate(lastAutoCheckMillis)
            }
        }.getOrElse { ex ->
            if (force) {
                AppUpdateStatus.Failed(
                    message = "Unable to check for updates (${ex.message ?: "network error"}).",
                    fallbackUrl = AppUpdateEngine.GITHUB_RELEASES_URL,
                )
            } else {
                // Silent background check: don't show error banner when offline
                AppUpdateStatus.Idle
            }
        }
        _status.value = result
        result
    }

    private fun selectNewestRelease(
        manifest: AppUpdateRelease?,
        github: AppUpdateRelease?,
    ): AppUpdateRelease? {
        val usableGithub = github?.takeIf { it.apkUrl.isNotBlank() }
        if (manifest == null) return usableGithub ?: github
        if (usableGithub == null) return manifest
        val semVerCmp = AppUpdateEngine.compareSemVer(usableGithub.versionName, manifest.versionName)
        return if (semVerCmp > 0) usableGithub else manifest
    }

    suspend fun downloadUpdate(release: AppUpdateRelease): AppUpdateStatus = withContext(ioDispatcher) {
        if (release.apkUrl.isBlank()) {
            val fail = AppUpdateStatus.Failed("No direct APK link provided.", release.fallbackWebUrl)
            _status.value = fail
            return@withContext fail
        }

        val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
        // Clean previous cached APKs so cache never grows unbounded
        updatesDir.listFiles()?.forEach { runCatching { it.delete() } }

        val targetFile = File(updatesDir, "ZenithLauncher-v${release.versionName}.apk")
        _status.value = AppUpdateStatus.Downloading(
            release = release,
            downloadedBytes = 0L,
            totalBytes = release.fileSizeBytes,
        )

        val finalStatus = runCatching {
            val conn = openFollowingRedirects(release.apkUrl)
            try {
                val code = conn.responseCode
                if (code !in 200..299) {
                    error("Server returned HTTP $code")
                }
                val contentLength = conn.contentLengthLong.takeIf { it > 0L } ?: release.fileSizeBytes
                val digest = MessageDigest.getInstance("SHA-256")
                val header = ByteArray(4)
                var headerRead = 0
                var totalRead = 0L
                var lastEmit = 0L

                conn.inputStream.use { input ->
                    FileOutputStream(targetFile).use { output ->
                        val buffer = ByteArray(16 * 1024)
                        while (true) {
                            val read = input.read(buffer)
                            if (read <= 0) break
                            if (headerRead < 4) {
                                val take = minOf(4 - headerRead, read)
                                System.arraycopy(buffer, 0, header, headerRead, take)
                                headerRead += take
                            }
                            output.write(buffer, 0, read)
                            digest.update(buffer, 0, read)
                            totalRead += read
                            val now = System.currentTimeMillis()
                            if (now - lastEmit >= 120L) {
                                lastEmit = now
                                _status.value = AppUpdateStatus.Downloading(
                                    release = release,
                                    downloadedBytes = totalRead,
                                    totalBytes = contentLength,
                                )
                            }
                        }
                    }
                }

                if (!AppUpdateEngine.isValidApkMagicHeader(header)) {
                    targetFile.delete()
                    error("Download was not a valid APK package. Use Open in Browser instead.")
                }

                val computedSha = digest.digest().joinToString("") { "%02x".format(it) }
                if (!AppUpdateEngine.matchesExpectedSha256(computedSha, release.sha256)) {
                    targetFile.delete()
                    error("APK checksum verification failed. Please retry or download manually.")
                }

                if (!hasMatchingInstalledSignature(targetFile)) {
                    targetFile.delete()
                    error("Downloaded APK has a different signing certificate than your installed Zenith build. Tap Retry or Open in Browser.")
                }

                AppUpdateStatus.ReadyToInstall(release = release, apkFilePath = targetFile.absolutePath)
            } finally {
                conn.disconnect()
            }
        }.getOrElse { ex ->
            runCatching { targetFile.delete() }
            AppUpdateStatus.Failed(
                message = ex.message ?: "Download failed",
                fallbackUrl = release.fallbackWebUrl,
            )
        }

        _status.value = finalStatus
        finalStatus
    }

    @Suppress("DEPRECATION")
    private fun hasMatchingInstalledSignature(apkFile: File): Boolean = runCatching {
        val pm = context.packageManager
        val installedDigests = readPackageCertDigests(
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                pm.getPackageInfo(context.packageName, android.content.pm.PackageManager.GET_SIGNING_CERTIFICATES)
            } else {
                pm.getPackageInfo(context.packageName, android.content.pm.PackageManager.GET_SIGNATURES)
            }
        )
        val archiveInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            pm.getPackageArchiveInfo(
                apkFile.absolutePath,
                android.content.pm.PackageManager.GET_SIGNING_CERTIFICATES,
            )
        } else {
            pm.getPackageArchiveInfo(
                apkFile.absolutePath,
                android.content.pm.PackageManager.GET_SIGNATURES,
            )
        }
        val archiveDigests = archiveInfo?.let(::readPackageCertDigests).orEmpty()
        AppUpdateEngine.hasMatchingSigningCertificate(installedDigests, archiveDigests)
    }.getOrDefault(true)

    @Suppress("DEPRECATION")
    private fun readPackageCertDigests(info: android.content.pm.PackageInfo): Set<String> {
        val sigs = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val signingInfo = info.signingInfo ?: return emptySet()
            if (signingInfo.hasMultipleSigners()) signingInfo.apkContentsSigners else signingInfo.signingCertificateHistory
        } else {
            info.signatures
        } ?: return emptySet()

        val md = MessageDigest.getInstance("SHA-256")
        return sigs.mapNotNull { sig ->
            runCatching {
                md.digest(sig.toByteArray()).joinToString("") { "%02x".format(it) }
            }.getOrNull()
        }.toSet()
    }

    fun canRequestPackageInstalls(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.packageManager.canRequestPackageInstalls()
        } else {
            true
        }
    }

    fun openInstallUnknownAppsSettings() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val intent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}"),
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            runCatching { context.startActivity(intent) }
        }
    }

    fun launchApkInstaller(apkFilePath: String): Boolean {
        val file = File(apkFilePath)
        if (!file.exists()) return false
        return runCatching {
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file,
            )
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    fun openUrlInBrowser(url: String) {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    fun openPlayStoreListing() {
        val market = Intent(
            Intent.ACTION_VIEW,
            Uri.parse("market://details?id=${context.packageName.removeSuffix(".debug")}"),
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val opened = runCatching {
            context.startActivity(market)
            true
        }.getOrDefault(false)
        if (!opened) {
            openUrlInBrowser(
                "https://play.google.com/store/apps/details?id=${context.packageName.removeSuffix(".debug")}"
            )
        }
    }

    private fun fetchText(urlString: String): String {
        val conn = openFollowingRedirects(urlString)
        return try {
            val code = conn.responseCode
            if (code !in 200..299) error("HTTP $code")
            conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }

    private fun openFollowingRedirects(urlString: String, maxRedirects: Int = 5): HttpURLConnection {
        var currentUrl = urlString
        var redirects = 0
        while (true) {
            val conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                connectTimeout = 10_000
                readTimeout = 20_000
                instanceFollowRedirects = false
                setRequestProperty("User-Agent", "ZenithLauncher/${BuildConfig.VERSION_NAME}")
                setRequestProperty("Accept", "*/*")
            }
            val code = conn.responseCode
            if (code in listOf(301, 302, 303, 307, 308) && redirects < maxRedirects) {
                val location = conn.getHeaderField("Location")
                conn.disconnect()
                if (location.isNullOrBlank()) error("Empty redirect")
                currentUrl = URL(URL(currentUrl), location).toString()
                redirects++
            } else {
                return conn
            }
        }
    }

    companion object {
        private const val AUTO_CHECK_COOLDOWN_MS = 12L * 60L * 60L * 1000L
    }
}
