// SPDX-License-Identifier: AGPL-3.0-or-later
// Which voice of a song's lyrics is which circle of the singer header, picked once per song.
package me.spica27.spicamusic.addons.player

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import me.spica27.spicamusic.R
import me.spica27.spicamusic.common.entity.LyricItem
import me.spica27.spicamusic.common.entity.getSentenceContent
import me.spica27.spicamusic.common.entity.voiceAgents
import me.spica27.spicamusic.core.preferences.PreferencesManager
import me.spica27.spicamusic.ui.player.LocalPlayerViewModel
import me.spica27.spicamusic.ui.player.LyricsViewModel
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinActivityViewModel

/** The pick that gives a voice the harmony circle instead of an artist. */
private const val HARMONY = "*harmony"

/** Stands for the background vocals, which often carry the lead singer's own voice id. */
internal const val BACKGROUND_VOICE = "*background"

private const val MOST = 7

/** A voice of the lyrics. [auto] is the singer it was matched to without asking. */
internal data class CodaVoice(
    val id: String,
    val number: Int,
    val name: String?,
    val auto: String?,
    val sample: String,
)

/** The circles of one song and the voices behind them. */
internal data class CodaCast(
    val singers: List<String> = emptyList(),
    val artists: List<String> = emptyList(),
    val voices: List<CodaVoice> = emptyList(),
    val picks: Map<String, String> = emptyMap(),
    val hasBackground: Boolean = false,
    val harmony: Int = -1,
    val save: (Map<String, String>) -> Unit = {},
) {
    /** True while a voice belongs to no circle yet. */
    val unplaced: Boolean get() = voices.any { picks[it.id] == null && it.auto == null }

    /** The circle of the voice [id], or -1. */
    fun target(id: String): Int {
        val pick = picks[id] ?: voices.firstOrNull { it.id == id }?.auto ?: return -1
        return if (pick == HARMONY) harmony else singers.indexOfFirst { it.equals(pick, ignoreCase = true) }
    }
}

internal fun codaVoicesOf(lines: List<LyricItem>): List<LyricItem.Agent> =
    lines
        .flatMap { line ->
            val back = (line as? LyricItem.WordsLyric)?.accompaniment.orEmpty()
            line.voiceAgents() + back.flatMap { it.voiceAgents() }
        }.distinctBy { it.id }

@Composable
internal fun rememberCodaCast(): CodaCast {
    val lyrics: LyricsViewModel = koinActivityViewModel()
    val state by lyrics.rawState.collectAsStateWithLifecycle()
    val item by LocalPlayerViewModel.current.currentMediaItem.collectAsStateWithLifecycle()
    val prefs = koinInject<PreferencesManager>()
    val scope = rememberCoroutineScope()
    val lines = state.displayed?.items.orEmpty()
    val artist = item?.mediaMetadata?.artist?.toString().orEmpty()
    val key = remember(item?.mediaId) { stringPreferencesKey("coda_voices_" + item?.mediaId.orEmpty()) }
    val flow = remember(prefs, key) { prefs.getString(key) }
    val stored by flow.collectAsState("")
    val numbered = stringResource(R.string.coda_singer_number)
    val harmonyName = stringResource(R.string.coda_singer_harmony)
    return remember(lines, artist, stored, key, numbered, harmonyName) {
        val agents = codaVoicesOf(lines).filterNot { it.type.equals("group", ignoreCase = true) }
        val artists =
            artist
                .split(Regex("""\s*(?:,|;| / | & |\bfeat\.|\bft\.)\s*""", RegexOption.IGNORE_CASE))
                .filter { it.isNotBlank() }
        val named = agents.mapNotNull { voice -> voice.name?.takeIf { it.isNotBlank() } }
        val base =
            (artists + named)
                .map { it.trim() }
                .distinctBy { it.lowercase() }
                .ifEmpty { List(agents.size) { numbered.format(it + 1) } }
                .take(MOST)
        val voices =
            agents.mapIndexed { i, agent ->
                val name = agent.name?.trim()?.takeIf { it.isNotEmpty() }
                val auto =
                    base.firstOrNull { it.equals(name, ignoreCase = true) }
                        ?: base.firstOrNull { it == numbered.format(i + 1) }
                        // A single artist is only assumed to be the voice when there is one voice.
                        ?: base.singleOrNull()?.takeIf { agents.size == 1 }
                val sample =
                    lines
                        .firstOrNull { line -> line.voiceAgents().any { it.id == agent.id } }
                        ?.let { line ->
                            when (line) {
                                is LyricItem.WordsLyric -> line.getSentenceContent()
                                is LyricItem.NormalLyric -> line.content
                            }
                        }.orEmpty()
                CodaVoice(agent.id, i + 1, name, auto, sample)
            }
        val background = lines.any { (it as? LyricItem.WordsLyric)?.accompaniment?.isNotEmpty() == true }
        val picks =
            stored
                .split('\n')
                .filter { '=' in it }
                .associate { it.substringBeforeLast('=') to it.substringAfterLast('=') }
        val withHarmony = HARMONY in picks.values
        val singers = if (withHarmony) base.take(MOST - 1) + harmonyName else base
        CodaCast(
            singers = singers,
            artists = base,
            voices = voices,
            picks = picks,
            hasBackground = background,
            harmony = if (withHarmony) singers.lastIndex else -1,
            save = { chosen ->
                val text = chosen.entries.joinToString("\n") { it.key + "=" + it.value }
                scope.launch { prefs.setString(key, text) }
            },
        )
    }
}

/** Asks who each voice is. Voices left open become the vocal harmony. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun CodaVoiceDialog(
    cast: CodaCast,
    onDismiss: () -> Unit,
) {
    val draft = remember(cast.picks) { mutableStateMapOf<String, String>().apply { putAll(cast.picks) } }
    val harmonyName = stringResource(R.string.coda_singer_harmony)
    val options = cast.artists.map { it to it } + (HARMONY to harmonyName)

    @Composable
    fun Choice(
        id: String,
        auto: String?,
    ) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            options.forEach { (value, label) ->
                FilterChip(
                    selected = (draft[id] ?: auto) == value,
                    onClick = { if (draft[id] == value) draft.remove(id) else draft.put(id, value) },
                    label = { Text(label) },
                )
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.coda_singer_pick)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.coda_singer_pick_hint), style = MaterialTheme.typography.bodySmall)
                cast.voices.forEach { voice ->
                    Text(
                        voice.name ?: stringResource(R.string.coda_singer_number).format(voice.number),
                        style = MaterialTheme.typography.titleSmall,
                    )
                    Text(
                        voice.sample,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Choice(voice.id, voice.auto)
                }
                if (cast.hasBackground) {
                    Text(stringResource(R.string.coda_singer_background), style = MaterialTheme.typography.titleSmall)
                    Choice(BACKGROUND_VOICE, null)
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val chosen = draft.toMutableMap()
                    if (cast.voices.any { it.id in chosen }) {
                        cast.voices
                            .filter { it.id !in chosen && it.auto == null }
                            .forEach { chosen[it.id] = HARMONY }
                    }
                    cast.save(chosen)
                    onDismiss()
                },
            ) { Text(stringResource(R.string.coda_singer_save)) }
        },
        dismissButton = {
            Row {
                TextButton(
                    onClick = {
                        cast.save(emptyMap())
                        onDismiss()
                    },
                ) { Text(stringResource(R.string.coda_layout_reset)) }
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.coda_singer_cancel)) }
            }
        },
    )
}
