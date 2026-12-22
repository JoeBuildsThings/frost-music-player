package com.joebuildsthings.frost.lyrics

import com.joebuildsthings.frost.data.Track
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class LyricsOrderTest {

    @get:Rule
    val tmp = TemporaryFolder()

    private val track = Track(5, "Song", "Artist", "Album", 1, 1, 200_000, "/m")
    private val inFile = Lyrics(emptyList(), listOf("From the file"), false, LyricsOrigin.FILE)

    private fun cache(o: JSONObject) = tmp.root.resolve("5.json").writeText(
        o.put("key", LyricsRepository.cacheKey(track)).put("at", System.currentTimeMillis()).toString()
    )

    @Test
    fun anEarlierFindComesFirst() {
        cache(JSONObject().put("plain", "Saved"))
        val repo = LyricsRepository(tmp.root) { inFile }
        val saved = (repo.local(track) as LyricsResult.Found).lyrics
        assertEquals(listOf("Saved"), saved.plain)
        assertEquals(LyricsOrigin.ONLINE, saved.origin)
        assertEquals(LyricsResult.Found(inFile), repo.local(track, useCache = false))
    }

    @Test
    fun theFileAnswersEvenAfterAnOnlineMiss() {
        cache(JSONObject().put("miss", true))
        assertEquals(LyricsResult.Found(inFile), LyricsRepository(tmp.root) { inFile }.local(track))
        assertEquals(LyricsResult.Missing, LyricsRepository(tmp.root) { null }.local(track))
    }

    @Test
    fun nothingLocalLeavesItToTheNetwork() {
        assertNull(LyricsRepository(tmp.root) { null }.local(track))
    }
}
