package me.spica27.spicamusic.addons.animation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue

/** True while a page is still opening for the first time or again. Set by [OldEngine]. */
internal val LocalPageArriving = compositionLocalOf { false }

/**
 * False until this page has finished opening, then true for as long as it is on the back stack,
 * so coming back to it shows everything at once. Heavy parts of a page wait for this.
 */
@Composable
internal fun rememberPageLanded(): Boolean {
    val arriving = LocalPageArriving.current
    var landed by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(arriving) {
        if (!arriving) landed = true
    }
    return landed || !arriving
}
