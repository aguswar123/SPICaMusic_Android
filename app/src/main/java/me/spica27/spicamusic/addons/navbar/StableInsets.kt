@file:OptIn(ExperimentalLayoutApi::class)

package me.spica27.spicamusic.addons.navbar

import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBarsIgnoringVisibility
import androidx.compose.foundation.layout.systemBarsIgnoringVisibility
import androidx.compose.foundation.layout.union
import androidx.compose.runtime.Composable

/**
 * The navigation bar space, even while the bar is hidden (Hide navigation bar add-on).
 * With the bar visible it is the same as the normal navigation bar inset, so nothing changes.
 * The bottom bar, mini player and haze use it, so they stay where they are when the bar hides.
 */
val StableNavigationBars: WindowInsets
    @Composable get() = WindowInsets.navigationBarsIgnoringVisibility

/** Same as safeDrawing, but the system bars count even while hidden. */
val StableSafeDrawing: WindowInsets
    @Composable get() = WindowInsets.systemBarsIgnoringVisibility.union(WindowInsets.ime).union(WindowInsets.displayCutout)
