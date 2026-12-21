@file:OptIn(ExperimentalHazeApi::class)

package me.spica27.spicamusic.addons.albumpage

import androidx.compose.animation.core.LinearEasing
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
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

/** The numbers of the "Cover haze" settings. */
@Immutable
internal class AlbumHaze(
    val height: Dp,
    val blur: Dp,
    val softStart: Dp,
    val strength: Float,
    val full: Float,
    val tint: Float,
)

/** null = the haze is switched off. */
internal fun albumHazeOf(values: Map<AlbumPageOpt, Float>): AlbumHaze? {
    if (values.getValue(AlbumPageOpt.HazeOn) < 0.5f) return null
    return AlbumHaze(
        height = values.getValue(AlbumPageOpt.HazeHeight).dp,
        blur = values.getValue(AlbumPageOpt.HazeBlur).dp,
        softStart = values.getValue(AlbumPageOpt.HazeOverlap).dp,
        strength = values.getValue(AlbumPageOpt.HazeStrength) / 100f,
        full = values.getValue(AlbumPageOpt.HazeSolid) / 100f,
        tint = values.getValue(AlbumPageOpt.HazeTint) / 100f,
    )
}

/**
 * The haze of the cover, made with the same Haze v2 blur engine as the top and bottom bars
 * (progressive blur plus a tint of the page background). The cover is the Haze source ([state]); this
 * layer sits on the bottom part of the cover and the blur grows from nothing at its top to the
 * full blur, while the cover turns into the page background, so the cover melts into the page.
 * The page gives this layer its size: the full width, and the bottom [AlbumHaze.height] of the cover.
 *
 * Without blur support (before Android 12) Haze draws only the tint, so the fade still works.
 */
@Composable
internal fun AlbumPageHaze(
    state: HazeState,
    haze: AlbumHaze,
    modifier: Modifier = Modifier,
) {
    val background = MaterialTheme.colorScheme.background
    val density = LocalDensity.current
    BoxWithConstraints(modifier.fillMaxSize()) {
        val heightPx = constraints.maxHeight.toFloat()
        val style =
            remember(haze, background, heightPx, density) {
                val start = with(density) { haze.softStart.toPx() }.coerceIn(0f, heightPx)
                val full = (heightPx * haze.full).coerceAtLeast(start + 1f)
                val gradient =
                    HazeProgressive.verticalGradient(
                        easing = LinearEasing,
                        startY = start,
                        startIntensity = 0f,
                        endY = full,
                        endIntensity = haze.strength,
                    )
                HazeBlurStyle {
                    blurRadius(maxOf(haze.blur, 1.dp))
                    noiseFactor(0f)
                    backgroundColor(Color.Transparent)
                    colorEffects(listOf(HazeColorEffect.tint(background.copy(alpha = haze.tint))))
                    fallbackColorEffect(HazeColorEffect.tint(background.copy(alpha = 0.8f)))
                    progressive(gradient)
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
