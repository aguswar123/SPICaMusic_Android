// SPDX-License-Identifier: GPL-3.0-only
package me.spica27.spicamusic.engine

/** The user's choices from Add-ons > Audio features. Written by the app, read by the audio thread. */
object EngineSwitch {
    data class State(
        val engine: Boolean = false,
        val equalizer: Boolean = true,
        val clarity: Boolean = false,
    )

    @Volatile
    var state = State()
}
