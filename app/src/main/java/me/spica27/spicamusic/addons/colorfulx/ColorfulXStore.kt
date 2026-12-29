package me.spica27.spicamusic.addons.colorfulx

import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import me.spica27.spicamusic.core.preferences.PreferencesManager

/** Saves the ColorfulX options in the app's DataStore (keys start with "colorfulx_"). */
internal class ColorfulXStore(
    private val prefs: PreferencesManager,
) {
    private val d = ColorfulXSettings()

    val flow: Flow<ColorfulXSettings> =
        combine(
            listOf<Flow<Any>>(
                prefs.getInt(K_SOURCE, d.source.ordinal),
                prefs.getInt(K_MAX_COLORS, d.maxColors),
                prefs.getFloat(K_SATURATION, d.saturationBoost),
                prefs.getFloat(K_BRIGHTNESS, d.brightnessLimit),
                prefs.getString(K_PRESET, d.presetId),
                prefs.getString(K_CUSTOM, encode(d.customColors)),
                prefs.getFloat(K_SPEED, d.speed),
                prefs.getFloat(K_TRANSITION, d.transitionSpeed),
                prefs.getBoolean(K_REPEATS, d.repeats),
                prefs.getFloat(K_BIAS, d.bias),
                prefs.getFloat(K_POWER, d.power),
                prefs.getFloat(K_NOISE, d.noise),
                prefs.getFloat(K_SCALE, d.renderScale),
                prefs.getInt(K_FRAME_LIMIT, d.frameLimit),
                prefs.getBoolean(K_BATTERY, d.batterySaver),
                prefs.getString(K_ART_TITLE, ""),
                prefs.getString(K_ART_BODY, ""),
                prefs.getString(K_ART_BACKGROUND, ""),
                prefs.getBoolean(K_APPLY_ARTIST, d.applyArtist),
                prefs.getBoolean(K_APPLY_ALBUM, d.applyAlbum),
                prefs.getBoolean(K_APPLY_PLAYER, d.applyPlayer),
            ),
        ) { v ->
            ColorfulXSettings(
                source = ColorfulXSource.entries.getOrElse(v[0] as Int) { d.source },
                maxColors = (v[1] as Int).coerceIn(ColorfulXLimits.maxColors),
                saturationBoost = (v[2] as Float).coerceIn(ColorfulXLimits.saturationBoost),
                brightnessLimit = (v[3] as Float).coerceIn(ColorfulXLimits.brightnessLimit),
                presetId = ColorfulXPreset.fromId(v[4] as String).id,
                customColors = decode(v[5] as String) ?: d.customColors,
                speed = (v[6] as Float).coerceIn(ColorfulXLimits.speed),
                transitionSpeed = (v[7] as Float).coerceIn(ColorfulXLimits.transitionSpeed),
                repeats = v[8] as Boolean,
                bias = (v[9] as Float).coerceIn(ColorfulXLimits.bias),
                power = (v[10] as Float).coerceIn(ColorfulXLimits.power),
                noise = (v[11] as Float).coerceIn(ColorfulXLimits.noise),
                renderScale = (v[12] as Float).coerceIn(ColorfulXLimits.renderScale),
                frameLimit = (v[13] as Int).takeIf { it in ColorfulXLimits.frameLimits } ?: d.frameLimit,
                batterySaver = v[14] as Boolean,
                artTitle = decodeColor(v[15] as String),
                artBody = decodeColor(v[16] as String),
                artBackground = decodeColor(v[17] as String),
                applyArtist = v[18] as Boolean,
                applyAlbum = v[19] as Boolean,
                applyPlayer = v[20] as Boolean,
            )
        }

    /** Writes only the options that differ between [old] and [new]. */
    suspend fun save(
        old: ColorfulXSettings,
        new: ColorfulXSettings,
    ) {
        if (old.source != new.source) prefs.setInt(K_SOURCE, new.source.ordinal)
        if (old.maxColors != new.maxColors) prefs.setInt(K_MAX_COLORS, new.maxColors)
        if (old.saturationBoost != new.saturationBoost) prefs.setFloat(K_SATURATION, new.saturationBoost)
        if (old.brightnessLimit != new.brightnessLimit) prefs.setFloat(K_BRIGHTNESS, new.brightnessLimit)
        if (old.presetId != new.presetId) prefs.setString(K_PRESET, new.presetId)
        if (old.customColors != new.customColors) prefs.setString(K_CUSTOM, encode(new.customColors))
        if (old.speed != new.speed) prefs.setFloat(K_SPEED, new.speed)
        if (old.transitionSpeed != new.transitionSpeed) prefs.setFloat(K_TRANSITION, new.transitionSpeed)
        if (old.repeats != new.repeats) prefs.setBoolean(K_REPEATS, new.repeats)
        if (old.bias != new.bias) prefs.setFloat(K_BIAS, new.bias)
        if (old.power != new.power) prefs.setFloat(K_POWER, new.power)
        if (old.noise != new.noise) prefs.setFloat(K_NOISE, new.noise)
        if (old.renderScale != new.renderScale) prefs.setFloat(K_SCALE, new.renderScale)
        if (old.frameLimit != new.frameLimit) prefs.setInt(K_FRAME_LIMIT, new.frameLimit)
        if (old.batterySaver != new.batterySaver) prefs.setBoolean(K_BATTERY, new.batterySaver)
        if (old.artTitle != new.artTitle) prefs.setString(K_ART_TITLE, encodeColor(new.artTitle))
        if (old.artBody != new.artBody) prefs.setString(K_ART_BODY, encodeColor(new.artBody))
        if (old.artBackground != new.artBackground) prefs.setString(K_ART_BACKGROUND, encodeColor(new.artBackground))
        if (old.applyArtist != new.applyArtist) prefs.setBoolean(K_APPLY_ARTIST, new.applyArtist)
        if (old.applyAlbum != new.applyAlbum) prefs.setBoolean(K_APPLY_ALBUM, new.applyAlbum)
        if (old.applyPlayer != new.applyPlayer) prefs.setBoolean(K_APPLY_PLAYER, new.applyPlayer)
    }

    suspend fun reset(current: ColorfulXSettings) = save(current, d)

    companion object {
        private val K_SOURCE = intPreferencesKey("colorfulx_source")
        private val K_MAX_COLORS = intPreferencesKey("colorfulx_max_colors")
        private val K_SATURATION = stringPreferencesKey("colorfulx_saturation")
        private val K_BRIGHTNESS = stringPreferencesKey("colorfulx_brightness")
        private val K_PRESET = stringPreferencesKey("colorfulx_preset")
        private val K_CUSTOM = stringPreferencesKey("colorfulx_custom")
        private val K_SPEED = stringPreferencesKey("colorfulx_speed")
        private val K_TRANSITION = stringPreferencesKey("colorfulx_transition")
        private val K_REPEATS = booleanPreferencesKey("colorfulx_repeats")
        private val K_BIAS = stringPreferencesKey("colorfulx_bias")
        private val K_POWER = stringPreferencesKey("colorfulx_power")
        private val K_NOISE = stringPreferencesKey("colorfulx_noise")
        private val K_SCALE = stringPreferencesKey("colorfulx_render_scale")
        private val K_FRAME_LIMIT = intPreferencesKey("colorfulx_frame_limit")
        private val K_BATTERY = booleanPreferencesKey("colorfulx_battery_saver")
        private val K_ART_TITLE = stringPreferencesKey("colorfulx_art_title")
        private val K_ART_BODY = stringPreferencesKey("colorfulx_art_body")
        private val K_ART_BACKGROUND = stringPreferencesKey("colorfulx_art_background")
        private val K_APPLY_ARTIST = booleanPreferencesKey("colorfulx_apply_artist")
        private val K_APPLY_ALBUM = booleanPreferencesKey("colorfulx_apply_album")
        private val K_APPLY_PLAYER = booleanPreferencesKey("colorfulx_apply_player")

        /** A single color as "rrggbb"; "" means automatic (null). */
        fun encodeColor(color: Int?) = if (color == null) "" else "%06x".format(color and 0xFFFFFF)

        fun decodeColor(text: String): Int? = text.trim().toLongOrNull(16)?.let { (0xFF000000L or it).toInt() }

        /** Custom colors are saved as "ba8fb5,e79daf,..." (hex, no alpha). */
        fun encode(colors: List<Int>) = colors.joinToString(",") { "%06x".format(it and 0xFFFFFF) }

        /** Returns null if the text is broken or has too few/many colors. */
        fun decode(text: String): List<Int>? {
            val list =
                text.split(",").map { it.trim().toLongOrNull(16)?.let { v -> (0xFF000000L or v).toInt() } ?: return null }
            return list.takeIf { it.size in ColorfulXLimits.customColorCount }
        }
    }
}
