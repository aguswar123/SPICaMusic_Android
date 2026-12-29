package me.spica27.spicamusic.addons.library

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.ui.Alignment
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import me.spica27.spicamusic.ui.home.HomeViewModel
import me.spica27.spicamusic.ui.home.page.MusicSongRow
import org.koin.compose.viewmodel.koinActivityViewModel
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import me.spica27.spicamusic.R
import me.spica27.spicamusic.core.preferences.PreferencesManager
import me.spica27.spicamusic.ui.about.AboutItemDivider
import me.spica27.spicamusic.ui.about.AboutRow
import me.spica27.spicamusic.ui.about.AboutScaffold
import me.spica27.spicamusic.ui.about.AboutSectionCard
import me.spica27.spicamusic.ui.navigation.AlbumsViewRoute
import me.spica27.spicamusic.ui.navigation.ArtistsViewRoute
import me.spica27.spicamusic.ui.navigation.LibraryRoute
import me.spica27.spicamusic.ui.navigation.LocalBackStack
import me.spica27.spicamusic.ui.navigation.SongsViewRoute
import org.koin.compose.koinInject
import kotlin.math.roundToInt

/** Card in the Main screen UI menu. Only opens the Library list while the new main screen is on. */
@Composable
internal fun LibraryEntryCard(enabled: Boolean) {
    val backStack = LocalBackStack.current
    AboutSectionCard(title = stringResource(R.string.library_section)) {
        AboutRow(
            title = stringResource(R.string.library_screen_title),
            subtitle = stringResource(if (enabled) R.string.library_entry_desc else R.string.library_entry_locked),
            icon = Icons.Default.LibraryMusic,
            modifier = if (enabled) Modifier else Modifier.alpha(0.5f),
            onClick = { if (enabled) backStack.add(LibraryRoute) },
        )
    }
}

/** Library settings list: one row per view. Only Songs has settings for now. */
@Composable
fun LibraryScreen() {
    val backStack = LocalBackStack.current
    AboutScaffold(title = stringResource(R.string.library_screen_title)) {
        item(key = "views") {
            AboutSectionCard(
                title = stringResource(R.string.library_list_header),
                subtitle = stringResource(R.string.library_list_hint),
            ) {
                AboutRow(
                    title = stringResource(R.string.library_songs),
                    subtitle = stringResource(R.string.library_songs_desc),
                    icon = Icons.Default.MusicNote,
                    onClick = { backStack.add(SongsViewRoute) },
                )
                AboutItemDivider()
                AboutRow(
                    title = stringResource(R.string.library_album),
                    subtitle = stringResource(R.string.albums_view_desc),
                    icon = Icons.Default.Album,
                    onClick = { backStack.add(AlbumsViewRoute) },
                )
                AboutItemDivider()
                AboutRow(
                    title = stringResource(R.string.library_artist),
                    subtitle = stringResource(R.string.artists_view_desc),
                    icon = Icons.Default.Person,
                    onClick = { backStack.add(ArtistsViewRoute) },
                )
            }
        }
    }
}

private val SongsPreviewKey = booleanPreferencesKey("songs_view_preview")

/** Settings of the Songs view, with a live preview of 5 songs on top (can be switched off). */
@Composable
fun SongsSettingsScreen() {
    val prefs = koinInject<PreferencesManager>()
    val scope = rememberCoroutineScope()
    val v = rememberSongsValues()
    val homeViewModel: HomeViewModel = koinActivityViewModel()
    val allSongs by homeViewModel.allSongs.collectAsStateWithLifecycle()
    val previewOn by remember { prefs.getBoolean(SongsPreviewKey, true) }.collectAsStateWithLifecycle(initialValue = true)
    val style = rememberSongsStyle()
    val listening = rememberSongsListening()
    AboutScaffold(title = stringResource(R.string.songs_view_settings)) {
        item(key = "preview") {
            AboutSectionCard(
                title = stringResource(R.string.songs_preview_title),
                subtitle = stringResource(R.string.songs_preview_hint),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(stringResource(R.string.songs_preview_show))
                    Switch(
                        checked = previewOn,
                        onCheckedChange = { on -> scope.launch { prefs.setBoolean(SongsPreviewKey, on) } },
                    )
                }
                if (previewOn) {
                    val sample = allSongs.take(5)
                    if (sample.isEmpty()) {
                        Text(
                            text = stringResource(R.string.songs_preview_empty),
                            modifier = Modifier.padding(16.dp),
                        )
                    } else {
                        // MusicSongRow bleeds 16dp to each side, so give it the same 16dp back.
                        Column(Modifier.padding(horizontal = 16.dp)) {
                            sample.forEach { song ->
                                key(song.mediaStoreId) {
                                    MusicSongRow(
                                        song = song,
                                        isPlaying = false,
                                        onClick = {},
                                        onLongClick = {},
                                        style = style,
                                        listening = listening,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        item(key = "listening") { SongsListeningSettings() }
        item(key = "song_glasmio") { SongEdgeSettings() }
        SongsGroup.entries.forEach { group ->
            item(key = "group_${group.name}") {
                val on = group.enabled(v)
                AboutSectionCard(
                    title = group.title?.let { stringResource(it) } ?: stringResource(R.string.songs_settings_group),
                    subtitle = if (group == SongsGroup.Existing) stringResource(R.string.songs_settings_hint) else null,
                ) {
                    Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp).alpha(if (on) 1f else 0.4f)) {
                        SongsOpt.entries.filter { it.group == group }.forEach { opt ->
                            key(opt) {
                                SongsOptControl(opt = opt, saved = v.getValue(opt), enabled = on) { value ->
                                    scope.launch { prefs.setFloat(opt.key, value) }
                                }
                            }
                        }
                    }
                }
            }
        }
        item(key = "reset") {
            TextButton(
                onClick = {
                    scope.launch {
                        SongsOpt.entries.forEach { prefs.setFloat(it.key, it.default) }
                        SongOpts.forEach { prefs.setFloat(it.key, it.default) }
                        resetSongsListening(prefs)
                    }
                },
            ) {
                Text(stringResource(R.string.songs_view_reset))
            }
        }
    }
}

/** One setting: slider, switch, or a choice of buttons. Sliders save when released. */
@Composable
private fun SongsOptControl(
    opt: SongsOpt,
    saved: Float,
    enabled: Boolean,
    onSet: (Float) -> Unit,
) {
    when (opt.kind) {
        SongsKind.Slider -> {
            var drag by remember { mutableStateOf<Float?>(null) }
            val value = drag ?: saved
            val shown = if (opt.step < 1f) "%.1f".format(value) else value.roundToInt().toString()
            Text("${stringResource(opt.label)}: $shown ${opt.unit}")
            Slider(
                value = value,
                enabled = enabled,
                onValueChange = { drag = (it / opt.step).roundToInt() * opt.step },
                valueRange = opt.min..opt.max,
                onValueChangeFinished = {
                    val end = drag
                    if (end != null) {
                        onSet(end)
                        drag = null
                    }
                },
            )
        }
        SongsKind.Switch ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(stringResource(opt.label))
                Switch(
                    checked = saved >= 0.5f,
                    enabled = enabled,
                    onCheckedChange = { on -> onSet(if (on) 1f else 0f) },
                )
            }
        SongsKind.Choice ->
            Column(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                Text(stringResource(opt.label))
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    opt.choices.forEachIndexed { index, res ->
                        val selected = saved.roundToInt() == index
                        if (selected) {
                            Button(onClick = { onSet(index.toFloat()) }, enabled = enabled, modifier = Modifier.weight(1f)) {
                                Text(stringResource(res))
                            }
                        } else {
                            OutlinedButton(onClick = { onSet(index.toFloat()) }, enabled = enabled, modifier = Modifier.weight(1f)) {
                                Text(stringResource(res))
                            }
                        }
                    }
                }
            }
    }
}
