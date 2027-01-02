package me.spica27.spicamusic.addons.ai

import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import me.spica27.spicamusic.core.preferences.PreferencesManager

/** The AutoMix options of Coda, with the same defaults and ranges. Times are in seconds. */
internal data class AutoMixSettings(
    val mode: Int = SMART,
    val transitionBars: Int = 8,
    val tailCutBars: Int = 4,
    val fixedSeconds: Float = 8f,
    val prepareSeconds: Float = 90f,
    val fadeCurve: Int = EQUAL_POWER,
    val tempoMatching: Boolean = true,
    val maxTempoPercent: Float = 5f,
    val skipQuietOpening: Boolean = true,
    val minConfidence: Float = 0.42f,
    val fallback: Int = FALLBACK_CROSSFADE,
) {
    companion object {
        const val SMART = 0
        const val FIXED = 1

        const val EQUAL_POWER = 0
        const val SMOOTH = 1
        const val LINEAR = 2

        const val FALLBACK_CROSSFADE = 0
        const val FALLBACK_SHORT = 1
        const val FALLBACK_NORMAL = 2

        val FixedRange = 3f..20f
        val PrepareRange = 30f..180f
        val TempoRange = 1f..8f
        val ConfidenceRange = 0.2f..0.8f
    }
}

/** Saves the AutoMix options in the app's DataStore (keys start with "automix_"). */
internal class AutoMixStore(
    private val prefs: PreferencesManager,
) {
    private val d = AutoMixSettings()

    val flow: Flow<AutoMixSettings> =
        combine(
            listOf<Flow<Any>>(
                prefs.getInt(MODE, d.mode),
                prefs.getInt(BARS, d.transitionBars),
                prefs.getInt(TAIL, d.tailCutBars),
                prefs.getFloat(FIXED, d.fixedSeconds),
                prefs.getFloat(PREPARE, d.prepareSeconds),
                prefs.getInt(CURVE, d.fadeCurve),
                prefs.getBoolean(TEMPO, d.tempoMatching),
                prefs.getFloat(MAX_TEMPO, d.maxTempoPercent),
                prefs.getBoolean(SKIP_QUIET, d.skipQuietOpening),
                prefs.getFloat(CONFIDENCE, d.minConfidence),
                prefs.getInt(FALLBACK, d.fallback),
            ),
        ) { v ->
            AutoMixSettings(
                mode = v[0] as Int,
                transitionBars = v[1] as Int,
                tailCutBars = v[2] as Int,
                fixedSeconds = (v[3] as Float).coerceIn(AutoMixSettings.FixedRange),
                prepareSeconds = (v[4] as Float).coerceIn(AutoMixSettings.PrepareRange),
                fadeCurve = v[5] as Int,
                tempoMatching = v[6] as Boolean,
                maxTempoPercent = (v[7] as Float).coerceIn(AutoMixSettings.TempoRange),
                skipQuietOpening = v[8] as Boolean,
                minConfidence = (v[9] as Float).coerceIn(AutoMixSettings.ConfidenceRange),
                fallback = v[10] as Int,
            )
        }.distinctUntilChanged()

    suspend fun save(s: AutoMixSettings) {
        prefs.setInt(MODE, s.mode)
        prefs.setInt(BARS, s.transitionBars)
        prefs.setInt(TAIL, s.tailCutBars)
        prefs.setFloat(FIXED, s.fixedSeconds)
        prefs.setFloat(PREPARE, s.prepareSeconds)
        prefs.setInt(CURVE, s.fadeCurve)
        prefs.setBoolean(TEMPO, s.tempoMatching)
        prefs.setFloat(MAX_TEMPO, s.maxTempoPercent)
        prefs.setBoolean(SKIP_QUIET, s.skipQuietOpening)
        prefs.setFloat(CONFIDENCE, s.minConfidence)
        prefs.setInt(FALLBACK, s.fallback)
    }

    private companion object {
        val MODE = intPreferencesKey("automix_mode")
        val BARS = intPreferencesKey("automix_transition_bars")
        val TAIL = intPreferencesKey("automix_tail_cut_bars")
        val FIXED = stringPreferencesKey("automix_fixed_seconds")
        val PREPARE = stringPreferencesKey("automix_prepare_seconds")
        val CURVE = intPreferencesKey("automix_fade_curve")
        val TEMPO = booleanPreferencesKey("automix_tempo_matching")
        val MAX_TEMPO = stringPreferencesKey("automix_max_tempo_percent")
        val SKIP_QUIET = booleanPreferencesKey("automix_skip_quiet_opening")
        val CONFIDENCE = stringPreferencesKey("automix_min_confidence")
        val FALLBACK = intPreferencesKey("automix_fallback")
    }
}
