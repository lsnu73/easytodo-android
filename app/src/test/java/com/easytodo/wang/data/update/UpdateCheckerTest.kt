package com.easytodo.wang.data.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class UpdateCheckerTest {
    @Test
    fun parsesLatestReleaseTagAndUrl() {
        val release = UpdateChecker.parseLatestRelease(
            """{"tag_name":"v1.2.3","name":"EasyTodo 1.2.3","html_url":"https://github.com/lsnu73/easytodo-android/releases/tag/v1.2.3"}""",
        )

        assertEquals("1.2.3", release?.versionName)
        assertEquals("EasyTodo 1.2.3", release?.releaseName)
        assertEquals("https://github.com/lsnu73/easytodo-android/releases/tag/v1.2.3", release?.releaseUrl)
    }

    @Test
    fun fallsBackToTagWhenReleaseNameIsBlank() {
        val release = UpdateChecker.parseLatestRelease(
            """{"tag_name":"v1.0.1","name":"","html_url":"https://example.com/release"}""",
        )

        assertEquals("v1.0.1", release?.releaseName)
    }

    @Test
    fun rejectsMissingTagOrUrlAndInvalidJson() {
        assertNull(UpdateChecker.parseLatestRelease("""{"html_url":"https://example.com"}"""))
        assertNull(UpdateChecker.parseLatestRelease("""{"tag_name":"v1.0.1"}"""))
        assertNull(UpdateChecker.parseLatestRelease("not json"))
    }

    @Test
    fun parsesApkAssetDownloadUrlDigestAndSize() {
        val release = UpdateChecker.parseLatestRelease(
            """
            {
              "tag_name": "v1.2.3",
              "name": "EasyTodo 1.2.3",
              "html_url": "https://github.com/lsnu73/easytodo-android/releases/tag/v1.2.3",
              "assets": [
                {"name": "source.zip", "content_type": "application/zip", "browser_download_url": "https://example.com/source.zip"},
                {"name": "EasyTodo-v1.2.3.apk", "content_type": "application/vnd.android.package-archive", "size": 39162684, "digest": "sha256:ABC123", "browser_download_url": "https://github.com/lsnu73/easytodo-android/releases/download/v1.2.3/EasyTodo-v1.2.3.apk"}
              ]
            }
            """.trimIndent(),
        )

        assertEquals("https://github.com/lsnu73/easytodo-android/releases/download/v1.2.3/EasyTodo-v1.2.3.apk", release?.downloadUrl)
        assertEquals("abc123", release?.sha256)
        assertEquals(39_162_684L, release?.sizeBytes)
    }

    @Test
    fun ignoresApkAssetWithoutHttpsUrl() {
        val release = UpdateChecker.parseLatestRelease(
            """
            {
              "tag_name": "v1.2.3",
              "name": "EasyTodo 1.2.3",
              "html_url": "https://example.com/release",
              "assets": [
                {"name": "EasyTodo-v1.2.3.apk", "content_type": "application/vnd.android.package-archive", "browser_download_url": "http://example.com/app.apk"}
              ]
            }
            """.trimIndent(),
        )

        assertEquals("1.2.3", release?.versionName)
        assertNull(release?.downloadUrl)
        assertNull(release?.sha256)
    }

    @Test
    fun comparesNumericVersionParts() {
        assertEquals(0, UpdateChecker.compareVersions("1.0.0", "v1.0.0"))
        assertEquals(1, UpdateChecker.compareVersions("1.0.1", "1.0.0"))
        assertEquals(-1, UpdateChecker.compareVersions("v1.0", "1.0.1"))
        assertEquals(1, UpdateChecker.compareVersions("1.10.0", "1.9.9"))
    }

    @Test
    fun ignoresPrereleaseSuffixWhenComparingNumbers() {
        assertEquals(1, UpdateChecker.compareVersions("1.1.0-beta", "1.0.9"))
        assertEquals(0, UpdateChecker.compareVersions("1.1.0-beta", "1.1.0"))
    }
}