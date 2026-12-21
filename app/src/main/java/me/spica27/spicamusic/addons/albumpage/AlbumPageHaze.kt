@file:OptIn(ExperimentalHazeApi::class)

package me.spica27.spicamusic.addons.albumpage

import androidx.compose.animation.core.LinearEasing
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.ExperimentalHazeApi
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazePerformanceMode
import dev.chrisbanes.haze.HazeProgressive
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.blur.HazeBlurStyle
import dev.chrisbanes.haze.blur.HazeColorEffect
import dev.chrisbanes.haze.blur.hazeBlur
import dev.chrisbanes.haze.hazeSource

/**
 * The numbers of the "Cover haze" settings. [top] and [down] are measured from the top of the cover
 * (the blur may end below the cover, behind the song list); [fade] is how tall the fade from the
 * cover into the page background is, at the bottom of the cover.
 */
@Immutable
internal class AlbumHaze(
    val top: Dp,
    val down: Dp,
    val blur: Dp,
    val fade: Dp,
)

/** null = the haze is switched off. */
internal fun albumHazeOf(values: Map<AlbumPageOpt, Float>): AlbumHaze? {
    if (values.getValue(AlbumPageOpt.HazeOn) < 0.5f) return null
    return AlbumHaze(
        top = values.getValue(AlbumPageOpt.HazeTop).dp,
        down = values.getValue(AlbumPageOpt.HazeDown).dp,
        blur = values.getValue(AlbumPageOpt.HazeBlurAmount).dp,
        fade = values.getValue(AlbumPageOpt.HazeFade).dp,
    )
}

/**
 * Plain page background under the cover, down to the end of the blur. It is a Haze source, so the
 * cover's colours blur into the background instead of stopping at the cover's bottom edge.
 * The song list is drawn above it, so the list itself stays sharp.
 */
@Composable
internal fun AlbumPageHazeFill(state: HazeState) {
    Box(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .hazeSource(state),
    )
}

/** Fade from the cover into the page background, at the bottom of the cover (also a Haze source). */
@Composable
internal fun AlbumPageHazeFade(state: HazeState) {
    val background = MaterialTheme.colorScheme.background
    Box(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(background.copy(alpha = 0f), background)))
            .hazeSource(state),
    )
}

/**
 * The blur layer, made with the Haze v2 blur engine. The blur grows from nothing at the top of this
 * layer to the full blur at its bottom. The page gives the layer its size: the full width, from
 * [AlbumHaze.top] to [AlbumHaze.down].
 */
@Composable
internal fun AlbumPageHaze(
    state: HazeState,
    haze: AlbumHaze,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier.fillMaxSize()) {
        val heightPx = constraints.maxHeight.toFloat().coerceAtLeast(1f)
        val style =
            remember(haze.blur, heightPx) {
                HazeBlurStyle {
                    blurRadius(maxOf(haze.blur, 1.dp))
                    noiseFactor(0f)
                    backgroundColor(Color.Transparent)
                    colorEffects(listOf(HazeColorEffect.tint(Color.Transparent)))
                    fallbackColorEffect(HazeColorEffect.tint(Color.Transparent))
                    progressive(
                        HazeProgressive.verticalGradient(
                            easing = LinearEasing,
                            startY = 0f,
                            startIntensity = 0f,
                            endY = heightPx,
                            endIntensity = 1f,
                        ),
                    )
                }
            }
        Box(
            Modifier
                .fillMaxSize()
                .hazeBlur(
                    input = HazeInput.Sources(state),
                    style = style,
                    performanceMode = HazePerformanceMode.Quality,
                ),
        )
    }
}
