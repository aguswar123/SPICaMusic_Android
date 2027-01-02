// SPDX-License-Identifier: AGPL-3.0-or-later
package me.spica27.spicamusic.addons.player

import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import me.spica27.spicamusic.addons.colorfulx.LocalPlayerInk
import me.spica27.spicamusic.common.entity.LyricItem
import me.spica27.spicamusic.ui.player.LocalPlayerViewModel
import me.spica27.spicamusic.ui.player.LyricsViewModel
import org.koin.compose.viewmodel.koinActivityViewModel

internal data class CodaPart(
    val start: Long,
    val name: String,
)

/** One entry wherever the part changes, so a chorus that comes back is listed again. */
private fun List<LyricItem>.parts(): List<CodaPart> {
    val found = mutableListOf<CodaPart>()
    forEach { line ->
        val name =
            when (line) {
                is LyricItem.NormalLyric -> line.songPart
                is LyricItem.WordsLyric -> line.songPart
            }
        if (!name.isNullOrBlank() && name != found.lastOrNull()?.name) found += CodaPart(line.time, name)
    }
    return found
}

/** The song's parts as pills. A tap jumps to one. Songs without part labels show nothing. */
@Composable
internal fun CodaPartRow(
    padding: Dp,
    modifier: Modifier = Modifier,
) {
    val lyrics: LyricsViewModel = koinActivityViewModel()
    val state by lyrics.uiState.collectAsStateWithLifecycle()
    val items = state.displayed?.items.orEmpty()
    val parts = remember(items) { items.parts() }
    if (parts.isEmpty()) return
    // Each song's row starts afresh, with its own place in the list.
    key(parts) { CodaPartList(parts, state.lyricsOffsetMs, padding, modifier) }
}

@Composable
private fun CodaPartList(
    parts: List<CodaPart>,
    offset: Long,
    padding: Dp,
    modifier: Modifier,
) {
    val player = LocalPlayerViewModel.current
    var current by remember { mutableIntStateOf(-1) }
    // The time is looked at twice a second, to catch seeks. Only a new part redraws anything.
    LaunchedEffect(offset) {
        while (true) {
            val now = player.getCurrentPositionMs() + offset
            current = parts.indexOfLast { it.start <= now }.coerceAtLeast(0)
            val next = parts.getOrNull(current + 1)?.start
            delay(if (next != null) (next - now).coerceIn(50L, 500L) else 500L)
        }
    }
    val list = rememberLazyListState()
    // The current part goes to the middle; the list itself stops it at either end.
    LaunchedEffect(current) {
        if (current < 0) return@LaunchedEffect
        snapshotFlow { list.layoutInfo.visibleItemsInfo.isNotEmpty() }.first { it }
        if (list.layoutInfo.visibleItemsInfo.none { it.index == current }) list.scrollToItem(current)
        val info = list.layoutInfo
        val item = info.visibleItemsInfo.firstOrNull { it.index == current } ?: return@LaunchedEffect
        val middle = (info.viewportStartOffset + info.viewportEndOffset) / 2f
        list.animateScrollBy(item.offset + item.size / 2f - middle, tween(350))
    }
    val ink = LocalPlayerInk.current
    val onInk = if (ink.luminance() > 0.5f) Color.Black else Color.White
    LazyRow(
        modifier
            .fillMaxWidth()
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .drawWithContent {
                drawContent()
                // Sharp inside the padding; fading only on the way out through it.
                val edge = (padding.toPx() / size.width).coerceIn(0f, 0.49f)
                drawRect(
                    Brush.horizontalGradient(
                        0f to Color.Transparent,
                        edge to Color.Black,
                        1f - edge to Color.Black,
                        1f to Color.Transparent,
                    ),
                    blendMode = BlendMode.DstIn,
                )
            },
        state = list,
        contentPadding = PaddingValues(horizontal = padding),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        itemsIndexed(parts) { i, part ->
            val on = i == current
            val seconds = part.start / 1000
            Box(
                Modifier
                    .height(21.dp)
                    .clip(CircleShape)
                    .background(if (on) ink else ink.copy(alpha = 0.16f))
                    .clickable {
                        current = i
                        player.seekTo((part.start - offset).coerceAtLeast(0L))
                    }.padding(horizontal = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    "%02d:%02d %s".format(seconds / 60, seconds % 60, part.name),
                    color = if (on) onInk else ink,
                    fontSize = 11.sp,
                    lineHeight = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                )
            }
        }
    }
}
