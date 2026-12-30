package me.spica27.spicamusic.addons.player

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer

/** True for the lyrics inside the STEMFY style player, which arrive as one surface. */
internal val LocalEmbeddedLyrics = staticCompositionLocalOf { false }

/**
 * False while embedded lyrics are still finding the line being sung: the lines are then put straight
 * in their places. Always true elsewhere, so the app's own lyrics keep their entrance.
 */
@Composable
internal fun rememberLinesSettled(
    embedded: Boolean,
    placed: Boolean,
): Boolean {
    var settled by remember { mutableStateOf(false) }
    LaunchedEffect(placed) {
        if (placed) {
            withFrameNanos { }
            withFrameNanos { }
            settled = true
        }
    }
    return !embedded || settled
}

/** STEMFY's soft top and bottom: the lines fade over a tenth of the height at each end. */
internal fun Modifier.stemfyEdgeFade(): Modifier =
    graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
        .drawWithContent {
            drawContent()
            drawRect(
                Brush.verticalGradient(
                    0f to Color.Transparent,
                    0.1f to Color.Black,
                    0.9f to Color.Black,
                    1f to Color.Transparent,
                ),
                blendMode = BlendMode.DstIn,
            )
        }
