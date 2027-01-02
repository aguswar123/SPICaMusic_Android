package me.spica27.spicamusic.addons.core

import me.spica27.spicamusic.core.preferences.PreferencesManager

/** Removes stored values of settings that no longer exist, so no old data stays in the app. */
internal object LegacySettingsCleanup {
    private val removedKeys = setOf(
        "bottom_bar_corner_style",
        "bottom_bar_squircle",
        "mini_player_squircle",
        "mini_player_art_squircle",
        "album_page_HazeHeight",
        "album_page_HazeBlur",
        "album_page_HazeOverlap",
        "album_page_HazeStrength",
        "album_page_HazeSolid",
        "album_page_HazeTint",
        "album_page_HazeOn",
        "album_page_HazeTop",
        "album_page_HazeDown",
        "album_page_HazeBlurAmount",
        "album_page_HazeFade",
        "album_page_CoverBlur",
        "album_page_BlurStart",
        "album_page_BlurEnd",
        "album_page_CoverZoom",
        "album_page_ZoomDistance",
        "album_page_SafeMin",
        "album_page_SafeMax",
        "container_anim_on",
        "container_anim_damping",
        "container_anim_stiffness",
        "container_anim_fade_open",
        "container_anim_fade_close",
        "container_anim_screen_corner",
        "container_anim_home_scale",
        "container_anim_home_dim",
        "artworkflow_frost",
        "artworkflow_frost_texture",
        "artworkflow_frost_size",
        "artworkflow_frost_style",
        "artworkflow_frost_haze",
    )

    suspend fun run(prefs: PreferencesManager) {
        runCatching { prefs.removeKeys(removedKeys) }
    }
}
