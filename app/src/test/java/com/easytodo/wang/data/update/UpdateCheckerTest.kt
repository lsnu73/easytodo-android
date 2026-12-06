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