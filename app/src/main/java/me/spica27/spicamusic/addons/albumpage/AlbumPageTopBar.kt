@file:OptIn(ExperimentalHazeApi::class)

package me.spica27.spicamusic.addons.albumpage

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.statusBars
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.ExperimentalHazeApi
import me.spica27.spicamusic.addons.mainscreen.HazeBand
import me.spica27.spicamusic.addons.mainscreen.HazeBars
import me.spica27.spicamusic.addons.mainscreen.performanceMode
import kotlin.math.roundToInt

/** Same curve as the cover's scroll blur. [scrolled] and [coverHeight] are in pixels. */
internal fun albumTopBarProgress(
    scrolled: Float,
    coverHeight: Float,
): Float {
    if (coverHeight <= 0f) return 0f
    val t = ((scrolled / coverHeight - BLUR_FROM) / (BLUR_FULL - BLUR_FROM)).coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

/**
 * The album / artist page top bar and its title. It is part of the page, so it moves with it.
 * [bars] must be the page's own, with the page content as its source. It uses the Main screen top
 * blur settings; while that blur is off it is a plain background that fades in.
 */
@Composable
internal fun AlbumPageTopBar(
    bars: HazeBars,
    barHeight: Float,
    dock: AlbumTitleDock,
    progress: () -> Float,
) {
    val latest by rememberUpdatedState(progress)
    // In small steps, so the blur style is not rebuilt for every pixel.
    val t by remember { derivedStateOf { (latest() * 50f).roundToInt() / 50f } }
    Box(Modifier.fillMaxSize()) {
        if (t > 0f) {
            val chrome = MaterialTheme.colorScheme.background
            val height = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + barHeight.dp
            val modifier = Modifier.align(Alignment.TopCenter)
            if (bars.active && bars.top.enabled) {
                val values =
                    remember(bars.top, t) {
                        // The height comes from the album page setting.
                        bars.top.copy(blur = bars.top.blur * t, tint = bars.top.tint * t, noise = bars.top.noise * t, height = 0f)
                    }
                HazeBand(
                    bars.state,
                    values,
                    chrome,
                    height,
                    true,
                    bars.performanceMode(),
                    // Fades in at the start, as the smallest blur radius is not zero.
                    modifier.graphicsLayer { alpha = (t / 0.15f).coerceAtMost(1f) },
                )
            } else {
                Box(modifier.fillMaxWidth().height(height).graphicsLayer { alpha = t }.background(chrome))
            }
        }
        AlbumTitleInBar(dock)
    }
}
