// SPDX-License-Identifier: AGPL-3.0-or-later
// Layout and behaviour follow Coda, written in Compose.
package me.spica27.spicamusic.addons.player

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.datastore.preferences.core.intPreferencesKey
import me.spica27.spicamusic.addons.core.collectWarm
import me.spica27.spicamusic.core.preferences.PreferencesManager
import org.koin.compose.koinInject

internal val CodaStyleKey = intPreferencesKey("player_style_coda")

@Composable
internal fun rememberCodaStyle(): Boolean {
    val prefs = koinInject<PreferencesManager>()
    val flow = remember(prefs) { prefs.getInt(CodaStyleKey, 0) }
    val value by flow.collectWarm(CodaStyleKey.name, 0)
    return value == 1
}
