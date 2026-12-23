@file:OptIn(ExperimentalHazeApi::class)

package me.spica27.spicamusic.addons.albumpage

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.statusBars
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.ExperimentalHazeApi
import me.spica27.spicamusic.addons.mainscreen.HazeBand
import me.spica27.spicamusic.addons.mainscreen.HazeBars
import me.spica27.spicamusic.addons.mainscreen.performanceMode
import kotlin.math.roundToInt

/** What an album page tells the top bar. [progress] is 0 (at rest) to 1 (fully blurred). */
private class AlbumTopBarEntry(
    val height: Float,
    val progress: () -> Float,
    val dock: () -> AlbumTitleDock,
)

// The pages on screen, by album. The bar is drawn outside the pages, so it looks them up here.
private val entries = mutableStateMapOf<Long, AlbumTopBarEntry>()

/** Same curve as the cover's scroll blur. [scrolled] and [coverHeight] are in pixels. */
internal fun albumTopBarProgress(
    scrolled: Float,
    coverHeight: Float,
): Float {
    if (coverHeight <= 0f) return 0f
    val t = ((scrolled / coverHeight - BLUR_FROM) / (BLUR_FULL - BLUR_FROM)).coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

/** Called by the album page: shows the top bar for [albumId] while the page is there. */
@Composable
internal fun AlbumPageTopBarLink(
    albumId: Long,
    height: Float,
    dock: AlbumTitleDock,
    progress: () -> Float,
) {
    val latest by rememberUpdatedState(progress)
    val latestDock by rememberUpdatedState(dock)
    DisposableEffect(albumId, height) {
        val entry = AlbumTopBarEntry(height, { latest() }, { latestDock })
        entries[albumId] = entry
        onDispose { if (entries[albumId] === entry) entries.remove(albumId) }
    }
}

/**
 * The album page top bar, drawn with the other app bars, outside the pages (as the Main screen top
 * bar is), so it blurs whatever is under it. It uses the Main screen top blur settings; while that
 * blur is off it is a plain background that fades in.
 */
@Composable
internal fun AlbumPageTopBar(
    bars: HazeBars,
    albumId: Long,
    modifier: Modifier = Modifier,
) {
    val entry = entries[albumId] ?: return
    // In small steps, so the blur style is not rebuilt for every pixel.
    val t by remember(entry) { derivedStateOf { (entry.progress() * 50f).roundToInt() / 50f } }
    if (t <= 0f) return
    val chrome = MaterialTheme.colorScheme.background
    val height = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + entry.height.dp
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

/** The title and artist in the bar. */
@Composable
internal fun AlbumPageTopTitle(albumId: Long) {
    val entry = entries[albumId] ?: return
    AlbumTitleInBar(entry.dock())
}
