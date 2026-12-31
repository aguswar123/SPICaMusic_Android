// SPDX-License-Identifier: AGPL-3.0-or-later
// Layout values and behaviour follow Coda (NowPlayingView.swift), rewritten in Compose in 2026.
package me.spica27.spicamusic.addons.player

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import kotlin.math.abs
import kotlinx.coroutines.launch

/** Coda's portrait places, stacked from the bottom up. */
internal fun codaMetrics(
    w: Float,
    h: Float,
    top: Float,
    bottom: Float,
    d: Float,
): StemfyMetrics {
    val s = (h / (850f * d)).coerceIn(0.8f, 1f) * d
    val footer = h - bottom - 8f * d - 25f * s
    val volume = footer - 45f * s
    val control = volume - 93f * s
    val bar = control - 101f * s
    val time = control - 77f * s
    val title = control - 155f * s
    val grabber = top + 8f * d
    val areaTop = grabber + 26f * s
    val areaBottom = title - 46f * s
    val size = minOf(w - 48f * d, areaBottom - areaTop).coerceAtLeast(0f)
    val artTop = areaTop + (areaBottom - areaTop - size) / 2f
    return StemfyMetrics(
        d = d,
        side = 32f * d,
        art = Rect((w - size) / 2f, artTop, (w + size) / 2f, artTop + size),
        grabberTop = grabber,
        titleCenter = title,
        lyricCenter = title,
        barCenter = bar,
        timeCenter = time,
        controlCenter = control,
        volumeCenter = volume,
        footerCenter = footer,
        width = w,
        extraActions = 32f * d,
    )
}

/** The cover's quick pop when playback starts. */
@Composable
internal fun rememberCodaPop(
    playing: Boolean,
    enabled: Boolean,
): State<Float> {
    val scale = remember { Animatable(1f) }
    LaunchedEffect(playing, enabled) {
        if (playing && enabled) {
            scale.animateTo(1.055f, tween(170, easing = LinearOutSlowInEasing))
            scale.animateTo(1f, spring(dampingRatio = 0.76f, stiffness = 220f))
        } else {
            scale.snapTo(1f)
        }
    }
    return scale.asState()
}

/** Swipe the cover left for the next song, right for the previous one. */
internal fun Modifier.codaSwipe(
    enabled: Boolean,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
): Modifier =
    if (!enabled) {
        this
    } else {
        composed {
            val offset = remember { Animatable(0f) }
            val scope = rememberCoroutineScope()
            val previous by rememberUpdatedState(onPrevious)
            val next by rememberUpdatedState(onNext)
            pointerInput(Unit) {
                var drag = 0f

                fun back() {
                    scope.launch { offset.animateTo(0f, tween(220, easing = FastOutSlowInEasing)) }
                }
                detectHorizontalDragGestures(
                    onDragStart = { drag = 0f },
                    onDragCancel = { back() },
                    onDragEnd = {
                        val way = if (drag < 0f) -1f else 1f
                        if (abs(drag) < size.width * 0.25f) {
                            back()
                        } else {
                            scope.launch {
                                offset.animateTo(way * size.width, tween(160))
                                if (way < 0f) next() else previous()
                                offset.snapTo(-way * size.width * 0.5f)
                                offset.animateTo(0f, tween(220, easing = FastOutSlowInEasing))
                            }
                        }
                    },
                ) { change, amount ->
                    change.consume()
                    drag += amount
                    scope.launch { offset.snapTo(drag) }
                }
            }.graphicsLayer {
                val x = offset.value
                translationX = x
                alpha = (1f - abs(x) / (size.width * 1.15f).coerceAtLeast(1f)).coerceIn(0f, 1f)
            }
        }
    }

private val ArtistParts = Regex("""\s*(?:,|;|/|\bfeat\.|\bft\.)\s*""", RegexOption.IGNORE_CASE)

/**
 * All artists on one line. When there is no room, the longest names are cut short one by one,
 * so every artist stays in sight.
 */
@Composable
internal fun CodaArtists(
    artists: String,
    color: Color,
    style: TextStyle,
    modifier: Modifier = Modifier,
) {
    val names =
        remember(artists) {
            if (me.spica27.spicamusic.addons.artistsep.ArtistNameHints.looksLikeOneName(artists)) {
                listOf(artists)
            } else {
                artists.split(ArtistParts).filter { it.isNotBlank() }.ifEmpty { listOf(artists) }
            }
        }
    Layout(
        content = {
            names.forEach { Text(it, color = color, style = style, maxLines = 1, overflow = TextOverflow.Ellipsis) }
            repeat(names.size - 1) { Text(" / ", color = color, style = style, maxLines = 1) }
        },
        modifier = modifier,
    ) { measurables, constraints ->
        val parts = measurables.take(names.size)
        val slashes = measurables.drop(names.size).map { it.measure(Constraints()) }
        var room = (constraints.maxWidth - slashes.sumOf { it.width }).coerceAtLeast(0)
        val wanted = parts.map { it.maxIntrinsicWidth(Constraints.Infinity) }
        val widths = IntArray(parts.size)
        // Short names first: what they leave over goes to the longer ones.
        wanted.indices.sortedBy { wanted[it] }.forEachIndexed { done, i ->
            widths[i] = minOf(wanted[i], room / (parts.size - done))
            room -= widths[i]
        }
        val placed = parts.mapIndexed { i, part -> part.measure(Constraints(maxWidth = widths[i])) }
        val width = (placed.sumOf { it.width } + slashes.sumOf { it.width }).coerceAtMost(constraints.maxWidth)
        layout(width, placed.maxOf { it.height }) {
            var x = 0
            placed.forEachIndexed { i, text ->
                text.place(x, 0)
                x += text.width
                slashes.getOrNull(i)?.let {
                    it.place(x, 0)
                    x += it.width
                }
            }
        }
    }
}

internal fun codaModeIcon(mode: me.spica27.spicamusic.player.api.PlayMode): ImageVector =
    when (mode) {
        me.spica27.spicamusic.player.api.PlayMode.SHUFFLE -> Icons.Rounded.Shuffle
        me.spica27.spicamusic.player.api.PlayMode.LIST -> Icons.Rounded.RepeatOne
        else -> Icons.Rounded.Repeat
    }
