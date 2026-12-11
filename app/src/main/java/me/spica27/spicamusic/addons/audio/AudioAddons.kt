package me.spica27.spicamusic.addons.audio

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import android.content.Context
import com.lastwave.app.data.local.EqualizerPreferences
import com.lastwave.app.playback.LoudnessPrefs
import me.spica27.spicamusic.R
import me.spica27.spicamusic.addons.core.Addon
import me.spica27.spicamusic.addons.core.AddonManager
import me.spica27.spicamusic.core.preferences.AddonPreferences
import me.spica27.spicamusic.core.preferences.PreferencesManager
import me.spica27.spicamusic.engine.EngineSwitch

enum class AudioAddon(
    override val id: String,
    override val titleRes: Int,
    override val descriptionRes: Int,
    override val defaultEnabled: Boolean = false,
) : Addon {
    ENGINE("cpp_engine", R.string.audio_engine, R.string.audio_engine_desc),
    CLARITY("clarity", R.string.audio_clarity, R.string.audio_clarity_desc, true),
    HIRES("cpp_hires", R.string.audio_hires, R.string.audio_hires_desc, true),
    EQUALIZER("cpp_eq", R.string.audio_eq, R.string.audio_eq_desc, true),
}

/** Keeps the player's [EngineSwitch] in step with the stored switches, also without any UI. */
fun startAudioAddons(
    preferences: PreferencesManager,
    equalizer: EqualizerPreferences,
    context: Context,
    loudness: LoudnessPrefs,
    scope: CoroutineScope,
) {
    val manager = AddonManager(AddonPreferences(preferences))
    scope.launch { loudness.settings.collect { EngineSwitch.loudness.value = it } }
    scope.launch {
        combine(
            manager.isActive(AudioAddon.ENGINE),
            manager.isActive(AudioAddon.EQUALIZER),
            manager.isActive(AudioAddon.CLARITY),
            equalizer.settings,
            context.clarityPreset(),
        ) { engine, useCppEq, clarity, eq, preset ->
            EngineSwitch.State(engine, useCppEq, clarity, eq.enabled, eq.gainsDb, preset)
        }
            .combine(manager.isActive(AudioAddon.HIRES)) { state, hiRes -> state.copy(hiRes = hiRes) }
            .collect { EngineSwitch.state = it }
    }
}
