package com.joebuildsthings.frost.data

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PortableTest {

    private fun track(id: Long, title: String, artist: String, album: String = "LP", seconds: Long = 200) =
        Track(id, title, artist, album, 1L, 0, seconds * 1000L, "/m")

    @Test
    fun editsOverrideOnlyTheirFields() {
        val raw = listOf(track(1, "Untitled", "Unknown artist"))
        val out = applyEdits(raw, mapOf(1L to TrackEdit("Real title", null, null)))
        assertEquals("Real title", out.first().title)
        assertEquals("Unknown artist", out.first().artist)
    }

    @Test
    fun backupSurvivesNewIds() {
        val old = listOf(track(1, "Ye", "Burna Boy"), track(2, "Peru", "Fireboy"))
        val data = UserData(
            favorites = setOf(1L),
            playlists = listOf(Playlist("p", "Gym", listOf(2L, 1L))),
            excluded = setOf("/hidden"),
            minSeconds = 60,
            recent = listOf(2L),
            plays = mapOf(1L to 7),
            sortMode = 1,
            edits = mapOf(2L to TrackEdit("Peru (Remix)", null, null))
        )
        val text = BackupCodec.encode(data, old.associateBy { it.id }, JSONObject().put("dark_mode", true), 0L)

        // Same songs on a new phone with new MediaStore ids, plus one that is gone.
        val fresh = listOf(track(51, "Peru", "Fireboy"), track(77, "YE", "burna boy"))
        val r = BackupCodec.decode(text, fresh)
        assertEquals(setOf(77L), r.favorites)
        assertEquals(listOf("Gym" to listOf(51L, 77L)), r.playlists)
        assertEquals(mapOf(77L to 7), r.plays)
        assertEquals("Peru (Remix)", r.edits[51L]?.title)
        assertEquals(setOf("/hidden"), r.excluded)
        assertEquals(60, r.minSeconds)
        assertTrue(r.settings!!.getBoolean("dark_mode"))
        assertEquals(0, r.missed)
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsOtherJson() {
        BackupCodec.decode("""{"hello":1}""", emptyList())
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsZeroOrNegativeBackupVersion() {
        BackupCodec.decode("""{"format":"frost.backup","version":0}""", emptyList())
    }

    @Test
    fun clampsValuesAndSanitizesBackupSettings() {
        val rawSettings = JSONObject()
            .put("fade_ms", "4000")
            .put("online_lyrics", 1)
            .put("bass", 5000)
            .put("replay_gain", 2)
            .put("theme", "unknown")
            .put("eq_levels", "not_numbers")
            .put("dark_mode", true)
        val clean = BackupCodec.sanitizeSettings(rawSettings)
        assertFalse(clean.has("fade_ms"))
        assertFalse(clean.has("online_lyrics"))
        assertFalse(clean.has("bass"))
        assertFalse(clean.has("theme"))
        assertFalse(clean.has("eq_levels"))
        assertEquals(2, clean.getInt("replay_gain"))
        assertTrue(clean.getBoolean("dark_mode"))

        val json = JSONObject()
            .put("format", BackupCodec.FORMAT)
            .put("version", BackupCodec.VERSION)
            .put("minSeconds", 9999)
            .put("sort", 99)
            .put("settings", rawSettings)
            .toString()
        val restored = BackupCodec.decode(json, emptyList())
        assertEquals(600, restored.minSeconds)
        assertNull(restored.sortMode)
        assertFalse(restored.settings!!.has("fade_ms"))
        assertTrue(restored.settings!!.getBoolean("dark_mode"))
    }

    @Test
    fun matcherPrefersSameAlbumThenClosestLength() {
        val lib = listOf(
            track(1, "Intro", "A", album = "One", seconds = 60),
            track(2, "Intro", "A", album = "Two", seconds = 95)
        )
        val m = TrackMatcher(lib)
        assertEquals(2L, m.find("Intro", "A", "Two", 60)?.id)
        assertEquals(2L, m.find("Intro", "A", null, 90)?.id)
        assertNull(m.find("Outro", "A", null, null))
    }

    @Test
    fun m3uRoundTripAndForeignFormats() {
        val songs = listOf(track(1, "Ye", "Burna Boy") to "/storage/emulated/0/Music/ye.mp3")
        val text = M3u.write(songs)
        val entries = M3u.read(text)
        assertEquals("/storage/emulated/0/Music/ye.mp3", entries.single().path)
        assertEquals("Burna Boy", entries.single().artist)

        val foreign = M3u.read("\uFEFF#EXTM3U\n#EXTINF:200,Fireboy - Peru\nMusic\\Peru.mp3\n")
        assertEquals("Fireboy", foreign.single().artist)
        assertEquals("Peru", foreign.single().title)
    }

    @Test
    fun m3uMatchesByPathThenNameThenTags() {
        val lib = listOf(track(1, "Ye", "Burna Boy"), track(2, "Peru", "Fireboy"), track(3, "Calm Down", "Rema"))
        val paths = mapOf(1L to "/sdcard/Music/ye.mp3", 2L to "/sdcard/Download/peru.mp3", 3L to "/sdcard/x/cd.mp3")
        val entries = listOf(
            M3uEntry("/sdcard/Music/ye.mp3", null, null, null),
            M3uEntry("D:/old phone/peru.mp3", null, null, null),
            M3uEntry("gone.mp3", "Calm Down", "Rema", 200),
            M3uEntry("nothing.mp3", "Missing", null, null)
        )
        assertEquals(listOf(1L, 2L, 3L), M3u.match(entries, lib, paths))
    }

    @Test
    fun oldBackupsFindSongsNamedFromTheirFile() {
        val m = TrackMatcher(listOf(track(1, "Eternity", "Alex Warren"), track(2, "Hello", "Lionel Richie")))
        assertEquals(1L, m.find("Alex Warren \u2013 Eternity", UNKNOWN_ARTIST, null, 200)?.id)
        assertNull(m.find("Adele - Hello", UNKNOWN_ARTIST, null, 200))
        assertNull(m.find("Alex Warren - Eternity", "Someone", null, 200))
    }
}
