// SPDX-License-Identifier: AGPL-3.0-only
// Ported to Kotlin from applemusic-like-lyrics (AMLL), https://github.com/amll-dev/applemusic-like-lyrics
// Modified in 2026. License text: third_party/amll/LICENSE

package me.spica27.spicamusic.addons.amll

import android.os.SystemClock
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import me.spica27.spicamusic.addons.player.LocalEmbeddedLyrics
import me.spica27.spicamusic.addons.player.stemfyEdgeFade
import me.spica27.spicamusic.common.entity.LyricItem
import me.spica27.spicamusic.ui.widget.LyricsDisplayMode
import me.spica27.spicamusic.ui.widget.LyricsDisplayOptions

/** AMLL's focal point: the current line sits 35% from the top. */
private const val ALIGN_POSITION = 0.35f
private const val RESUME_DELAY_MS = 500L

/** Patch 1: a plain list. The AMLL motion and word effects come in the next patches. */
@Composable
internal fun AmllLyricsView(
    modifier: Modifier,
    lyric: List<LyricItem>,
    currentTimeProvider: () -> Long,
    displayMode: LyricsDisplayMode,
    options: LyricsDisplayOptions,
    onSeekToTime: (Long) -> Unit,
) {
    val groups = remember(lyric, options) { optimizeAmll(toAmllGroups(lyric, options)) }
    val time by rememberUpdatedState(currentTimeProvider)
    val timeline = remember(groups) { AmllTimeline(groups) }
    // Read without observation: the clock changes every frame and must not recompose this screen.
    var frame by remember(timeline) { mutableStateOf(Snapshot.withoutReadObservation { timeline.update(time()) }) }
    LaunchedEffect(timeline) {
        while (true) {
            frame = timeline.update(time())
            withFrameNanos { }
        }
    }

    val listState = rememberLazyListState()
    var following by remember(groups) { mutableStateOf(true) }
    var placed by remember(groups) { mutableStateOf(false) }
    var releasedAt by remember(groups) { mutableLongStateOf(0L) }
    var seenTarget by remember(groups) { mutableIntStateOf(-1) }
    var seenJumps by remember(groups) { mutableIntStateOf(0) }

    LaunchedEffect(listState, groups) {
        listState.interactionSource.interactions.collect {
            if (it is DragInteraction.Start) following = false
        }
    }
    // The wait before following again starts when the scroll, fling included, has stopped.
    LaunchedEffect(listState, groups) {
        snapshotFlow { listState.isScrollInProgress }.collect { moving ->
            if (!moving && !following) releasedAt = SystemClock.elapsedRealtime()
        }
    }

    BoxWithConstraints(modifier = modifier.clipToBounds()) {
        val height = constraints.maxHeight
        LaunchedEffect(groups, frame.scrollTo, frame.jumps, height) {
            val target = frame.scrollTo
            if (target !in groups.indices) return@LaunchedEffect

            fun halfHeight(): Int? = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.index == target }?.let { it.size / 2 }

            val lineChanged = target != seenTarget
            val jumped = frame.jumps != seenJumps
            seenTarget = target
            seenJumps = frame.jumps
            if (jumped) following = true
            if (!following) {
                val rested =
                    !listState.isScrollInProgress && SystemClock.elapsedRealtime() - releasedAt >= RESUME_DELAY_MS
                if (lineChanged && rested && halfHeight() != null) following = true else return@LaunchedEffect
            }
            val half = halfHeight()
            // A new line glides in. A new height (controls hiding) or the first frame is placed at once.
            if (placed && (lineChanged || jumped)) {
                listState.animateScrollToItem(target, half ?: 0)
            } else {
                listState.scrollToItem(target, half ?: 0)
            }
            if (half == null) halfHeight()?.let { listState.scrollToItem(target, it) }
            placed = true
        }

        val fullscreen = displayMode == LyricsDisplayMode.Fullscreen
        val top = with(LocalDensity.current) { (height * ALIGN_POSITION).toDp() }
        val bottom = with(LocalDensity.current) { (height * (1f - ALIGN_POSITION)).toDp() }
        val embedded = LocalEmbeddedLyrics.current
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize().then(if (embedded) Modifier.stemfyEdgeFade() else Modifier),
            contentPadding = PaddingValues(top = top, bottom = bottom),
            verticalArrangement = Arrangement.spacedBy(if (fullscreen) 12.dp else 6.dp),
        ) {
            itemsIndexed(groups, key = { _, group -> group.key }) { index, group ->
                AmllGroupText(
                    group = group,
                    active = index in frame.highlighted,
                    fullscreen = fullscreen,
                    onClick = {
                        following = true
                        onSeekToTime(group.main.start)
                    },
                )
            }
        }
    }
}

@Composable
private fun AmllGroupText(
    group: AmllGroup,
    active: Boolean,
    fullscreen: Boolean,
    onClick: () -> Unit,
) {
    val align = if (group.alignEnd) TextAlign.End else TextAlign.Start
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(horizontal = if (fullscreen) 24.dp else 16.dp, vertical = 8.dp)
                .alpha(if (active) 0.95f else 0.35f),
        horizontalAlignment = if (group.alignEnd) Alignment.End else Alignment.Start,
    ) {
        AmllLineText(group.main, align, fullscreen, background = false)
        group.bg?.let { AmllLineText(it, align, fullscreen, background = true) }
    }
}

@Composable
private fun AmllLineText(
    line: AmllLine,
    align: TextAlign,
    fullscreen: Boolean,
    background: Boolean,
) {
    val typography = MaterialTheme.typography
    val color = MaterialTheme.colorScheme.onSurface.copy(alpha = if (background) 0.6f else 1f)
    val mainStyle =
        when {
            background -> if (fullscreen) typography.titleMedium else typography.bodyMedium
            fullscreen -> typography.headlineMedium
            else -> typography.titleLarge
        }
    Text(
        text = line.text,
        style = mainStyle,
        fontWeight = FontWeight.ExtraBold,
        color = color,
        textAlign = align,
        modifier = Modifier.fillMaxWidth(),
    )
    (line.translations + line.romanizations).forEach { extra ->
        Text(
            text = extra,
            style = typography.bodyMedium,
            color = color.copy(alpha = color.alpha * 0.7f),
            textAlign = align,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
