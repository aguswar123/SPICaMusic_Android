package me.spica27.spicamusic.addons.core

import me.spica27.spicamusic.core.preferences.PreferencesManager

/** Removes stored values of settings that no longer exist, so no old data stays in the app. */
internal object LegacySettingsCleanup {
    private val removedKeys = setOf(
        "bottom_bar_corner_style",
        "bottom_bar_squircle",
        "mini_player_squircle",
        "mini_player_art_squircle",
    )

    suspend fun run(prefs: PreferencesManager) {
        runCatching { prefs.removeKeys(removedKeys) }
    }
}
