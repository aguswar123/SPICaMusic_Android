@file:OptIn(ExperimentalHazeApi::class)

package me.spica27.spicamusic.addons.albumpage

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt
import dev.chrisbanes.haze.ExperimentalHazeApi
import dev.chrisbanes.haze.HazePerformanceMode
import dev.chrisbanes.haze.HazeState
import me.spica27.spicamusic.addons.mainscreen.HazeBand
import me.spica27.spicamusic.addons.mainscreen.HazeValues

/**
 * The top bar of the album page, as the artist page of Mochy does it: at rest nothing is drawn.
 * Once the title block has scrolled under the top, [morph] (a spring from 0 to 1) fades in a
 * progressive blur from the top edge, made by the Haze V2 band of the Main screen UI with this top bar's
 * own settings, with the album title and artist in it.
 * [state] is the Haze source that the page list marks.
 */
@Composable
internal fun AlbumPageTopBar(
    state: HazeState,
    values: Map<AlbumPageOpt, Float>,
    morph: () -> Float,
    title: String,
    artist: String,
) {
    val showChrome by remember { derivedStateOf { morph() > 0.01f } }
    if (!showChrome) return

    val background = MaterialTheme.colorScheme.background
    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val blur = values.getValue(AlbumPageOpt.TopBarBlur)
    val frostHeight = statusTop + values.getValue(AlbumPageOpt.TopBarHeight).dp
    val titleSize = values.getValue(AlbumPageOpt.TopBarTitleSize)
    val artistSize = values.getValue(AlbumPageOpt.TopBarArtistSize)
    val showArtist = values.getValue(AlbumPageOpt.TopBarShowArtist) >= 0.5f
    val tint = values.getValue(AlbumPageOpt.TopBarTint)
    val noise = values.getValue(AlbumPageOpt.TopBarNoise)
    val progressive = values.getValue(AlbumPageOpt.TopBarProgressive) >= 0.5f
    val start = values.getValue(AlbumPageOpt.TopBarStart)
    val end = values.getValue(AlbumPageOpt.TopBarEnd)
    val scale = values.getValue(AlbumPageOpt.TopBarScale)
    // The top bar has its own blur and quality settings, they do not follow the Main screen UI ones.
    val mode =
        when (values.getValue(AlbumPageOpt.TopBarQuality).roundToInt()) {
            1 -> HazePerformanceMode.Balanced
            2 -> HazePerformanceMode.Performance
            3 -> HazePerformanceMode.Fixed(scale / 100f)
            else -> HazePerformanceMode.Quality
        }
    // The blur is the Haze V2 band of the Main screen UI, with the values of this top bar.
    val band =
        remember(blur, tint, noise, progressive, start, end) {
            HazeValues(
                enabled = true,
                blur = blur,
                tint = tint,
                noise = noise,
                height = 0f,
                progressive = progressive,
                start = start,
                end = end,
            )
        }

    Box(Modifier.fillMaxWidth()) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(frostHeight)
                .graphicsLayer { alpha = morph().coerceIn(0f, 1f) },
        ) {
            HazeBand(
                state = state,
                v = band,
                chrome = background,
                base = frostHeight,
                top = true,
                mode = mode,
                modifier = Modifier,
            )
        }
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(top = statusTop + 6.dp)
                    .height(47.dp)
                    .padding(horizontal = 24.dp)
                    .graphicsLayer {
                        val m = morph()
                        alpha = m.coerceIn(0f, 1f)
                        translationY = 10.dp.toPx() * (1f - m)
                    },
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                text = title,
                fontSize = titleSize.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = MaterialTheme.colorScheme.onBackground,
            )
            if (showArtist) {
                Text(
                    text = artist,
                    fontSize = artistSize.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f),
                )
            }
        }
    }
}
