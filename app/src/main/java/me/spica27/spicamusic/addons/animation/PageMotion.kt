package me.spica27.spicamusic.addons.animation

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue

/** Tells heavy effects (glass, moving gradients) to rest while pages open or close. */
internal object PageMotion {
    var running by mutableIntStateOf(0)

    val moving: Boolean get() = running > 0
}
