package me.spica27.spicamusic.addons.colorfulx

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private const val BAR_FADE_MS = 300

/** [target], fading over from the color before it. */
@Composable
internal fun fadeColor(target: Color): Color = animateColorAsState(target, tween(BAR_FADE_MS), label = "barColor").value

/** The colors of the scheme that the bottom bar and mini player draw with, each fading. */
@Composable
internal fun ColorScheme.faded(): ColorScheme =
    copy(
        primary = fadeColor(primary),
        background = fadeColor(background),
        surface = fadeColor(surface),
        surfaceContainerHigh = fadeColor(surfaceContainerHigh),
        onSurface = fadeColor(onSurface),
        onSurfaceVariant = fadeColor(onSurfaceVariant),
    )
