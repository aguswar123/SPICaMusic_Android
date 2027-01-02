// SPDX-License-Identifier: AGPL-3.0-or-later
// Layout and behaviour follow Coda, written in Compose.
package me.spica27.spicamusic.addons.player

import me.spica27.spicamusic.addons.colorfulx.LocalPlayerInk
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import me.spica27.spicamusic.addons.icons.Icon
import me.spica27.spicamusic.addons.icons.IconsState
import me.spica27.spicamusic.addons.icons.customIconPainter

/** A round icon button. Its picture follows the Icons add-on. */
@Composable
internal fun CodaIconButton(
    icon: ImageVector,
    description: String,
    modifier: Modifier = Modifier,
    tint: Color = LocalPlayerInk.current,
    lit: Boolean = false,
    size: Dp = 44.dp,
    iconSize: Dp = 24.dp,
    onClick: () -> Unit,
) {
    Box(
        modifier
            .size(size)
            .background(LocalPlayerInk.current.copy(alpha = if (lit) 0.16f else 0f), CircleShape)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, description, Modifier.size(iconSize), tint)
    }
}

internal enum class CodaGlyph { Previous, Play, Pause, Next }

/** [point] is the drawing's size. Pressed: a little smaller, with a faint circle behind. */
@Composable
internal fun CodaTransportButton(
    glyph: CodaGlyph,
    point: Dp,
    description: String,
    onClick: () -> Unit,
) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val press by animateFloatAsState(if (pressed) 1f else 0f, tween(if (pressed) 80 else 220), label = "codaPress")
    val ink = LocalPlayerInk.current
    Box(
        Modifier
            .size(76.dp)
            .drawBehind { drawCircle(ink.copy(alpha = 0.1f * press)) }
            .graphicsLayer {
                scaleX = 1f - 0.1f * press
                scaleY = 1f - 0.1f * press
            }.clickable(source, indication = null, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        AnimatedContent(
            targetState = glyph,
            transitionSpec = {
                (scaleIn(tween(145, 70), 0.5f) + fadeIn(tween(145, 70))) togetherWith
                    (scaleOut(tween(145), targetScale = 0.5f) + fadeOut(tween(145)))
            },
            label = "codaGlyph",
        ) { shown ->
            val custom = customIconPainter("player." + shown.name.lowercase())
            Box(Modifier.size(76.dp), contentAlignment = Alignment.Center) {
                if (custom != null) {
                    Icon(custom, null, Modifier.size(point), if (IconsState.tint) ink else Color.Unspecified)
                } else {
                    Canvas(Modifier.fillMaxSize()) { drawCodaGlyph(shown, point.toPx(), ink) }
                }
            }
        }
    }
}

private fun DrawScope.drawCodaGlyph(
    glyph: CodaGlyph,
    s: Float,
    ink: Color,
) {
    fun shape(points: List<Offset>) {
        val path = Path()
        points.forEachIndexed { i, p ->
            val x = center.x + p.x * s
            val y = center.y + p.y * s
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()
        drawPath(path, ink)
        drawPath(path, ink, style = Stroke(width = 0.1f * s, join = StrokeJoin.Round))
    }
    when (glyph) {
        CodaGlyph.Play -> shape(listOf(Offset(-0.30f, -0.37f), Offset(0.34f, 0f), Offset(-0.30f, 0.37f)))
        CodaGlyph.Pause ->
            listOf(-0.26f, 0.13f).forEach { x ->
                shape(listOf(Offset(x, -0.37f), Offset(x + 0.13f, -0.37f), Offset(x + 0.13f, 0.37f), Offset(x, 0.37f)))
            }
        else -> {
            val way = if (glyph == CodaGlyph.Next) 1f else -1f
            listOf(-0.575f, 0.085f).forEach { x ->
                shape(listOf(Offset(way * x, -0.33f), Offset(way * (x + 0.52f), 0f), Offset(way * x, 0.33f)))
            }
        }
    }
}

/** Coda's bar: a faint track with a white fill, and no dot under the finger. */
@Composable
internal fun CodaSlider(
    value: Float,
    description: String,
    onChange: (Float) -> Unit,
    onFinished: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val change by rememberUpdatedState(onChange)
    val finish by rememberUpdatedState(onFinished)
    val ink = LocalPlayerInk.current
    Canvas(
        modifier
            .semantics {
                contentDescription = description
                progressBarRangeInfo = ProgressBarRangeInfo(value, 0f..1f)
                setProgress {
                    change(it.coerceIn(0f, 1f))
                    finish()
                    true
                }
            }.pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    down.consume()
                    change((down.position.x / size.width).coerceIn(0f, 1f))
                    try {
                        while (true) {
                            val pointer = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                            if (pointer.pressed) change((pointer.position.x / size.width).coerceIn(0f, 1f))
                            pointer.consume()
                            if (!pointer.pressed) break
                        }
                    } finally {
                        finish()
                    }
                }
            },
    ) {
        val bar = 7.dp.toPx()
        val top = (size.height - bar) / 2f
        val radius = CornerRadius(bar / 2f)
        drawRoundRect(ink.copy(alpha = 0.25f), Offset(0f, top), Size(size.width, bar), radius)
        // Coda draws the fill as its own capsule, so its moving end is round too.
        val filled = size.width * value.coerceIn(0f, 1f)
        if (filled > 0f) {
            val end = CornerRadius(minOf(bar, filled) / 2f)
            drawRoundRect(ink, Offset(0f, top), Size(filled, bar), end)
        }
    }
}

/** All artists on one line. Without room, the longest names are cut, so each stays in sight. */
@Composable
internal fun CodaArtistLine(
    artists: String,
    style: TextStyle,
    modifier: Modifier = Modifier,
) {
    val names =
        remember(artists) {
            artists.split(Regex("""\s*(?:,|;| / |\bfeat\.|\bft\.)\s*""", RegexOption.IGNORE_CASE)).filter { it.isNotBlank() }
        }
    if (names.size < 2) {
        Text(artists, modifier, style = style, maxLines = 1, overflow = TextOverflow.Ellipsis)
        return
    }
    Layout(
        content = {
            names.forEach { Text(it, style = style, maxLines = 1, overflow = TextOverflow.Ellipsis) }
            repeat(names.size - 1) { Text(" / ", style = style, maxLines = 1) }
        },
        modifier = modifier,
    ) { measurables, constraints ->
        val slashes = measurables.drop(names.size).map { it.measure(Constraints()) }
        var room = (constraints.maxWidth - slashes.sumOf { it.width }).coerceAtLeast(0)
        val wanted = measurables.take(names.size).map { it.maxIntrinsicWidth(Constraints.Infinity) }
        val widths = IntArray(names.size)
        wanted.indices.sortedBy { wanted[it] }.forEachIndexed { done, i ->
            widths[i] = minOf(wanted[i], room / (names.size - done))
            room -= widths[i]
        }
        val placed = widths.indices.map { measurables[it].measure(Constraints(maxWidth = widths[it])) }
        // Only as wide as the names, so the line can be centred or set to the right.
        val used = placed.sumOf { it.width } + slashes.sumOf { it.width }
        layout(used.coerceIn(constraints.minWidth, constraints.maxWidth), placed.maxOf { it.height }) {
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
