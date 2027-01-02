package com.hallofechoes.game.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.core.content.FileProvider
import com.hallofechoes.game.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

/**
 * Metadata for a published GitHub Release containing an installable Android APK.
 *
 * @property tagName Raw GitHub tag (e.g. `v3.2.3`).
 * @property versionName Normalized semantic version string without leading `v`.
 * @property downloadUrl Direct HTTPS URL to the `.apk` release asset.
 * @property htmlUrl Web URL of the release page for manual fallback.
 * @property notes Short plain-text summary extracted from release notes.
 * @property assetName Filename of the APK asset.
 * @property assetSizeBytes Reported asset size in bytes, or `-1` when unknown.
 */
data class ReleaseInfo(
    val tagName: String,
    val versionName: String,
    val downloadUrl: String,
    val htmlUrl: String,
    val notes: String,
    val assetName: String,
    val assetSizeBytes: Long
)

/**
 * UI-facing state machine for GitHub Releases update checks and APK downloads.
 */
sealed interface UpdateStatus {
    data object Idle : UpdateStatus
    data object Checking : UpdateStatus
    data class UpToDate(val currentVersion: String, val latestVersion: String) : UpdateStatus
    data class UpdateAvailable(val release: ReleaseInfo) : UpdateStatus
    data class Downloading(val release: ReleaseInfo, val progressPercent: Int) : UpdateStatus
    data class ReadyToInstall(
        val release: ReleaseInfo,
        val apkPath: String,
        val needsPermissionPrompt: Boolean = false
    ) : UpdateStatus
    data class Error(
        val message: String,
        val releasesPageUrl: String = AppUpdater.RELEASES_PAGE_URL
    ) : UpdateStatus
}

/**
 * Result of attempting to hand off a downloaded APK to the Android system installer.
 */
enum class InstallLaunchResult {
    INSTALLER_LAUNCHED,
    NEEDS_UNKNOWN_SOURCES_PERMISSION,
    FAILED
}

/**
 * Lightweight, zero-dependency in-app updater backed by the public GitHub Releases API.
 *
 * Gameplay and local saves remain 100% offline; network calls are strictly scoped to
 * checking the latest release tag and streaming the signed APK when requested by the user.
 */
object AppUpdater {
    const val REPO_OWNER = "distantvision85-svg"
    const val REPO_NAME = "Hall-of-Echoes"
    const val LATEST_RELEASE_API_URL =
        "https://api.github.com/repos/$REPO_OWNER/$REPO_NAME/releases/latest"
    const val RELEASES_PAGE_URL =
        "https://github.com/$REPO_OWNER/$REPO_NAME/releases"

    private const val CONNECT_TIMEOUT_MS = 8_000
    private const val READ_TIMEOUT_MS = 15_000
    private const val DOWNLOAD_READ_TIMEOUT_MS = 30_000

    private val json = Json { ignoreUnknownKeys = true }

    /**
     * Normalizes a version tag by stripping any leading `v`/`V` prefix and any `-debug` or
     * pre-release suffix so installed `3.2.3-debug` compares cleanly against `v3.2.3`.
     */
    fun normalizeVersion(raw: String): String =
        raw.trim()
            .removePrefix("v")
            .removePrefix("V")
            .substringBefore('-')
            .trim()

    /**
     * Compares two semantic version strings (`major.minor.patch`).
     *
     * @return Negative if [a] < [b], `0` if equal, positive if [a] > [b].
     */
    fun compareVersions(a: String, b: String): Int {
        val partsA = normalizeVersion(a).split('.').map { it.toIntOrNull() ?: 0 }
        val partsB = normalizeVersion(b).split('.').map { it.toIntOrNull() ?: 0 }
        val maxLen = maxOf(partsA.size, partsB.size, 3)
        for (i in 0 until maxLen) {
            val va = partsA.getOrElse(i) { 0 }
            val vb = partsB.getOrElse(i) { 0 }
            if (va != vb) return va.compareTo(vb)
        }
        return 0
    }

    /**
     * Parses a GitHub `/releases/latest` JSON payload and compares its version against
     * [currentVersion]. Pure function so it can be verified directly in JVM unit tests.
     */
    fun parseLatestReleaseJson(rawJson: String, currentVersion: String): UpdateStatus {
        return runCatching {
            val root = json.parseToJsonElement(rawJson).jsonObject
            val tagName = root["tag_name"]?.jsonPrimitive?.content?.trim().orEmpty()
            if (tagName.isEmpty()) {
                return UpdateStatus.Error("Release tag missing from GitHub response.")
            }
            val latestVersion = normalizeVersion(tagName)
            val htmlUrl = root["html_url"]?.jsonPrimitive?.content?.trim()
                ?.takeIf { it.startsWith("https://") }
                ?: RELEASES_PAGE_URL
            val notes = root["body"]?.jsonPrimitive?.content?.trim().orEmpty()

            if (compareVersions(latestVersion, currentVersion) <= 0) {
                return UpdateStatus.UpToDate(
                    currentVersion = normalizeVersion(currentVersion),
                    latestVersion = latestVersion
                )
            }

            val assets = root["assets"]?.jsonArray.orEmpty()
            val apkAsset = assets.firstOrNull { elem ->
                val obj = elem.jsonObject
                val name = obj["name"]?.jsonPrimitive?.content.orEmpty()
                name.endsWith(".apk", ignoreCase = true)
            }?.jsonObject

            val downloadUrl = apkAsset?.get("browser_download_url")?.jsonPrimitive?.content?.trim().orEmpty()
            val assetName = apkAsset?.get("name")?.jsonPrimitive?.content?.trim()
                ?: "Hall-of-Echoes-$tagName-android.apk"
            val assetSize = apkAsset?.get("size")?.jsonPrimitive?.longOrNull ?: -1L

            if (downloadUrl.isEmpty()) {
                return UpdateStatus.Error(
                    message = "Version $tagName is live, but no APK asset is attached yet.",
                    releasesPageUrl = htmlUrl
                )
            }

            UpdateStatus.UpdateAvailable(
                ReleaseInfo(
                    tagName = tagName,
                    versionName = latestVersion,
                    downloadUrl = downloadUrl,
                    htmlUrl = htmlUrl,
                    notes = notes,
                    assetName = assetName,
                    assetSizeBytes = assetSize
                )
            )
        }.getOrElse { err ->
            UpdateStatus.Error("Could not parse release info: ${err.message ?: "invalid JSON"}")
        }
    }

    /**
     * Queries GitHub Releases on [Dispatchers.IO] for the newest version of Hall of Echoes.
     */
    suspend fun checkForUpdate(currentVersion: String = BuildConfig.VERSION_NAME): UpdateStatus =
        withContext(Dispatchers.IO) {
            var conn: HttpURLConnection? = null
            try {
                conn = (URL(LATEST_RELEASE_API_URL).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = CONNECT_TIMEOUT_MS
                    readTimeout = READ_TIMEOUT_MS
                    instanceFollowRedirects = true
                    setRequestProperty("Accept", "application/vnd.github+json")
                    setRequestProperty("User-Agent", "HallOfEchoes-Android/$currentVersion")
                }
                val code = conn.responseCode
                if (code !in 200..299) {
                    return@withContext UpdateStatus.Error(
                        message = if (code == 403 || code == 429) {
                            "GitHub rate limit reached. Try again shortly or open Releases."
                        } else {
                            "Update check failed (HTTP $code)."
                        }
                    )
                }
                val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                parseLatestReleaseJson(body, currentVersion)
            } catch (_: Exception) {
                UpdateStatus.Error("Offline or unable to reach GitHub Releases.")
            } finally {
                conn?.disconnect()
            }
        }

    /**
     * Downloads the release APK into private app cache (`cacheDir/updates/`) with atomic
     * rename and throttled progress callbacks. Must be called from a coroutine; executes on
     * [Dispatchers.IO].
     */
    suspend fun downloadApk(
        context: Context,
        release: ReleaseInfo,
        onProgress: (Int) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
            // Remove older cached APKs so cache storage stays bounded.
            updatesDir.listFiles()?.forEach { old ->
                if (old.isFile && (old.name.endsWith(".apk") || old.name.endsWith(".part"))) {
                    old.delete()
                }
            }
            val safeName = release.assetName.replace(Regex("[^A-Za-z0-9._-]"), "_")
            val finalFile = File(updatesDir, safeName)
            val partFile = File(updatesDir, "$safeName.part")

            var conn: HttpURLConnection? = null
            try {
                conn = (URL(release.downloadUrl).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = CONNECT_TIMEOUT_MS
                    readTimeout = DOWNLOAD_READ_TIMEOUT_MS
                    instanceFollowRedirects = true
                    setRequestProperty("User-Agent", "HallOfEchoes-Android/${BuildConfig.VERSION_NAME}")
                }
                val code = conn.responseCode
                if (code !in 200..299) {
                    error("Download failed (HTTP $code)")
                }
                val totalBytes = conn.contentLengthLong.takeIf { it > 0L } ?: release.assetSizeBytes
                var downloaded = 0L
                var lastPct = -1
                conn.inputStream.use { input ->
                    FileOutputStream(partFile).use { output ->
                        val buffer = ByteArray(16 * 1024)
                        while (true) {
                            val read = input.read(buffer)
                            if (read <= 0) break
                            output.write(buffer, 0, read)
                            downloaded += read
                            if (totalBytes > 0L) {
                                val pct = ((downloaded * 100L) / totalBytes).toInt().coerceIn(0, 100)
                                if (pct != lastPct) {
                                    lastPct = pct
                                    onProgress(pct)
                                }
                            }
                        }
                        output.fd.sync()
                    }
                }
                if (!partFile.renameTo(finalFile)) {
                    partFile.copyTo(finalFile, overwrite = true)
                    partFile.delete()
                }
                onProgress(100)
                finalFile
            } catch (e: Exception) {
                partFile.delete()
                throw e
            } finally {
                conn?.disconnect()
            }
        }
    }

    /**
     * Launches the Android system package installer for [apkFile] via `FileProvider`.
     *
     * On Android 8.0+ (API 26+, our `minSdk`), if the user has not yet enabled "Install
     * unknown apps" for Hall of Echoes, this opens the system permission screen directly and
     * returns [InstallLaunchResult.NEEDS_UNKNOWN_SOURCES_PERMISSION].
     */
    fun launchApkInstall(context: Context, apkFile: File): InstallLaunchResult {
        if (!apkFile.exists()) return InstallLaunchResult.FAILED
        return runCatching {
            if (!context.packageManager.canRequestPackageInstalls()) {
                val permIntent = Intent(
                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:${context.packageName}")
                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(permIntent)
                return InstallLaunchResult.NEEDS_UNKNOWN_SOURCES_PERMISSION
            }
            val authority = "${context.packageName}.fileprovider"
            val contentUri = FileProvider.getUriForFile(context, authority, apkFile)
            val installIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(contentUri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(installIntent)
            InstallLaunchResult.INSTALLER_LAUNCHED
        }.getOrDefault(InstallLaunchResult.FAILED)
    }

    /**
     * Opens the GitHub Releases page in the device's default browser as a manual fallback.
     */
    fun openReleasesPage(context: Context, url: String = RELEASES_PAGE_URL) {
        runCatching {
            val safeUrl = if (url.startsWith("https://")) url else RELEASES_PAGE_URL
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(safeUrl))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
        }
    }
}
