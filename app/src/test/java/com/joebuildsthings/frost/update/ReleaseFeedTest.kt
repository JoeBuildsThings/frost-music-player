package com.joebuildsthings.frost.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReleaseFeedTest {

    private val repo = "JoeBuildsThings/frost-music-player"
    private val dl = "https://github.com/$repo/releases/download"

    private fun release(tag: String, assetUrl: String, draft: Boolean = false, pre: Boolean = false) = """
        {"tag_name":"$tag","draft":$draft,"prerelease":$pre,"html_url":"https://github.com/$repo/releases/tag/$tag",
         "body":"Notes for $tag","assets":[{"name":"Frost-$tag.aab","browser_download_url":"$dl/$tag/Frost-$tag.aab"},
         {"name":"Frost-$tag.apk","browser_download_url":"$assetUrl"}]}
    """.trimIndent()

    @Test
    fun keepsPublishedReleasesWithTrustedApk() {
        val json = "[" + listOf(
            release("v0.7.1", "$dl/v0.7.1/Frost-v0.7.1.apk"),
            release("v0.7.2", "$dl/v0.7.2/Frost-v0.7.2.apk", draft = true),
            release("v0.8.0-beta.1", "$dl/v0.8.0-beta.1/Frost.apk", pre = true),
            release("v0.7.3", "https://evil.example/Frost.apk"),
            release("nightly", "$dl/nightly/Frost.apk")
        ).joinToString(",") + "]"
        val out = ReleaseFeed.parse(json, repo)
        assertEquals(listOf("v0.7.1"), out.map { it.tag })
        assertEquals("$dl/v0.7.1/Frost-v0.7.1.apk", out.single().apkUrl)
        assertEquals("Notes for v0.7.1", out.single().notes)
    }

    @Test
    fun garbageFeedGivesNoReleases() {
        assertTrue(ReleaseFeed.parse("<html>rate limited</html>", repo).isEmpty())
    }

    @Test
    fun downloadMustBeThisRepository() {
        assertTrue(ReleaseFeed.isTrustedDownload("$dl/v1/Frost.apk", repo))
        assertFalse(ReleaseFeed.isTrustedDownload("https://github.com/someone/else/releases/download/v1/x.apk", repo))
        assertFalse(ReleaseFeed.isTrustedDownload("http://github.com/$repo/releases/download/v1/x.apk", repo))
    }

    @Test
    fun readsApkDigestAndSize() {
        val hex = "a".repeat(32) + "0123456789abcdef0123456789abcdef"
        val json = """[{"tag_name":"v0.8.0","draft":false,"prerelease":false,
            "html_url":"https://github.com/$repo/releases/tag/v0.8.0","body":"",
            "assets":[{"name":"Frost-v0.8.0.apk","browser_download_url":"$dl/v0.8.0/Frost-v0.8.0.apk",
            "digest":"sha256:${hex.uppercase()}","size":2048000}]}]"""
        val r = ReleaseFeed.parse(json, repo).single()
        assertEquals(hex, r.sha256)
        assertEquals(2048000L, r.size)
    }

    @Test
    fun ignoresMalformedOrMissingDigests() {
        assertEquals(null, ReleaseFeed.parseSha256(""))
        assertEquals(null, ReleaseFeed.parseSha256("md5:abcd"))
        assertEquals(null, ReleaseFeed.parseSha256("sha256:xyz"))
        assertEquals(null, ReleaseFeed.parseSha256("sha256:" + "a".repeat(63)))
    }
}
