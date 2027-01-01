// SPDX-License-Identifier: AGPL-3.0-or-later
package me.spica27.spicamusic.addons.player

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.datastore.preferences.core.Preferences
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import me.spica27.spicamusic.R
import me.spica27.spicamusic.core.preferences.PreferencesManager
import me.spica27.spicamusic.ui.player.LyricsViewModel
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinActivityViewModel

/** Everything that can be set about the Coda player, in one place. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun CodaSettingsSheet(onDismiss: () -> Unit) {
    val prefs = koinInject<PreferencesManager>()
    val scope = rememberCoroutineScope()
    val lyrics: LyricsViewModel = koinActivityViewModel()
    val state by lyrics.uiState.collectAsStateWithLifecycle()

    fun save(
        key: Preferences.Key<Int>,
        value: Int,
    ) {
        scope.launch { prefs.setInt(key, value) }
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(start = 24.dp, end = 24.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(stringResource(R.string.coda_player_settings), style = MaterialTheme.typography.titleLarge)
            Text(stringResource(R.string.coda_player_style), style = MaterialTheme.typography.titleSmall)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = false,
                    onClick = { save(CodaStyleKey, 0) },
                    label = { Text(stringResource(R.string.coda_style_stemfy)) },
                )
                FilterChip(selected = true, onClick = {}, label = { Text(stringResource(R.string.coda_style_coda)) })
            }
            // The stored flags say what is switched off.
            CodaSwitch(R.string.coda_setting_playlist, !rememberCodaPlaylistHidden()) {
                save(CodaHidePlaylistKey, if (it) 0 else 1)
            }

            Text(stringResource(R.string.coda_setting_lyrics), style = MaterialTheme.typography.titleSmall)
            CodaSwitch(R.string.coda_translation, !rememberCodaFlag(CodaNoTranslationKey)) {
                save(CodaNoTranslationKey, if (it) 0 else 1)
            }
            CodaSwitch(R.string.coda_romanization, !rememberCodaFlag(CodaNoRomanKey)) {
                save(CodaNoRomanKey, if (it) 0 else 1)
            }
            if (!state.lyricsSuppressed) {
                val offset = state.lyricsOffsetMs
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.coda_setting_timing), Modifier.weight(1f))
                    Text("%+.1f s".format(offset / 1000f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = { lyrics.updateOffset(offset + 500) }) {
                        Text(stringResource(R.string.coda_setting_sooner))
                    }
                    TextButton(onClick = { lyrics.updateOffset(offset - 500) }) {
                        Text(stringResource(R.string.coda_setting_later))
                    }
                    TextButton(onClick = { lyrics.updateOffset(0L) }) { Text(stringResource(R.string.coda_setting_reset)) }
                }
            }
        }
    }
}

@Composable
private fun CodaSwitch(
    label: Int,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(stringResource(label), Modifier.weight(1f).padding(end = 12.dp))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
