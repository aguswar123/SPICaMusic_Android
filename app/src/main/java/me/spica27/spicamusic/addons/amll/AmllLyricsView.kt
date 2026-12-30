// SPDX-License-Identifier: AGPL-3.0-only
// Ported to Kotlin from applemusic-like-lyrics (AMLL), https://github.com/amll-dev/applemusic-like-lyrics
// Modified in 2026. License text: third_party/amll/LICENSE

package me.spica27.spicamusic.addons.amll

import android.os.SystemClock
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.rememberScrollableState
import androidx.compose.foundation.gestures.scrollable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.platform.ViewConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextMotion
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import me.spica27.spicamusic.addons.player.LocalEmbeddedLyrics
import me.spica27.spicamusic.addons.player.stemfyEdgeFade
import me.spica27.spicamusic.common.entity.LyricItem
import me.spica27.spicamusic.ui.widget.LyricsDisplayMode
import me.spica27.spicamusic.ui.widget.LyricsDisplayOptions

/** Set by the STEMFY player, whose lyric area grows when its controls hide. */
internal val LocalAmllRest = compositionLocalOf<(() -> AmllRest)?> { null }

/** AMLL's scroll motion. Word effects and the depth look come in later patches. */
@Composable
internal fun AmllLyricsView(
    modifier: Modifier,
    lyric: List<LyricItem>,
    currentTimeProvider: () -> Long,
    displayMode: LyricsDisplayMode,
    options: LyricsDisplayOptions,
    onSeekToTime: (Long) -> Unit,
) {
    val settings = rememberAmllSettings()
    val groups =
        remember(lyric, options, settings.timing) { optimizeAmll(toAmllGroups(lyric, options), settings.timing) }
    val time by rememberUpdatedState(currentTimeProvider)
    val rest by rememberUpdatedState(LocalAmllRest.current)
    val liveSettings by rememberUpdatedState(settings)
    val density = LocalDensity.current.density
    // New lyrics fly in from two screen heights below.
    val startY = LocalConfiguration.current.screenHeightDp * density * 2f
    val scroller = remember(groups) { AmllScroller(groups.size, startY) }
    val timeline = remember(groups) { AmllTimeline(groups) }
    val depth = remember(groups) { AmllDepth(groups.size, groups.any { it.main.words.size > 1 }) }

    LaunchedEffect(scroller) {
        var last = 0L
        var heard = Long.MIN_VALUE
        var still = 0f
        while (true) {
            // All work happens inside the frame callback, so each movement is drawn in that same frame.
            withFrameNanos { now ->
                val seconds = if (last == 0L) 0f else ((now - last) / 1_000_000_000f).coerceAtMost(0.1f)
                last = now
                val position = time()
                // A clock that has stood still for a quarter of a second means paused.
                still = if (position == heard) still + seconds else 0f
                heard = position
                val frame = timeline.update(position)
                scroller.frame(frame, seconds, rest?.invoke(), liveSettings, SystemClock.elapsedRealtime())
                depth.frame(frame, seconds, liveSettings, still < 0.25f, scroller.dragging, scroller::delay)
            }
        }
    }

    val scrollState = rememberScrollableState { delta -> scroller.drag(delta) }
    LaunchedEffect(scrollState, scroller) {
        snapshotFlow { scrollState.isScrollInProgress }.collect { scroller.dragging = it }
    }
    val fling = remember(density) { AmllFling(density) }
    // AMLL counts a touch as a scroll only after 10 dp; anything shorter stays a tap.
    val platform = LocalViewConfiguration.current
    val touch =
        remember(platform, density) {
            object : ViewConfiguration by platform {
                override val touchSlop: Float = 10f * density
            }
        }

    val fullscreen = displayMode == LyricsDisplayMode.Fullscreen
    val embedded = LocalEmbeddedLyrics.current
    CompositionLocalProvider(LocalViewConfiguration provides touch) {
        Layout(
            modifier =
                modifier
                    .fillMaxSize()
                    .clipToBounds()
                    .then(if (embedded) Modifier.stemfyEdgeFade() else Modifier)
                    .scrollable(scrollState, Orientation.Vertical, flingBehavior = fling),
            content = {
                groups.forEach { group ->
                    key(group.key) {
                        AmllGroupText(
                            group = group,
                            fullscreen = fullscreen,
                            onClick = {
                                scroller.follow()
                                onSeekToTime(group.main.start)
                            },
                        )
                    }
                }
            },
        ) { measurables, constraints ->
            val width = constraints.maxWidth
            val height = constraints.maxHeight
            val placeables = measurables.map { it.measure(Constraints(minWidth = width, maxWidth = width)) }
            val gap = (if (fullscreen) 12.dp else 6.dp).roundToPx()
            scroller.setSizes(IntArray(placeables.size) { placeables[it].height + gap }, height)
            layout(width, height) {
                placeables.forEachIndexed { index, placeable ->
                    placeable.placeWithLayer(0, 0) {
                        val y = scroller.y(index)
                        val extra = liveSettings.overscan * density
                        translationY = y
                        val size = depth.scale(index)
                        scaleX = size
                        scaleY = size
                        transformOrigin = TransformOrigin(if (groups[index].alignEnd) 1f else 0f, 0.5f)
                        val outside = y > height + extra || y + scroller.height(index) < -extra
                        alpha = if (outside) 0f else depth.alpha(index)
                        renderEffect = if (outside) null else depth.blurEffect(index, density)
                        compositingStrategy = CompositingStrategy.ModulateAlpha
                    }
                }
            }
        }
    }
}

@Composable
private fun AmllGroupText(
    group: AmllGroup,
    fullscreen: Boolean,
    onClick: () -> Unit,
) {
    val align = if (group.alignEnd) TextAlign.End else TextAlign.Start
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(horizontal = if (fullscreen) 24.dp else 16.dp, vertical = 8.dp),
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
        // Animated text motion lets letters move between pixels instead of snapping to them.
        style = mainStyle.copy(textMotion = TextMotion.Animated),
        fontWeight = FontWeight.ExtraBold,
        color = color,
        textAlign = align,
        modifier = Modifier.fillMaxWidth(),
    )
    (line.translations + line.romanizations).forEach { extra ->
        Text(
            text = extra,
            style = typography.bodyMedium.copy(textMotion = TextMotion.Animated),
            color = color.copy(alpha = color.alpha * 0.7f),
            textAlign = align,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
