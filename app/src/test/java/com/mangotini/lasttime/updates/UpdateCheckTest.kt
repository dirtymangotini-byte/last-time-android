package com.mangotini.lasttime.updates

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateCheckTest {
    private fun release(
        tag: String,
        version: String,
        build: Int,
        assetName: String = "lasttime-$version.apk",
        draft: Boolean = false,
        prerelease: Boolean = false,
        bodyExtra: String = "What's new:\n• A calmer home screen."
    ): JSONObject = JSONObject().apply {
        put("tag_name", tag)
        put("name", "LastTime $version")
        put("draft", draft)
        put("prerelease", prerelease)
        put("html_url", "https://github.com/${UpdateCheck.REPO}/releases/tag/$tag")
        put("body", "Version $version · build $build\n\n$bodyExtra")
        put("assets", JSONArray().put(JSONObject().apply {
            put("name", assetName)
            put("browser_download_url", "https://github.com/${UpdateCheck.REPO}/releases/download/$tag/$assetName")
        }))
    }

    @Test
    fun choosesNewestVersionedReleaseAndIgnoresAndroidLatest() {
        val list = JSONArray()
            .put(release("android-latest", "1.4.0", 9, "lasttime-1.4.0.apk"))
            .put(release("v1.0.0", "1.0.0", 1))
            .put(release("v1.1.0", "1.1.0", 3))
            .put(release("v1.0.10", "1.0.10", 2))
        val info = UpdateCheck.parseReleasesJson(list.toString())
        assertNotNull(info)
        assertEquals("1.1.0", info!!.versionName)
        assertEquals(3, info.buildNumber)
        assertEquals("https://github.com/${UpdateCheck.REPO}/releases/download/v1.1.0/lasttime-1.1.0.apk", info.apkUrl)
        assertEquals("v1.1.0", UpdateCheck.releaseTagFor(info.versionName))
        assertEquals("lasttime-1.1.0.apk", UpdateCheck.assetNameFor(info.versionName))
    }

    @Test
    fun numericVersionOrderIsNotTextOrder() {
        assertTrue(UpdateCheck.compareVersions("1.0.10", "1.0.9") > 0)
        assertTrue(UpdateCheck.compareVersions("1.2.0", "1.10.0") < 0)
        assertEquals(0, UpdateCheck.compareVersions("v1.0.0", "1.0.0"))
        assertEquals(0, UpdateCheck.compareVersions("1.0", "1.0.0"))
    }

    @Test
    fun draftsPrereleasesAndOtherAssetsAreIgnored() {
        val list = JSONArray()
            .put(release("v1.2.0", "1.2.0", 6, draft = true))
            .put(release("v1.3.0", "1.3.0", 7, prerelease = true))
            .put(release("v1.0.0", "1.0.0", 1, assetName = "something-else.apk"))
        assertNull(UpdateCheck.parseReleasesJson(list.toString()))
        assertNull(UpdateCheck.parseReleasesJson("not json"))
    }

    @Test
    fun androidLatestIsOnlyAFallback() {
        val list = JSONArray().put(release("android-latest", "1.4.0", 9, "lasttime-1.4.0.apk"))
        val info = UpdateCheck.parseReleasesJson(list.toString())
        assertNotNull(info)
        assertEquals("1.4.0", info!!.versionName)
        assertEquals(9, info.buildNumber)
    }

    @Test
    fun parseReleaseJsonReadsTagAndNotes() {
        val info = UpdateCheck.parseReleaseJson(release("v1.1.0", "1.1.0", 3).toString())
        assertNotNull(info)
        assertEquals("1.1.0", info!!.versionName)
        assertEquals(3, info.buildNumber)
        assertEquals("1.1.0-3", info.key)
        assertFalse(info.notes.contains("Version 1.1.0"))
        assertTrue(info.notes.contains("A calmer home screen."))
    }

    @Test
    fun newerMeansHigherVersionOrHigherBuildOfSameVersion() {
        val future = UpdateInfo("1.1.0", 1, "", "u", "r")
        val sameVersionNewerBuild = UpdateInfo("1.0.0", 2, "", "u", "r")
        val same = UpdateInfo("1.0.0", 1, "", "u", "r")
        val older = UpdateInfo("0.9.0", 99, "", "u", "r")

        assertTrue(UpdateCheck.isNewer(future, "1.0.0", 1))
        assertTrue(UpdateCheck.isNewer(sameVersionNewerBuild, "1.0.0", 1))
        assertFalse(UpdateCheck.isNewer(same, "1.0.0", 1))
        assertFalse(UpdateCheck.isNewer(older, "1.0.0", 1))
        assertTrue(UpdateCheck.isNewer(UpdateInfo("1.0.0", 3, "", "u", "r"), "1.0.0", 2))
    }

    @Test
    fun cleanNotesRemovesOnlyTheMarkerAndHasAFallback() {
        assertEquals("Line one\nLine two", UpdateCheck.cleanNotes("Version 2.0.0 · build 14\nLine one\nLine two"))
        assertEquals("A new version is ready.", UpdateCheck.cleanNotes("Version 2.0.0 · build 14"))
    }

    @Test
    fun signersMustMatchAndBeNonEmpty() {
        assertTrue(UpdateCheck.signersMatch(setOf("abc"), setOf("abc")))
        assertFalse(UpdateCheck.signersMatch(setOf("abc"), setOf("def")))
        assertFalse(UpdateCheck.signersMatch(emptySet(), emptySet()))
        assertFalse(UpdateCheck.signersMatch(setOf("abc"), emptySet()))
    }
}
