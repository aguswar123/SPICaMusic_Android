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

/** Layout moves, in dp; down is positive. */
internal val CodaTitleMoveKey = intPreferencesKey("coda_title_move")
internal val CodaProgressMoveKey = intPreferencesKey("coda_progress_move")
internal val CodaVolumeMoveKey = intPreferencesKey("coda_volume_move")

@Composable
internal fun rememberCodaMove(key: Preferences.Key<Int>): Int {
    val prefs = koinInject<PreferencesManager>()
    val flow = remember(prefs, key) { prefs.getInt(key, 0) }
    val value by flow.collectWarm(key.name, 0)
    return value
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
