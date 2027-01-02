package com.hallofechoes.game

import com.hallofechoes.game.update.AppUpdater
import com.hallofechoes.game.update.UpdateStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Unit tests for semantic version comparison and GitHub Releases JSON parsing in [AppUpdater].
 */
class AppUpdaterTest {

    @Test
    fun compareVersionsHandlesPrefixesDebugSuffixesAndMultiDigitSegments() {
        assertEquals(0, AppUpdater.compareVersions("v3.2.3", "3.2.3-debug"))
        assertTrue(AppUpdater.compareVersions("v3.2.10", "3.2.3") > 0)
        assertTrue(AppUpdater.compareVersions("v3.3.0", "3.2.99") > 0)
        assertTrue(AppUpdater.compareVersions("v4.0.0", "3.9.9") > 0)
        assertTrue(AppUpdater.compareVersions("3.2.2", "v3.2.3") < 0)
    }

    @Test
    fun parseLatestReleaseJsonDetectsNewerApkRelease() {
        val payload = """
            {
              "tag_name": "v3.3.0",
              "html_url": "https://github.com/distantvision85-svg/Hall-of-Echoes/releases/tag/v3.3.0",
              "body": "Added in-app updater and new shrine.",
              "assets": [
                {
                  "name": "Hall-of-Echoes-v3.3.0-play.aab",
                  "browser_download_url": "https://example.com/app.aab",
                  "size": 12000000
                },
                {
                  "name": "Hall-of-Echoes-v3.3.0-android.apk",
                  "browser_download_url": "https://example.com/Hall-of-Echoes-v3.3.0-android.apk",
                  "size": 14500000
                }
              ]
            }
        """.trimIndent()

        val status = AppUpdater.parseLatestReleaseJson(payload, currentVersion = "3.2.3-debug")
        assertTrue("Expected UpdateAvailable, got $status", status is UpdateStatus.UpdateAvailable)
        val avail = status as UpdateStatus.UpdateAvailable
        assertEquals("v3.3.0", avail.release.tagName)
        assertEquals("3.3.0", avail.release.versionName)
        assertEquals("Hall-of-Echoes-v3.3.0-android.apk", avail.release.assetName)
        assertEquals("https://example.com/Hall-of-Echoes-v3.3.0-android.apk", avail.release.downloadUrl)
        assertEquals(14_500_000L, avail.release.assetSizeBytes)
    }

    @Test
    fun parseLatestReleaseJsonReportsUpToDateWhenVersionMatches() {
        val payload = """
            {
              "tag_name": "v3.2.3",
              "html_url": "https://github.com/distantvision85-svg/Hall-of-Echoes/releases/tag/v3.2.3",
              "assets": []
            }
        """.trimIndent()

        val status = AppUpdater.parseLatestReleaseJson(payload, currentVersion = "3.2.3-debug")
        assertTrue("Expected UpToDate, got $status", status is UpdateStatus.UpToDate)
        val upToDate = status as UpdateStatus.UpToDate
        assertEquals("3.2.3", upToDate.currentVersion)
        assertEquals("3.2.3", upToDate.latestVersion)
    }

    @Test
    fun parseLatestReleaseJsonHandlesMissingApkAssetGracefully() {
        val payload = """
            {
              "tag_name": "v3.4.0",
              "html_url": "https://github.com/distantvision85-svg/Hall-of-Echoes/releases/tag/v3.4.0",
              "assets": [
                {
                  "name": "Hall-of-Echoes-v3.4.0-play.aab",
                  "browser_download_url": "https://example.com/app.aab",
                  "size": 1000
                }
              ]
            }
        """.trimIndent()

        val status = AppUpdater.parseLatestReleaseJson(payload, currentVersion = "3.2.3")
        assertTrue("Expected Error when APK asset is absent, got $status", status is UpdateStatus.Error)
    }
}
