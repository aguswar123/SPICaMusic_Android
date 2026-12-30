package me.spica27.spicamusic.addons.player

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import kotlin.math.roundToInt

/*
 * The mini player's words and buttons are not built a second time for the animation: the real ones
 * are recorded as they are drawn, and the moving card shows that recording.
 */

/** Draws as usual, and keeps a picture of what was drawn in [layer]. */
internal fun Modifier.miniCapture(layer: GraphicsLayer): Modifier =
    drawWithContent {
        layer.record { this@drawWithContent.drawContent() }
        drawLayer(layer)
    }

/** The picture in [layer], with its top left at [position]. */
@Composable
internal fun MiniPicture(
    layer: GraphicsLayer?,
    position: () -> Offset,
) {
    if (layer == null) return
    Box(
        Modifier
            .layout { measurable, _ ->
                val placeable = measurable.measure(Constraints.fixed(0, 0))
                val at = position()
                layout(0, 0) { placeable.place(at.x.roundToInt(), at.y.roundToInt()) }
            }.drawBehind { if (!layer.isReleased) drawLayer(layer) },
    )
}
