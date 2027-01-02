package me.spica27.spicamusic.addons.ai

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import me.spica27.spicamusic.R
import me.spica27.spicamusic.common.entity.Song
import me.spica27.spicamusic.core.preferences.PreferencesManager
import me.spica27.spicamusic.player.api.IMusicPlayer
import me.spica27.spicamusic.storage.api.ISongRepository
import me.spica27.spicamusic.ui.about.AboutRow
import me.spica27.spicamusic.ui.about.AboutScaffold
import me.spica27.spicamusic.ui.about.AboutSectionCard
import me.spica27.spicamusic.ui.theme.Spacing
import org.koin.compose.koinInject
import java.util.Locale

/** Pick two songs, hear their mix and read what happened. */
@Composable
fun AutoMixTestScreen() {
    val music = koinInject<IMusicPlayer>()
    val repository = koinInject<ISongRepository>()
    val prefs = koinInject<PreferencesManager>()
    val store = remember(prefs) { AutoMixStore(prefs) }
    val settings by store.flow.collectAsStateWithLifecycle(initialValue = null)

    var songs by remember { mutableStateOf(emptyList<Song>()) }
    LaunchedEffect(repository) { songs = repository.getAllSongs() }
    var first by remember { mutableStateOf<Song?>(null) }
    var second by remember { mutableStateOf<Song?>(null) }
    // 1 or 2 while the song list is open.
    var picking by remember { mutableStateOf(0) }

    val session by AutoMixTestSession.state.collectAsStateWithLifecycle()
    val report by AutoMixTestSession.result.collectAsStateWithLifecycle()
    var position by remember { mutableLongStateOf(0L) }
    LaunchedEffect(music) {
        while (true) {
            position = music.currentPosition
            delay(200)
        }
    }
    DisposableEffect(music) { onDispose { AutoMixTestSession.close(music) } }
    // Here and not inside the list, so scrolling a card away does not stop the analysis.
    val firstAnalysis = rememberAnalysis(first)
    val secondAnalysis = rememberAnalysis(second)

    AboutScaffold(title = stringResource(R.string.automix_test_title)) {
        item(key = "songs") {
            AboutSectionCard(title = stringResource(R.string.automix_test_songs)) {
                AboutRow(
                    title = stringResource(R.string.automix_test_first),
                    subtitle = first?.displayName ?: stringResource(R.string.automix_test_pick),
                    icon = Icons.Default.AutoAwesome,
                    onClick = { picking = 1 },
                )
                AboutRow(
                    title = stringResource(R.string.automix_test_second),
                    subtitle = second?.displayName ?: stringResource(R.string.automix_test_pick),
                    icon = Icons.Default.AutoAwesome,
                    onClick = { picking = 2 },
                )
                val a = first
                val b = second
                val s = settings
                Column(
                    Modifier.fillMaxWidth().padding(horizontal = Spacing.Large, vertical = Spacing.Small),
                    verticalArrangement = Arrangement.spacedBy(Spacing.Small),
                ) {
                    Button(
                        onClick = { if (a != null && b != null && s != null) AutoMixTestSession.start(music, a, b, s) },
                        enabled =
                            a != null && b != null && s != null && a.mediaStoreId != b.mediaStoreId &&
                                session != AutoMixTestSession.State.LOADING,
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text(stringResource(R.string.automix_test_start)) }
                    TextButton(
                        onClick = { AutoMixTestSession.close(music) },
                        enabled = session != AutoMixTestSession.State.IDLE,
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text(stringResource(R.string.automix_test_stop)) }
                }
            }
        }
        item(key = "analysis") {
            AboutSectionCard(title = stringResource(R.string.automix_test_analysis_title)) {
                first?.let { Line(analysisText(it, firstAnalysis)) }
                second?.let { Line(analysisText(it, secondAnalysis)) }
                Line(
                    stringResource(
                        if (first == null && second == null) {
                            R.string.automix_test_analysis_pick
                        } else {
                            R.string.automix_test_analysis_note
                        },
                    ),
                )
            }
        }
        item(key = "report") {
            AboutSectionCard(title = stringResource(R.string.automix_test_report)) {
                // Hide the result once other songs are picked.
                val mine =
                    report?.takeIf {
                        it.outgoingId == first?.mediaStoreId?.toString() &&
                            it.incomingId == second?.mediaStoreId?.toString()
                    }
                ReportLines(session, mine, settings, position)
            }
        }
    }

    if (picking != 0) {
        SongPicker(
            songs = songs,
            onPick = {
                if (picking == 1) first = it else second = it
                picking = 0
            },
            onClose = { picking = 0 },
        )
    }
}

@Composable
private fun ReportLines(
    session: AutoMixTestSession.State,
    report: AutoMixReport?,
    settings: AutoMixSettings?,
    position: Long,
) {
    val plan = report?.plan ?: AutoMixTestSession.plan
    val status =
        when {
            session == AutoMixTestSession.State.LOADING -> stringResource(R.string.automix_test_loading)
            session == AutoMixTestSession.State.LOAD_FAILED -> stringResource(R.string.automix_test_load_failed)
            session == AutoMixTestSession.State.NO_MIX -> stringResource(R.string.automix_test_no_mix)
            report != null && report.state == AutoMixReport.State.MIXING -> stringResource(R.string.automix_test_mixing)
            report != null && report.state == AutoMixReport.State.DONE -> stringResource(R.string.automix_test_done)
            report != null && report.state == AutoMixReport.State.FAILED ->
                stringResource(R.string.automix_test_failed, report.error.orEmpty())
            report != null && report.state == AutoMixReport.State.CANCELLED ->
                stringResource(R.string.automix_test_cancelled)
            session == AutoMixTestSession.State.RUNNING && plan != null ->
                if (position > plan.startMs + 3_000) {
                    stringResource(R.string.automix_test_not_started)
                } else {
                    stringResource(R.string.automix_test_waiting, time((plan.startMs - position).coerceAtLeast(0L)))
                }
            else -> stringResource(R.string.automix_test_ready)
        }
    Line(status)
    if (plan != null && (report != null || session == AutoMixTestSession.State.RUNNING) && settings != null) {
        Line(stringResource(R.string.automix_test_mix_start, time(plan.startMs)))
        Line(stringResource(R.string.automix_test_length, time(plan.lengthMs)))
        val curve =
            when (settings.fadeCurve) {
                AutoMixSettings.LINEAR -> R.string.automix_curve_linear
                AutoMixSettings.SMOOTH -> R.string.automix_curve_smooth
                else -> R.string.automix_curve_equal_power
            }
        Line(stringResource(R.string.automix_test_curve, stringResource(curve)))
        if (settings.mode == AutoMixSettings.SMART) Line(stringResource(R.string.automix_test_smart_fallback))
    }
    report?.startDelayMs?.let {
        Line(stringResource(R.string.automix_test_start_delay, it.toInt()))
        Line(stringResource(R.string.automix_test_no_restart))
    }
    report?.bassSwap?.let {
        Line(stringResource(if (it) R.string.automix_test_bass_ran else R.string.automix_test_bass_not_run))
    }
}

@Composable
private fun Line(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.padding(horizontal = Spacing.Large, vertical = Spacing.Small),
    )
}

private fun time(ms: Long): String =
    String.format(Locale.US, "%d:%04.1f", ms / 60_000, (ms % 60_000) / 1000f)

@Composable
private fun SongPicker(
    songs: List<Song>,
    onPick: (Song) -> Unit,
    onClose: () -> Unit,
) {
    var query by remember { mutableStateOf("") }
    val found =
        remember(songs, query) {
            songs.filter { it.displayName.contains(query, true) || it.artist.contains(query, true) }
        }
    AlertDialog(
        onDismissRequest = onClose,
        confirmButton = { TextButton(onClick = onClose) { Text(stringResource(R.string.automix_test_cancel)) } },
        title = { Text(stringResource(R.string.automix_test_pick)) },
        text = {
            Column {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    label = { Text(stringResource(R.string.automix_test_search)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                LazyColumn(Modifier.heightIn(max = Spacing.Large * 20)) {
                    items(found, key = { it.mediaStoreId }) { song ->
                        Column(
                            Modifier.fillMaxWidth().clickable { onPick(song) }.padding(vertical = Spacing.Small),
                        ) {
                            Text(song.displayName, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                song.artist,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        },
    )
}
