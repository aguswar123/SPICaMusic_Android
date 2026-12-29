package me.spica27.spicamusic.addons.player

// The player's icons in Apple's style, drawn here: no Apple or STEMFY image files are used.

import androidx.compose.foundation.Canvas
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.PlaylistPlay
import androidx.compose.material.icons.automirrored.filled.VolumeDown
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.rounded.FormatQuote
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import me.spica27.spicamusic.addons.icons.IconsState
import me.spica27.spicamusic.addons.icons.customIconPainter

/** [replaces] is the icon whose slot in the Icons add-on this one takes. */
internal enum class StemfyIconKind(
    val replaces: ImageVector,
) {
    Add(Icons.Filled.FavoriteBorder),
    Added(Icons.Filled.Favorite),
    More(Icons.Filled.MoreHoriz),
    Lyrics(Icons.Rounded.FormatQuote),
    Sleep(Icons.Filled.Schedule),
    Queue(Icons.AutoMirrored.Filled.PlaylistPlay),
    VolumeLow(Icons.AutoMirrored.Filled.VolumeDown),
    VolumeHigh(Icons.AutoMirrored.Filled.VolumeUp),
}

/** [modifier] gives the size; the drawings are made on a 24 by 24 grid. */
@Composable
internal fun StemfyIcon(
    kind: StemfyIconKind,
    description: String?,
    modifier: Modifier = Modifier,
    color: Color = Color.White,
) {
    // The Icons add-on: a picked picture replaces the drawing.
    val custom = customIconPainter(kind.replaces.name)
    if (custom != null) {
        Icon(custom, description, modifier, if (IconsState.tint) color else Color.Unspecified)
        return
    }
    Canvas(
        modifier
            .semantics { if (description != null) contentDescription = description }
            // Needed for the check to be cut out of its circle.
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen },
    ) {
        scale(size.minDimension / 24f, pivot = Offset.Zero) { draw(kind, color) }
    }
}

private fun DrawScope.draw(
    kind: StemfyIconKind,
    color: Color,
) {
    val line = Stroke(width = 1.8f, cap = StrokeCap.Round, join = StrokeJoin.Round)

    fun stroke(
        x1: Float,
        y1: Float,
        x2: Float,
        y2: Float,
        width: Float = 1.8f,
        ink: Color = color,
        mode: BlendMode = BlendMode.SrcOver,
    ) = drawLine(ink, Offset(x1, y1), Offset(x2, y2), width, StrokeCap.Round, blendMode = mode)

    fun speaker(left: Float) {
        val path =
            Path().apply {
                moveTo(left + 1f, 9f)
                lineTo(left + 4f, 9f)
                lineTo(left + 9f, 4.5f)
                lineTo(left + 9f, 19.5f)
                lineTo(left + 4f, 15f)
                lineTo(left + 1f, 15f)
                close()
            }
        drawPath(path, color)
        drawPath(path, color, style = line)
    }

    when (kind) {
        StemfyIconKind.Add -> {
            drawCircle(color, 10.5f, style = line)
            stroke(7f, 12f, 17f, 12f)
            stroke(12f, 7f, 12f, 17f)
        }
        StemfyIconKind.Added -> {
            drawCircle(color, 11.4f)
            stroke(7f, 12.5f, 10.5f, 16f, 2.4f, Color.Black, BlendMode.Clear)
            stroke(10.5f, 16f, 17f, 8.5f, 2.4f, Color.Black, BlendMode.Clear)
        }
        StemfyIconKind.More ->
            listOf(4f, 12f, 20f).forEach { drawCircle(color, 2.2f, Offset(it, 12f)) }
        StemfyIconKind.Lyrics -> {
            val bubble =
                Path().apply {
                    moveTo(6f, 3f)
                    lineTo(18f, 3f)
                    quadraticTo(22f, 3f, 22f, 7f)
                    lineTo(22f, 14f)
                    quadraticTo(22f, 18f, 18f, 18f)
                    lineTo(12f, 18f)
                    lineTo(7f, 22f)
                    lineTo(7f, 18f)
                    lineTo(6f, 18f)
                    quadraticTo(2f, 18f, 2f, 14f)
                    lineTo(2f, 7f)
                    quadraticTo(2f, 3f, 6f, 3f)
                    close()
                }
            drawPath(bubble, color, style = line)
            listOf(8.8f, 14.8f).forEach {
                drawCircle(color, 1.8f, Offset(it, 9.2f))
                stroke(it + 1.2f, 9.6f, it - 0.6f, 13.2f, 1.3f)
            }
        }
        StemfyIconKind.Sleep -> {
            val full = Path().apply { addOval(Rect(2f, 4f, 20f, 22f)) }
            val bite = Path().apply { addOval(Rect(8f, 0f, 24f, 16f)) }
            drawPath(Path.combine(PathOperation.Difference, full, bite), color)

            fun z(
                x: Float,
                y: Float,
                s: Float,
            ) {
                stroke(x, y, x + s, y, 1.4f)
                stroke(x + s, y, x, y + s, 1.4f)
                stroke(x, y + s, x + s, y + s, 1.4f)
            }
            z(13f, 7.5f, 4f)
            z(18.5f, 2f, 3.5f)
        }
        StemfyIconKind.Queue ->
            listOf(5.5f, 12f, 18.5f).forEach {
                drawCircle(color, 1.5f, Offset(3f, it))
                stroke(8f, it, 22f, it, 2f)
            }
        StemfyIconKind.VolumeLow -> speaker(6f)
        StemfyIconKind.VolumeHigh -> {
            speaker(0f)
            // Three waves.
            listOf(3.5f, 7f, 10.5f).forEach { radius ->
                drawArc(
                    color,
                    startAngle = -48f,
                    sweepAngle = 96f,
                    useCenter = false,
                    topLeft = Offset(11.5f - radius, 12f - radius),
                    size = Size(radius * 2f, radius * 2f),
                    style = Stroke(width = 1.6f, cap = StrokeCap.Round),
                )
            }
        }
    }
}
