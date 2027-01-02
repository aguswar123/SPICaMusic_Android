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
                prefs.getFloat(WARP, d.warp),
                prefs.getFloat(SATURATION, d.saturation),
                prefs.getFloat(BRIGHTNESS, d.brightness),
                prefs.getFloat(FLOATING, d.floatingCover),
                prefs.getInt(THEME, d.theme),
                prefs.getInt(CONTRAST, d.contrast),
                prefs.getBoolean(APPLY_PLAYER, d.applyPlayer),
                prefs.getBoolean(MUSIC, d.music),
                prefs.getFloat(MUSIC_STRENGTH, d.musicStrength),
                prefs.getFloat(KICK, d.kickStrength),
                prefs.getFloat(MELODY, d.melodyStrength),
                prefs.getInt(REACT_TO, d.reactTo),
                prefs.getBoolean(FROST, d.frost),
                prefs.getFloat(FROST_TEXTURE, d.frostTexture),
                prefs.getFloat(FROST_SIZE, d.frostSize),
                prefs.getInt(FROST_STYLE, d.frostStyle),
                prefs.getFloat(FROST_HAZE, d.frostHaze),
            ),
        ) { v ->
            ArtworkFlowSettings(
                speed = (v[0] as Float).coerceIn(ArtworkFlowSettings.SpeedRange),
                fadeSeconds = (v[1] as Float).coerceIn(ArtworkFlowSettings.FadeRange),
                followReducedMotion = v[2] as Boolean,
                maxSide = (v[3] as Int).coerceIn(ArtworkFlowSettings.MaxSideRange),
                frameRate = (v[4] as Int).coerceIn(ArtworkFlowSettings.FrameRateRange),
                batterySaver = v[5] as Boolean,
                warp = (v[6] as Float).coerceIn(ArtworkFlowSettings.WarpRange),
                saturation = (v[7] as Float).coerceIn(ArtworkFlowSettings.SaturationRange),
                brightness = (v[8] as Float).coerceIn(ArtworkFlowSettings.BrightnessRange),
                floatingCover = (v[9] as Float).coerceIn(ArtworkFlowSettings.FloatingCoverRange),
                theme = v[10] as Int,
                contrast = v[11] as Int,
                applyPlayer = v[12] as Boolean,
                music = v[13] as Boolean,
                musicStrength = (v[14] as Float).coerceIn(ArtworkFlowSettings.MusicRange),
                kickStrength = (v[15] as Float).coerceIn(ArtworkFlowSettings.MusicRange),
                melodyStrength = (v[16] as Float).coerceIn(ArtworkFlowSettings.MusicRange),
                reactTo = v[17] as Int,
                frost = v[18] as Boolean,
                frostTexture = (v[19] as Float).coerceIn(ArtworkFlowSettings.FrostTextureRange),
                frostSize = (v[20] as Float).coerceIn(ArtworkFlowSettings.FrostSizeRange),
                frostStyle = v[21] as Int,
                frostHaze = (v[22] as Float).coerceIn(ArtworkFlowSettings.FrostHazeRange),
            )
        }.distinctUntilChanged()

    suspend fun save(settings: ArtworkFlowSettings) {
        prefs.setFloat(SPEED, settings.speed)
        prefs.setFloat(FADE, settings.fadeSeconds)
        prefs.setBoolean(REDUCED, settings.followReducedMotion)
        prefs.setInt(MAX_SIDE, settings.maxSide)
        prefs.setInt(FRAME_RATE, settings.frameRate)
        prefs.setBoolean(BATTERY, settings.batterySaver)
        prefs.setFloat(WARP, settings.warp)
        prefs.setFloat(SATURATION, settings.saturation)
        prefs.setFloat(BRIGHTNESS, settings.brightness)
        prefs.setFloat(FLOATING, settings.floatingCover)
        prefs.setInt(THEME, settings.theme)
        prefs.setInt(CONTRAST, settings.contrast)
        prefs.setBoolean(APPLY_PLAYER, settings.applyPlayer)
        prefs.setBoolean(MUSIC, settings.music)
        prefs.setFloat(MUSIC_STRENGTH, settings.musicStrength)
        prefs.setFloat(KICK, settings.kickStrength)
        prefs.setFloat(MELODY, settings.melodyStrength)
        prefs.setInt(REACT_TO, settings.reactTo)
        prefs.setBoolean(FROST, settings.frost)
        prefs.setFloat(FROST_TEXTURE, settings.frostTexture)
        prefs.setFloat(FROST_SIZE, settings.frostSize)
        prefs.setInt(FROST_STYLE, settings.frostStyle)
        prefs.setFloat(FROST_HAZE, settings.frostHaze)
    }

    private companion object {
        val SPEED = stringPreferencesKey("artworkflow_speed")
        val FADE = stringPreferencesKey("artworkflow_fade_seconds")
        val REDUCED = booleanPreferencesKey("artworkflow_follow_reduced_motion")
        val MAX_SIDE = intPreferencesKey("artworkflow_max_side")
        val FRAME_RATE = intPreferencesKey("artworkflow_frame_rate")
        val BATTERY = booleanPreferencesKey("artworkflow_battery_saver")
        val WARP = stringPreferencesKey("artworkflow_warp")
        val SATURATION = stringPreferencesKey("artworkflow_saturation")
        val BRIGHTNESS = stringPreferencesKey("artworkflow_brightness")
        val FLOATING = stringPreferencesKey("artworkflow_floating_cover")
        val THEME = intPreferencesKey("artworkflow_theme")
        val CONTRAST = intPreferencesKey("artworkflow_contrast")
        val APPLY_PLAYER = booleanPreferencesKey("artworkflow_apply_player")
        val MUSIC = booleanPreferencesKey("artworkflow_music")
        val MUSIC_STRENGTH = stringPreferencesKey("artworkflow_music_strength")
        val KICK = stringPreferencesKey("artworkflow_kick_strength")
        val MELODY = stringPreferencesKey("artworkflow_melody_strength")
        val REACT_TO = intPreferencesKey("artworkflow_react_to")
        val FROST = booleanPreferencesKey("artworkflow_frost")
        val FROST_TEXTURE = stringPreferencesKey("artworkflow_frost_texture")
        val FROST_SIZE = stringPreferencesKey("artworkflow_frost_size")
        val FROST_STYLE = intPreferencesKey("artworkflow_frost_style")
        val FROST_HAZE = stringPreferencesKey("artworkflow_frost_haze")
    }
}
