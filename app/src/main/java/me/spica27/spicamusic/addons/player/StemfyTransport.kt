package me.spica27.spicamusic.addons.player

// Previous, play / pause and next drawn like STEMFY's player (GPL-3.0). See NOTICE.md.

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints
import kotlin.math.roundToInt
import me.spica27.spicamusic.addons.icons.IconsState
import me.spica27.spicamusic.addons.icons.customIconPainter
import me.spica27.spicamusic.ui.theme.LocalReducedMotion

internal enum class StemfyGlyph { Previous, Play, Pause, Next }

/**
 * [point] is the glyph's size in pixels, as an SF Symbol's point size. Pressed: half faded and a
 * little smaller. A changed glyph shrinks away while the new one grows in.
 */
@Composable
internal fun StemfyTransportButton(
    glyph: StemfyGlyph,
    color: Color,
    description: String,
    onClick: () -> Unit,
    point: () -> Float,
    modifier: Modifier = Modifier,
    coda: Boolean = false,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val press by animateFloatAsState(if (pressed) 1f else 0f, tween(120), label = "stemfyPress")
    val reduced = LocalReducedMotion.current
    Box(
        modifier
            .semantics { contentDescription = description }
            .clickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = onClick)
            // Coda: a faint circle behind a pressed button instead of fading it.
            .drawBehind {
                if (coda && press > 0f) {
                    drawCircle(Color.White.copy(alpha = 0.1f * press), (point() + 16f * density) / 2f)
                }
            }.graphicsLayer {
                alpha = if (coda) 1f else 1f - 0.5f * press
                scaleX = 1f - 0.1f * press
                scaleY = 1f - 0.1f * press
            },
        contentAlignment = Alignment.Center,
    ) {
        AnimatedContent(
            targetState = glyph,
            transitionSpec = {
                val time = if (reduced) 0 else if (coda) 145 else 120
                (scaleIn(tween(time, delayMillis = time / 2), initialScale = 0.5f) + fadeIn(tween(time, delayMillis = time / 2))) togetherWith
                    (scaleOut(tween(time), targetScale = 0.5f) + fadeOut(tween(time)))
            },
            label = "stemfyGlyph",
        ) { shown ->
            // The Icons add-on: a picked picture replaces the drawing.
            val custom = customIconPainter("player." + shown.name.lowercase())
            if (custom != null) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Icon(
                        custom,
                        null,
                        Modifier.layout { measurable, _ ->
                            val size = point().roundToInt()
                            val placeable = measurable.measure(Constraints.fixed(size, size))
                            layout(size, size) { placeable.place(0, 0) }
                        },
                        if (IconsState.tint) color else Color.Unspecified,
                    )
                }
            } else {
                Canvas(Modifier.fillMaxSize()) { drawGlyph(shown, point(), color) }
            }
        }
    }
}

private fun DrawScope.drawGlyph(
    glyph: StemfyGlyph,
    s: Float,
    color: Color,
) {
    val c = center

    // A filled shape with rounded corners: the corners' radius is half the outline's width.
    fun shape(
        round: Float,
        points: List<Offset>,
    ) {
        val path = Path()
        path.moveTo(c.x + points[0].x * s, c.y + points[0].y * s)
        points.drop(1).forEach { path.lineTo(c.x + it.x * s, c.y + it.y * s) }
        path.close()
        drawPath(path, color)
        drawPath(path, color, style = Stroke(width = round * s, join = StrokeJoin.Round))
    }

    when (glyph) {
        StemfyGlyph.Play ->
            shape(0.11f, listOf(Offset(-0.30f, -0.37f), Offset(0.34f, 0f), Offset(-0.30f, 0.37f)))
        StemfyGlyph.Pause ->
            listOf(-0.30f, 0.09f).forEach { x ->
                shape(0.08f, listOf(Offset(x + 0.04f, -0.37f), Offset(x + 0.17f, -0.37f), Offset(x + 0.17f, 0.37f), Offset(x + 0.04f, 0.37f)))
            }
        StemfyGlyph.Next ->
            listOf(-0.62f, 0.04f).forEach { x ->
                shape(0.09f, listOf(Offset(x + 0.045f, -0.33f), Offset(x + 0.57f, 0f), Offset(x + 0.045f, 0.33f)))
            }
        StemfyGlyph.Previous ->
            listOf(-0.62f, 0.04f).forEach { x ->
                shape(0.09f, listOf(Offset(-x - 0.045f, -0.33f), Offset(-x - 0.57f, 0f), Offset(-x - 0.045f, 0.33f)))
            }
    }
}
