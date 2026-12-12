package com.espressoprofessor.app.network

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppUpdateManagerTest {

    @Test
    fun `isRemoteNewer compares build-N tags against currentVersionCode`() {
        assertTrue(ReleaseVersionMatcher.isRemoteNewer("build-4", 3, "1.0.3"))
        assertTrue(ReleaseVersionMatcher.isRemoteNewer("BUILD-10", 3, "1.0.3"))
        assertFalse(ReleaseVersionMatcher.isRemoteNewer("build-3", 3, "1.0.3"))
        assertFalse(ReleaseVersionMatcher.isRemoteNewer("build-2", 3, "1.0.3"))
    }

    @Test
    fun `isRemoteNewer compares semver tags against currentVersionName`() {
        assertTrue(ReleaseVersionMatcher.isRemoteNewer("v1.1.0", 3, "1.0.3"))
        assertTrue(ReleaseVersionMatcher.isRemoteNewer("1.0.4", 3, "1.0.3"))
        assertTrue(ReleaseVersionMatcher.isRemoteNewer("v2.0", 3, "1.0.3"))
        assertFalse(ReleaseVersionMatcher.isRemoteNewer("v1.0.3", 3, "1.0.3"))
        assertFalse(ReleaseVersionMatcher.isRemoteNewer("v1.0.2", 3, "1.0.3"))
    }

    @Test
    fun `isRemoteNewer returns false for unrecognized tags`() {
        assertFalse(ReleaseVersionMatcher.isRemoteNewer("nightly", 1, "1.0.1"))
        assertFalse(ReleaseVersionMatcher.isRemoteNewer("", 1, "1.0.1"))
    }

    @Test
    fun `parseReleaseJson selects release apk asset and extracts sha256 digest`() {
        val raw = """
            {
              "tag_name": "build-5",
              "name": "Espresso Professor (Build 5)",
              "body": "Neue Version mit Update-Checker.",
              "html_url": "https://github.com/Ewo3000/Espresso-Professor/releases/tag/build-5",
              "draft": false,
              "prerelease": false,
              "assets": [
                {
                  "name": "debug-symbols.zip",
                  "size": 1234,
                  "browser_download_url": "https://example.com/symbols.zip"
                },
                {
                  "name": "Espresso-Professor-build-5-debug.apk",
                  "size": 65000000,
                  "browser_download_url": "https://example.com/app-debug.apk"
                },
                {
                  "name": "Espresso-Professor-build-5-release.apk",
                  "size": 51700000,
                  "digest": "sha256:abcdef123456",
                  "browser_download_url": "https://github.com/Ewo3000/Espresso-Professor/releases/download/build-5/Espresso-Professor-build-5-release.apk"
                }
              ]
            }
        """.trimIndent()

        val info = ReleaseVersionMatcher.parseReleaseJson(raw)
        assertNotNull(info)
        assertEquals("build-5", info!!.tagName)
        assertEquals("Espresso Professor (Build 5)", info.title)
        assertEquals("Espresso-Professor-build-5-release.apk", info.apkFileName)
        assertEquals(51700000L, info.apkSizeBytes)
        assertEquals("sha256:abcdef123456", info.sha256Digest)
    }

    @Test
    fun `parseReleaseJson ignores drafts prereleases and releases without apk assets`() {
        val draftJson = """
            {
              "tag_name": "build-6",
              "draft": true,
              "prerelease": false,
              "assets": [
                { "name": "app-release.apk", "size": 100, "browser_download_url": "https://example.com/app.apk" }
              ]
            }
        """.trimIndent()
        assertNull(ReleaseVersionMatcher.parseReleaseJson(draftJson))

        val prereleaseJson = """
            {
              "tag_name": "build-6",
              "draft": false,
              "prerelease": true,
              "assets": [
                { "name": "app-release.apk", "size": 100, "browser_download_url": "https://example.com/app.apk" }
              ]
            }
        """.trimIndent()
        assertNull(ReleaseVersionMatcher.parseReleaseJson(prereleaseJson))

        val noApkJson = """
            {
              "tag_name": "build-6",
              "draft": false,
              "prerelease": false,
              "assets": [
                { "name": "source.tar.gz", "size": 100, "browser_download_url": "https://example.com/src.tar.gz" }
              ]
            }
        """.trimIndent()
        assertNull(ReleaseVersionMatcher.parseReleaseJson(noApkJson))
    }
}
