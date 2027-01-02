// SPDX-License-Identifier: AGPL-3.0-or-later
// Layout and behaviour follow Coda, written in Compose.
package me.spica27.spicamusic.addons.player

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.intPreferencesKey
import me.spica27.spicamusic.addons.core.collectWarm
import me.spica27.spicamusic.core.preferences.PreferencesManager
import org.koin.compose.koinInject

internal val CodaStyleKey = intPreferencesKey("player_style_coda")
internal val CodaHidePlaylistKey = intPreferencesKey("coda_hide_playlist")
internal val CodaNoTranslationKey = intPreferencesKey("coda_lyrics_no_translation")
internal val CodaNoRomanKey = intPreferencesKey("coda_lyrics_no_roman")
internal val CodaPartsPlayerKey = intPreferencesKey("coda_parts_player")
internal val CodaPartsLyricsKey = intPreferencesKey("coda_parts_lyrics")
internal val CodaNoAutoHideKey = intPreferencesKey("coda_lyrics_no_auto_hide")

/** One adjustable number of the Coda player. */
internal class CodaNumber(
    name: String,
    val default: Int,
    val range: IntRange,
) {
    val key = intPreferencesKey(name)
}

// Moves are in dp and down is positive. Sizes of text are in sp.
internal val CodaTitleMove = CodaNumber("coda_title_move", 0, 0..60)
internal val CodaProgressMove = CodaNumber("coda_progress_move", 0, -40..40)
internal val CodaVolumeMove = CodaNumber("coda_volume_move", 0, -40..40)
internal val CodaLyricsProgressMove = CodaNumber("coda_lyrics_progress_move", 0, -40..40)
internal val CodaSingerCoverSize = CodaNumber("coda_singer_cover", 100, 70..150)
internal val CodaSingerArtistSize = CodaNumber("coda_singer_artist", 100, 60..150)
internal val CodaSingerStyle = CodaNumber("coda_singer_style", 0, 0..3)
internal val CodaSingerArcSpacing = CodaNumber("coda_singer_arc_spacing", 100, 100..160)
internal val CodaSingerArcCurve = CodaNumber("coda_singer_arc_curve", 20, -30..40)
internal val CodaSingerStackSpacing = CodaNumber("coda_singer_stack_spacing", 55, 30..100)
internal val CodaSingerGlowRadius = CodaNumber("coda_singer_glow_radius", 18, 4..40)
internal val CodaSingerTitleText = CodaNumber("coda_singer_title_sp", 15, 12..24)
internal val CodaSingerTitleAlpha = CodaNumber("coda_singer_title_alpha", 100, 30..100)
internal val CodaSingerTitleWeight = CodaNumber("coda_singer_title_weight", 600, 100..900)
internal val CodaSingerNameText = CodaNumber("coda_singer_name_sp", 12, 9..20)
internal val CodaSingerNameAlpha = CodaNumber("coda_singer_name_alpha", 75, 30..100)
internal val CodaSingerNameWeight = CodaNumber("coda_singer_name_weight", 400, 100..900)
internal val CodaSingerOutlineAlpha = CodaNumber("coda_singer_outline_alpha", 18, 0..100)
internal val CodaSingerOutlineWidth = CodaNumber("coda_singer_outline_width", 1, 0..6)
internal val CodaSingerTitleMove = CodaNumber("coda_singer_title_move", 0, -4..40)
internal val CodaSingerDim = CodaNumber("coda_singer_dim", 50, 0..80)
internal val CodaSingerGlow = CodaNumber("coda_singer_glow_on", 1, 0..1)
internal val CodaSingerGlowStrength = CodaNumber("coda_singer_glow", 60, 10..100)
internal val CodaHeaderAlign = CodaNumber("coda_header_align", 0, 0..2)
internal val CodaPlayFromTag = CodaNumber("coda_play_from_tag", 0, 0..1)
internal val CodaCircle = CodaNumber("coda_circle_opacity", 14, 0..60)
internal val CodaCoverMode = CodaNumber("coda_cover_mode", 0, 0..1)
internal val CodaCoverAnimation = CodaNumber("coda_cover_animation", 1, 0..1)
internal val CodaButtonSize = CodaNumber("coda_button_size", 44, 32..56)
internal val CodaIconSize = CodaNumber("coda_icon_size", 24, 18..32)
internal val CodaButtonGap = CodaNumber("coda_button_gap", 8, 0..24)
internal val CodaSidePadding = CodaNumber("coda_side_padding", 32, 16..56)
internal val CodaTitleSize = CodaNumber("coda_title_size", 20, 14..30)
internal val CodaArtistSize = CodaNumber("coda_artist_size", 20, 12..28)
internal val CodaPausedCover = CodaNumber("coda_paused_cover", 74, 50..100)
internal val CodaCoverRadius = CodaNumber("coda_cover_radius", 12, 0..40)
internal val CodaHeaderMove = CodaNumber("coda_header_move", 0, -20..60)
internal val CodaHeaderCover = CodaNumber("coda_header_cover", 72, 48..120)
internal val CodaHeaderTitleSize = CodaNumber("coda_header_title_size", 20, 14..28)
internal val CodaHeaderArtistSize = CodaNumber("coda_header_artist_size", 20, 12..26)
internal val CodaHeaderRadius = CodaNumber("coda_header_radius", 12, 0..40)

@Composable
internal fun rememberCoda(number: CodaNumber): Int {
    val prefs = koinInject<PreferencesManager>()
    val flow = remember(prefs, number) { prefs.getInt(number.key, number.default) }
    val value by flow.collectWarm(number.key.name, number.default)
    return value.coerceIn(number.range)
}

@Composable
internal fun rememberCodaFlag(key: Preferences.Key<Int>): Boolean {
    val prefs = koinInject<PreferencesManager>()
    val flow = remember(prefs, key) { prefs.getInt(key, 0) }
    val value by flow.collectWarm(key.name, 0)
    return value == 1
}

@Composable
internal fun rememberCodaPlaylistHidden(): Boolean {
    val prefs = koinInject<PreferencesManager>()
    val flow = remember(prefs) { prefs.getInt(CodaHidePlaylistKey, 0) }
    val value by flow.collectWarm(CodaHidePlaylistKey.name, 0)
    return value == 1
}

@Composable
internal fun rememberCodaStyle(): Boolean {
    val prefs = koinInject<PreferencesManager>()
    val flow = remember(prefs) { prefs.getInt(CodaStyleKey, 0) }
    val value by flow.collectWarm(CodaStyleKey.name, 0)
    return value == 1
}
