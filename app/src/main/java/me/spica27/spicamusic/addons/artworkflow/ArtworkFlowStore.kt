// SPDX-License-Identifier: AGPL-3.0-or-later
package me.spica27.spicamusic.addons.artworkflow

import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import me.spica27.spicamusic.core.preferences.PreferencesManager

/** Saves the Artwork flow options in the app's DataStore (keys start with "artworkflow_"). */
internal class ArtworkFlowStore(
    private val prefs: PreferencesManager,
) {
    private val d = ArtworkFlowSettings()

    val flow: Flow<ArtworkFlowSettings> =
        combine(
            listOf<Flow<Any>>(
                prefs.getFloat(SPEED, d.speed),
                prefs.getFloat(FADE, d.fadeSeconds),
                prefs.getBoolean(REDUCED, d.followReducedMotion),
                prefs.getInt(MAX_SIDE, d.maxSide),
                prefs.getInt(FRAME_RATE, d.frameRate),
                prefs.getBoolean(BATTERY, d.batterySaver),
            ),
        ) { v ->
            ArtworkFlowSettings(
                speed = (v[0] as Float).coerceIn(ArtworkFlowSettings.SpeedRange),
                fadeSeconds = (v[1] as Float).coerceIn(ArtworkFlowSettings.FadeRange),
                followReducedMotion = v[2] as Boolean,
                maxSide = (v[3] as Int).takeIf { it in ArtworkFlowSettings.MaxSides } ?: d.maxSide,
                frameRate = (v[4] as Int).takeIf { it in ArtworkFlowSettings.FrameRates } ?: d.frameRate,
                batterySaver = v[5] as Boolean,
            )
        }.distinctUntilChanged()

    suspend fun save(settings: ArtworkFlowSettings) {
        prefs.setFloat(SPEED, settings.speed)
        prefs.setFloat(FADE, settings.fadeSeconds)
        prefs.setBoolean(REDUCED, settings.followReducedMotion)
        prefs.setInt(MAX_SIDE, settings.maxSide)
        prefs.setInt(FRAME_RATE, settings.frameRate)
        prefs.setBoolean(BATTERY, settings.batterySaver)
    }

    private companion object {
        val SPEED = stringPreferencesKey("artworkflow_speed")
        val FADE = stringPreferencesKey("artworkflow_fade_seconds")
        val REDUCED = booleanPreferencesKey("artworkflow_follow_reduced_motion")
        val MAX_SIDE = intPreferencesKey("artworkflow_max_side")
        val FRAME_RATE = intPreferencesKey("artworkflow_frame_rate")
        val BATTERY = booleanPreferencesKey("artworkflow_battery_saver")
    }
}
