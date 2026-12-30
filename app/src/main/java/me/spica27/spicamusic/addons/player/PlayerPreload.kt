package me.spica27.spicamusic.addons.player

import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.layout
import kotlinx.coroutines.delay

/*
 * The full player is built before it is needed and kept while it is hidden, so that nothing big
 * has to be built while it is moving.
 */

/** False while the player is built but hidden. Work that only matters on screen stops then. */
internal val LocalPlayerLive = compositionLocalOf { true }

/** True a moment after the app's screen is up, so that building ahead does not slow the start. */
@Composable
internal fun rememberPreloadReady(): Boolean {
    val ready by produceState(false) {
        delay(800)
        value = true
    }
    return ready
}

/** Measured (so it is built) but not placed: not drawn, not touched, not read out. */
internal fun Modifier.placedWhen(shown: () -> Boolean): Modifier =
    layout { measurable, constraints ->
        val placeable = measurable.measure(constraints)
        layout(placeable.width, placeable.height) {
            if (shown()) placeable.place(0, 0)
        }
    }

/** Where the mini player's parts are. */
internal class MiniAnchors(
    val pill: Rect,
    val art: Rect,
    val title: Rect,
    val artist: Rect,
    val play: Rect,
    val next: Rect,
)

internal fun MochyPlayerState.anchors() = MiniAnchors(pill, art, title, artist, play, next)
