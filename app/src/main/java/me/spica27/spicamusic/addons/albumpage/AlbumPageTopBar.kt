@file:OptIn(ExperimentalHazeApi::class)

package me.spica27.spicamusic.addons.albumpage

import androidx.compose.foundation.background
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.chrisbanes.haze.ExperimentalHazeApi
import dev.chrisbanes.haze.HazeState
import me.spica27.spicamusic.addons.mainscreen.HazeBand
import me.spica27.spicamusic.addons.mainscreen.HazeValues
import me.spica27.spicamusic.addons.mainscreen.rememberHazeQualityMode

/**
 * The top bar of the album page, as the artist page of Mochy does it: at rest nothing is drawn.
 * Once the title block has scrolled under the top, [morph] (a spring from 0 to 1) fades in a
 * progressive blur from the top edge, made by the Haze V2 band of the Main screen UI (with its Haze quality setting), with the album title and artist in it.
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
    val tint = values.getValue(AlbumPageOpt.TopBarTint) / 100f
    val frostHeight = statusTop + values.getValue(AlbumPageOpt.TopBarHeight).dp
    val titleSize = values.getValue(AlbumPageOpt.TopBarTitleSize)
    val artistSize = values.getValue(AlbumPageOpt.TopBarArtistSize)
    val showArtist = values.getValue(AlbumPageOpt.TopBarShowArtist) >= 0.5f
    val mode = rememberHazeQualityMode()
    // The blur is the Haze V2 band of the Main screen UI (same engine, same Haze quality setting).
    val band =
        remember(blur) {
            HazeValues(
                enabled = true,
                blur = blur,
                tint = 0f,
                noise = 0f,
                height = 0f,
                progressive = true,
                start = 0f,
                end = 100f,
            )
        }

    Box(Modifier.fillMaxWidth()) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(frostHeight)
                .graphicsLayer { alpha = morph().coerceIn(0f, 1f) },
        ) {
            // The page colour under the blur, solid at the top and gone at the bottom, so the
            // list text under the bar is hidden and no edge shows.
            Box(
                Modifier
                    .matchParentSize()
                    .background(
                        Brush.verticalGradient(
                            0f to background,
                            0.55f to background,
                            1f to background.copy(alpha = 0f),
                        ),
                    ),
            )
            HazeBand(
                state = state,
                v = band,
                chrome = background,
                base = frostHeight,
                top = true,
                mode = mode,
                modifier = Modifier,
            )
            Box(
                Modifier
                    .matchParentSize()
                    .background(
                        Brush.verticalGradient(
                            0f to background.copy(alpha = tint),
                            1f to background.copy(alpha = 0f),
                        ),
                    ),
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
