// SPDX-License-Identifier: GPL-3.0-only
package me.spica27.spicamusic.engine

import com.lastwave.app.playback.LoudnessSettings
import kotlinx.coroutines.flow.MutableStateFlow

/** The user's choices from Add-ons > Audio features. Written by the app, read by the audio thread. */
object EngineSwitch {
    /** LastWave loudness choice, read by its LoudnessStage. */
    val loudness = MutableStateFlow(LoudnessSettings())

    data class State(
        val engine: Boolean = false,
        val equalizer: Boolean = true,
        val clarity: Boolean = false,
        val eqEnabled: Boolean = false,
        /** LastWave 15-band gains in dB. */
        val eqGains: List<Float> = List(15) { 0f },
        /** LastWave ClarityPresets index. */
        val clarityPreset: Int = 0,
        /** Float output; takes effect when the sink is next configured. */
        val hiRes: Boolean = true,
    )

    @Volatile
    var state = State()
}
