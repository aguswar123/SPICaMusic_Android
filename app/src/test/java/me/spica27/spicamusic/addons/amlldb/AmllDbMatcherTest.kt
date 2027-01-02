package me.spica27.spicamusic.addons.amlldb

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AmllDbMatcherTest {
    private fun line(
        title: String,
        artist: String,
        file: String,
    ) = """{"metadata":[["musicName",["$title"]],["artists",["$artist"]],["ncmMusicId",["1"]]],"rawLyricFile":"$file"}"""

    @Test
    fun listsEveryVersionAndAutoPicksOnlyExactOnes() {
        val lines =
            sequenceOf(
                line("Song", "Singer", "1-a.ttml"),
                line("Song", "Singer", "2-b.ttml"),
                line("Song (Live)", "Singer", "3-c.ttml"),
                line("Song", "Other", "4-d.ttml"),
                line("Else", "Singer", "5-e.ttml"),
            )
        val result = AmllDbMatcher.match(lines, "Song", "Singer / Guest")

        assertEquals(listOf("2-b.ttml", "1-a.ttml", "3-c.ttml", "4-d.ttml"), result.map { it.entry.file })
        assertTrue(result[0].autoPick)
        assertFalse(result[2].autoPick)
        assertFalse(result[3].autoPick)
        assertEquals(listOf("NetEase"), result[0].entry.platforms)
    }

    @Test
    fun skipsBrokenLinesAndUnsafeFileNames() {
        val lines = sequenceOf("not json", line("Song", "Singer", "../x.ttml"))

        assertTrue(AmllDbMatcher.match(lines, "Song", "Singer").isEmpty())
    }
}
