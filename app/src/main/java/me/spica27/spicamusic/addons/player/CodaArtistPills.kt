// SPDX-License-Identifier: AGPL-3.0-or-later
// The song's artists as pills in the sound quality's place, the one singing lit.
package me.spica27.spicamusic.addons.player

import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import me.spica27.spicamusic.R
import me.spica27.spicamusic.addons.colorfulx.LocalPlayerInk
import me.spica27.spicamusic.common.entity.LyricItem
import me.spica27.spicamusic.common.entity.voiceAgents
import me.spica27.spicamusic.ui.player.LocalPlayerViewModel
import me.spica27.spicamusic.ui.player.LyricsViewModel
import org.koin.compose.viewmodel.koinActivityViewModel

/** A silence at least this long is an interlude: nobody stays lit through it. */
private const val INTERLUDE_MS = 5000L

/** One stretch of singing. Line-timed lyrics have no end of their own. */
private data class Sung(
    val start: Long,
    val end: Long,
    val voices: List<LyricItem.Agent>,
)

private fun sung(
    lines: List<LyricItem>,
    behind: LyricItem.Agent?,
): List<Sung> =
    lines
        .flatMapIndexed { i, line ->
            when (line) {
                is LyricItem.WordsLyric ->
                    listOf(Sung(line.startTime, line.endTime, line.voiceAgents())) +
                        line.accompaniment.map {
                            Sung(it.startTime, it.endTime, if (behind != null) listOf(behind) else it.voiceAgents())
                        }
                is LyricItem.NormalLyric ->
                    // An empty line marks a break. Otherwise the line lasts until the next one.
                    if (line.content.isBlank()) {
                        emptyList()
                    } else {
                        listOf(Sung(line.time, lines.getOrNull(i + 1)?.time ?: (line.time + INTERLUDE_MS), line.voiceAgents()))
                    }
            }
        }.sortedBy { it.start }

/** Who is singing at [time]: kept through short breaths, dropped for an interlude. */
private fun singingAt(
    all: List<Sung>,
    time: Long,
): List<LyricItem.Agent> {
    val now = all.filter { time >= it.start && time < it.end }
    if (now.isNotEmpty()) return now.flatMap { it.voices }
    val last = all.filter { it.end <= time }.maxByOrNull { it.end } ?: return emptyList()
    val next = all.firstOrNull { it.start > time } ?: return emptyList()
    return if (next.start - last.end < INTERLUDE_MS) last.voices else emptyList()
}

@Composable
internal fun CodaArtistPills(
    cast: CodaCast,
    modifier: Modifier = Modifier,
) {
    val lyrics: LyricsViewModel = koinActivityViewModel()
    val state by lyrics.rawState.collectAsStateWithLifecycle()
    val player = LocalPlayerViewModel.current
    val lines = state.displayed?.items.orEmpty()
    val synced = state.displayed?.isSynced == true
    val offset = state.lyricsOffsetMs
    val behind = remember(cast.picks) { LyricItem.Agent(BACKGROUND_VOICE).takeIf { BACKGROUND_VOICE in cast.picks } }
    val all = remember(lines, behind) { sung(lines, behind) }
    var lit by remember { mutableStateOf(emptySet<Int>()) }
    // Only runs while the pills are on screen, and only a change of singer redraws anything.
    LaunchedEffect(all, offset, synced, cast) {
        lit = emptySet()
        while (synced) {
            lit =
                singingAt(all, player.getCurrentPositionMs() + offset)
                    .flatMap { voice ->
                        if (voice.type.equals("group", ignoreCase = true)) {
                            cast.singers.indices.filter { it != cast.harmony }
                        } else {
                            listOf(cast.target(voice.id))
                        }
                    }.filter { it >= 0 }
                    .toSet()
            delay(250)
        }
    }
    var picking by remember(state.currentMediaStoreId) { mutableStateOf(false) }
    if (picking) CodaVoiceDialog(cast) { picking = false }
    val list = rememberLazyListState()
    // The first one singing is brought to the middle, like the current song part.
    LaunchedEffect(lit.minOrNull()) {
        val first = lit.minOrNull() ?: return@LaunchedEffect
        if (list.layoutInfo.visibleItemsInfo.none { it.index == first }) list.scrollToItem(first)
        val info = list.layoutInfo
        val item = info.visibleItemsInfo.firstOrNull { it.index == first } ?: return@LaunchedEffect
        val middle = (info.viewportStartOffset + info.viewportEndOffset) / 2f
        list.animateScrollBy(item.offset + item.size / 2f - middle, tween(350))
    }
    val ink = LocalPlayerInk.current
    val onInk = if (ink.luminance() > 0.5f) Color.Black else Color.White
    LazyRow(
        modifier.fillMaxWidth(),
        state = list,
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
    ) {
        itemsIndexed(cast.singers) { i, name ->
            val on = i in lit
            Box(
                Modifier
                    .height(21.dp)
                    .clip(CircleShape)
                    .background(if (on) ink else ink.copy(alpha = 0.16f))
                    .padding(horizontal = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    name,
                    color = if (on) onInk else ink,
                    fontSize = 11.sp,
                    lineHeight = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        // Shown until every voice of the lyrics has an artist.
        if (cast.unplaced) {
            item {
                Box(
                    Modifier
                        .height(21.dp)
                        .clip(CircleShape)
                        .background(ink.copy(alpha = 0.3f))
                        .clickable(onClickLabel = stringResource(R.string.coda_singer_pick)) { picking = true }
                        .padding(horizontal = 12.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("+", color = ink, fontSize = 14.sp, lineHeight = 16.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
