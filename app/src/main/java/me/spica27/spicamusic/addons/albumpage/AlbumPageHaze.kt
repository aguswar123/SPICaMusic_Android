package me.spica27.spicamusic.addons.albumpage

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import me.spica27.spicamusic.artwork.MusicArtwork
import me.spica27.spicamusic.ui.widget.AudioCover
import kotlin.math.max
import kotlin.math.roundToInt

/** The numbers of the "Cover haze" settings. */
@Immutable
internal class AlbumHaze(
    val height: Dp,
    val blur: Dp,
    val overlap: Dp,
    val strength: Float,
    val solid: Float,
    val tint: Float,
)

/** null = the haze is switched off. */
internal fun albumHazeOf(values: Map<AlbumPageOpt, Float>): AlbumHaze? {
    if (values.getValue(AlbumPageOpt.HazeOn) < 0.5f) return null
    return AlbumHaze(
        height = values.getValue(AlbumPageOpt.HazeHeight).dp,
        blur = values.getValue(AlbumPageOpt.HazeBlur).dp,
        overlap = values.getValue(AlbumPageOpt.HazeOverlap).dp,
        strength = values.getValue(AlbumPageOpt.HazeStrength) / 100f,
        solid = values.getValue(AlbumPageOpt.HazeSolid) / 100f,
        tint = values.getValue(AlbumPageOpt.HazeTint) / 100f,
    )
}

/**
 * A blurred, upside-down copy of the cover that fades into the page background, so the cover
 * melts into the page behind the title, the buttons and the bubbles. The page gives this layer
 * its size: the full width, and a height that never goes past the first song.
 *
 * Fade: starts clear at the top, is fully visible after [AlbumHaze.overlap] (the part that sits on
 * the bottom of the cover), stays solid until [AlbumHaze.solid] of the height, then fades out.
 */
@Composable
internal fun AlbumPageHaze(
    artwork: MusicArtwork?,
    haze: AlbumHaze,
    modifier: Modifier = Modifier,
) {
    val background = MaterialTheme.colorScheme.background
    // The blur needs Android 12. On older versions the copy is not blurred, so it is covered more.
    val blurWorks = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val tint = if (blurWorks) haze.tint else max(haze.tint, 0.6f)
    Box(
        modifier =
            modifier
                .fillMaxSize()
                .clipToBounds()
                .graphicsLayer {
                    alpha = haze.strength
                    compositingStrategy = CompositingStrategy.Offscreen
                }.drawWithContent {
                    drawContent()
                    val h = size.height.coerceAtLeast(1f)
                    val over = (haze.overlap.toPx() / h).coerceIn(0f, 1f)
                    val solid = max(haze.solid, over).coerceIn(0f, 1f)
                    drawRect(
                        brush =
                            Brush.verticalGradient(
                                0f to Color.Transparent,
                                over to Color.Black,
                                solid to Color.Black,
                                1f to Color.Transparent,
                            ),
                        blendMode = BlendMode.DstIn,
                    )
                },
    ) {
        AudioCover(
            artwork = artwork,
            modifier =
                Modifier
                    .coverSized()
                    .then(if (blurWorks) Modifier.blur(haze.blur) else Modifier)
                    .graphicsLayer { scaleY = -1f },
        )
        Box(Modifier.fillMaxSize().background(background.copy(alpha = tint)))
    }
}

/** Gives the copy the size of the real cover (3:4), even when the haze layer is shorter or taller. */
private fun Modifier.coverSized(): Modifier =
    layout { measurable, constraints ->
        val width = constraints.maxWidth
        val coverHeight = (width * 4f / 3f).roundToInt()
        val placeable = measurable.measure(Constraints.fixed(width, coverHeight))
        layout(width, constraints.maxHeight) { placeable.place(0, 0) }
    }
