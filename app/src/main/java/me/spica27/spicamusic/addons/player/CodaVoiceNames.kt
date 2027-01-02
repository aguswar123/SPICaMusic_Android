// SPDX-License-Identifier: AGPL-3.0-or-later
// Writes the singers picked for a song into its lyrics, so every lyric view names them.
package me.spica27.spicamusic.addons.player

import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import me.spica27.spicamusic.R
import me.spica27.spicamusic.common.entity.LyricItem
import me.spica27.spicamusic.common.entity.voiceAgents
import me.spica27.spicamusic.core.preferences.PreferencesManager
import me.spica27.spicamusic.ui.player.LyricsViewModel

class CodaVoiceNames(
    private val prefs: PreferencesManager,
    private val text: (Int) -> String,
) {
    @OptIn(ExperimentalCoroutinesApi::class)
    fun named(
        raw: StateFlow<LyricsViewModel.UiState>,
        scope: CoroutineScope,
    ): StateFlow<LyricsViewModel.UiState> {
        val stored =
            raw
                .map { it.currentMediaStoreId }
                .distinctUntilChanged()
                .flatMapLatest { id ->
                    prefs.getString(stringPreferencesKey("coda_voices_$id")).map { id to it }
                }
        // The same lyrics and picks give the same list, so the views do not start over.
        var from: List<LyricItem>? = null
        var with = ""
        var made: List<LyricItem> = emptyList()
        return combine(raw, stored) { state, (id, value) ->
            val shown = state.displayed
            if (shown == null || id != state.currentMediaStoreId || value.isEmpty()) {
                state
            } else {
                if (from !== shown.items || with != value) {
                    from = shown.items
                    with = value
                    made = rename(shown.items, value)
                }
                state.copy(displayed = shown.copy(items = made))
            }
        }.stateIn(scope, SharingStarted.Eagerly, raw.value)
    }

    private fun rename(
        items: List<LyricItem>,
        stored: String,
    ): List<LyricItem> {
        val picks =
            stored
                .split('\n')
                .filter { '=' in it }
                .associate { it.substringBeforeLast('=') to it.substringAfterLast('=') }

        // "*harmony" is the picker's mark for the vocal harmony.
        fun name(pick: String) = if (pick == "*harmony") text(R.string.coda_singer_harmony) else pick

        fun apply(agents: List<LyricItem.Agent>) = agents.map { agent -> picks[agent.id]?.let { agent.copy(name = name(it)) } ?: agent }
        val behind = picks[BACKGROUND_VOICE]?.let { listOf(LyricItem.Agent(BACKGROUND_VOICE, name = name(it))) }
        return items.map { line ->
            when (line) {
                is LyricItem.NormalLyric -> line.copy(agents = apply(line.voiceAgents()))
                is LyricItem.WordsLyric ->
                    line.copy(
                        agents = apply(line.voiceAgents()),
                        accompaniment =
                            line.accompaniment.map { it.copy(agents = behind ?: apply(it.voiceAgents())) },
                    )
            }
        }
    }
}
