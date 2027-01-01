// SPDX-License-Identifier: AGPL-3.0-or-later
package me.spica27.spicamusic.addons.artworkflow

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import me.spica27.spicamusic.common.entity.LyricItem
import me.spica27.spicamusic.ui.player.LyricsViewModel
import org.koin.compose.viewmodel.koinActivityViewModel
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min

private const val HELD_MS = 800L
private const val JUMP_MS = 1_000L
private const val STALL_NANOS = 250_000_000L

/** One sung word (or a whole line when the lyrics are only timed by line). */
internal class LyricWord(
    val start: Long,
    val end: Long,
    val firstOfLine: Boolean,
)

/** Turns the timing of the lyrics into the same kind of levels and hits the audio gives. */
internal class ArtworkFlowLyricsFeed(
    words: List<LyricWord>,
    private val offsetMs: Long,
    private val position: () -> Long,
) {
    private val sung = words.sortedBy { it.start }
    private var next = 0
    private var last = Long.MIN_VALUE
    private var movedNanos = 0L
    private var wordAt = Long.MIN_VALUE
    private var heldStart = 0L
    private var heldEnd = 0L

    val levels = DoubleArray(6)
    var bass = 0.0
        private set
    var melody = 0.0
        private set

    fun update() {
        bass = 0.0
        melody = 0.0
        levels.fill(0.0)
        val now = position() + offsetMs
        val nanos = System.nanoTime()
        // First call, seek or next song: continue from here without firing skipped words.
        if (last == Long.MIN_VALUE || now < last || now - last > JUMP_MS) {
            next = sung.indexOfFirst { it.start > now }.let { if (it < 0) sung.size else it }
            wordAt = Long.MIN_VALUE
            heldEnd = 0L
            last = now
            movedNanos = nanos
            return
        }
        if (now != last) movedNanos = nanos
        last = now
        // Playback is standing still.
        if (nanos - movedNanos > STALL_NANOS) return

        while (next < sung.size && sung[next].start <= now) {
            val word = sung[next++]
            val held = word.end - word.start >= HELD_MS
            melody = max(melody, if (held) 0.8 else 0.6)
            if (word.firstOfLine) bass = max(bass, 0.35)
            wordAt = word.start
            if (held) {
                heldStart = word.start
                heldEnd = word.end
            }
        }
        val bump = if (wordAt == Long.MIN_VALUE) 0.0 else exp(-(now - wordAt) / 250.0)
        // A long word swells in and stays for as long as it is sung.
        val swell = if (now >= heldStart && now < heldEnd) min(1.0, (now - heldStart) / 400.0) else 0.0
        levels[0] = 0.35 * swell
        levels[2] = max(0.55 * bump, 0.7 * swell)
        levels[3] = max(0.7 * bump, 0.85 * swell)
    }
}

private fun wordsOf(items: List<LyricItem>): List<LyricWord> =
    items.flatMap { item ->
        when (item) {
            is LyricItem.WordsLyric ->
                item.words
                    .filter { it.content.isNotBlank() }
                    .mapIndexed { index, word -> LyricWord(word.startTime, word.endTime, index == 0) }
            // Only line timing: one gentle hit per line.
            is LyricItem.NormalLyric ->
                if (item.content.isBlank()) emptyList() else listOf(LyricWord(item.time, item.time, true))
        }
    }

/** The lyrics of the playing song, or null when Artwork flow does not react to lyrics. */
@Composable
internal fun rememberArtworkFlowLyrics(settings: ArtworkFlowSettings): ArtworkFlowLyricsFeed? {
    if (!settings.music || settings.reactTo == ArtworkFlowSettings.REACT_AUDIO) return null
    val viewModel: LyricsViewModel = koinActivityViewModel()
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val shown = state.displayed
    val offset = state.lyricsOffsetMs
    return remember(shown, offset) {
        if (shown == null || !shown.isSynced) {
            null
        } else {
            ArtworkFlowLyricsFeed(wordsOf(shown.items), offset, viewModel::getCurrentPositionMs)
        }
    }
}
