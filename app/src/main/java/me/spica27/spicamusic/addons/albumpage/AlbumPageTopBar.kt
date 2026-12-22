@file:OptIn(ExperimentalHazeApi::class)

package me.spica27.spicamusic.addons.albumpage

import androidx.compose.animation.core.LinearEasing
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.stringPreferencesKey
import dev.chrisbanes.haze.ExperimentalHazeApi
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazePerformanceMode
import dev.chrisbanes.haze.HazeProgressive
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.blur.HazeBlurStyle
import dev.chrisbanes.haze.blur.HazeColorEffect
import dev.chrisbanes.haze.blur.hazeBlur
import me.spica27.spicamusic.addons.core.collectWarm
import me.spica27.spicamusic.core.preferences.PreferencesManager
import org.koin.compose.koinInject

// The Render quality of the Haze bars (Main screen UI menu), so this blur follows the same setting.
private val QualityKey = stringPreferencesKey("haze_bars_quality")
private val QualityScaleKey = stringPreferencesKey("haze_bars_quality_scale")
private const val QualityBalanced = 1
private const val QualityPerformance = 2
private const val QualityCustom = 3
private const val DefaultScale = 45f

@Composable
private fun rememberBlurMode(): HazePerformanceMode {
    val prefs = koinInject<PreferencesManager>()
    val quality by remember { prefs.getFloat(QualityKey, 0f) }.collectWarm(QualityKey.name, 0f)
    val scale by remember { prefs.getFloat(QualityScaleKey, DefaultScale) }.collectWarm(QualityScaleKey.name, DefaultScale)
    return when (quality.toInt()) {
        QualityBalanced -> HazePerformanceMode.Balanced
        QualityPerformance -> HazePerformanceMode.Performance
        QualityCustom -> HazePerformanceMode.Fixed(scale / 100f)
        else -> HazePerformanceMode.Quality
    }
}

/**
 * The top bar of the album page, as the artist page of Mochy does it: at rest nothing is drawn.
 * Once the title block has scrolled under the top, [morph] (a spring from 0 to 1) fades in a
 * progressive Haze v2 blur from the top edge with the album title and artist in it.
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

    val density = LocalDensity.current
    val background = MaterialTheme.colorScheme.background
    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val blur = values.getValue(AlbumPageOpt.TopBarBlur)
    val tint = values.getValue(AlbumPageOpt.TopBarTint) / 100f
    val frostHeight = statusTop + values.getValue(AlbumPageOpt.TopBarHeight).dp
    val titleSize = values.getValue(AlbumPageOpt.TopBarTitleSize)
    val artistSize = values.getValue(AlbumPageOpt.TopBarArtistSize)
    val showArtist = values.getValue(AlbumPageOpt.TopBarShowArtist) >= 0.5f
    val heightPx = with(density) { frostHeight.toPx() }.coerceAtLeast(1f)
    val mode = rememberBlurMode()
    val style =
        remember(blur, heightPx, background) {
            HazeBlurStyle {
                blurRadius(maxOf(blur, 1f).dp)
                noiseFactor(0f)
                backgroundColor(Color.Transparent)
                colorEffects(listOf(HazeColorEffect.tint(Color.Transparent)))
                fallbackColorEffect(HazeColorEffect.tint(background.copy(alpha = 0.8f)))
                progressive(
                    HazeProgressive.verticalGradient(
                        easing = LinearEasing,
                        startY = 0f,
                        startIntensity = 1f,
                        endY = heightPx,
                        endIntensity = 0f,
                    ),
                )
            }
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
            Box(
                Modifier
                    .matchParentSize()
                    .hazeBlur(input = HazeInput.Sources(state), style = style, performanceMode = mode),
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
