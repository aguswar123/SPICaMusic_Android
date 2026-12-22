@file:OptIn(ExperimentalHazeApi::class)

package me.spica27.spicamusic.addons.albumpage

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.ExperimentalHazeApi
import dev.chrisbanes.haze.HazePerformanceMode
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import me.spica27.spicamusic.addons.mainscreen.HazeBand
import me.spica27.spicamusic.addons.mainscreen.HazeValues
import kotlin.math.roundToInt

/**
 * The "Cover blur" settings as the page needs them. [top] and [down] are measured from the top of
 * the cover, the blur may end below the cover (behind the song list).
 */
@Immutable
internal class AlbumCoverBlur(
    val top: Dp,
    val down: Dp,
    val band: HazeValues,
    val mode: HazePerformanceMode,
)

/** null = the cover blur is switched off. */
@Composable
internal fun rememberAlbumCoverBlur(values: Map<AlbumPageOpt, Float>): AlbumCoverBlur? {
    val on = values.getValue(AlbumPageOpt.CoverBlurOn) >= 0.5f
    val top = values.getValue(AlbumPageOpt.CoverBlurTop)
    val down = values.getValue(AlbumPageOpt.CoverBlurDown)
    val blur = values.getValue(AlbumPageOpt.CoverBlurAmount)
    val tint = values.getValue(AlbumPageOpt.CoverBlurTint)
    val noise = values.getValue(AlbumPageOpt.CoverBlurNoise)
    val progressive = values.getValue(AlbumPageOpt.CoverBlurProgressive) >= 0.5f
    val start = values.getValue(AlbumPageOpt.CoverBlurStart)
    val end = values.getValue(AlbumPageOpt.CoverBlurEnd)
    val quality = values.getValue(AlbumPageOpt.CoverBlurQuality).roundToInt()
    val scale = values.getValue(AlbumPageOpt.CoverBlurScale)
    // The cover blur has its own blur and quality settings, they do not follow the Main screen UI ones.
    val mode =
        remember(quality, scale) {
            when (quality) {
                1 -> HazePerformanceMode.Balanced
                2 -> HazePerformanceMode.Performance
                3 -> HazePerformanceMode.Fixed(scale / 100f)
                else -> HazePerformanceMode.Quality
            }
        }
    return remember(on, top, down, blur, tint, noise, progressive, start, end, mode) {
        if (!on) {
            null
        } else {
            AlbumCoverBlur(
                top = top.dp,
                down = down.dp,
                band =
                    HazeValues(
                        enabled = true,
                        blur = blur,
                        tint = tint,
                        noise = noise,
                        height = 0f,
                        progressive = progressive,
                        start = start,
                        end = end,
                    ),
                mode = mode,
            )
        }
    }
}

/**
 * The page background under the cover, down to the end of the blur. It is a Haze source with the
 * page background inside it (as the Main screen does), so the blur mixes the cover with the
 * background and the blurred copy is solid. The song list is drawn above it and stays sharp.
 */
@Composable
internal fun AlbumCoverBlurFill(state: HazeState) {
    Box(
        Modifier
            .fillMaxSize()
            .hazeSource(state)
            .background(MaterialTheme.colorScheme.background),
    )
}

/**
 * The blur layer: a progressive Haze V2 band, no blur at the top of it and the full blur at its bottom.
 * Haze does not count the output of a blur as source content, so while the top bar is showing
 * ([barState] is not null) the band is also a source of the top bar's state, one layer above the page.
 * The top bar then blurs the cover as it is on screen (blurred), not the raw cover under it.
 * The band is opaque, so the title block and the song rows are sources one layer higher (zIndex 2),
 * the order they are drawn in on screen.
 */
@Composable
internal fun AlbumCoverBlurBand(
    state: HazeState,
    blur: AlbumCoverBlur,
    barState: HazeState? = null,
) {
    HazeBand(
        state = state,
        v = blur.band,
        chrome = MaterialTheme.colorScheme.background,
        base = (blur.down - blur.top).coerceAtLeast(0.dp),
        top = false,
        mode = blur.mode,
        modifier = if (barState != null) Modifier.hazeSource(barState, zIndex = 1f) else Modifier,
    )
}
