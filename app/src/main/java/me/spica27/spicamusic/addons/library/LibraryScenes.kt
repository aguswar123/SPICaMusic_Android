package me.spica27.spicamusic.addons.library

import androidx.compose.foundation.layout.Column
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

/** Settings only: the sliders of the Songs view. The list itself lives on the new main screen. */
@Composable
fun SongsSettingsScreen() {
    val prefs = koinInject<PreferencesManager>()
    val scope = rememberCoroutineScope()
    val v = rememberSongsValues()
    AboutScaffold(title = stringResource(R.string.songs_view_settings)) {
        item(key = "sliders") {
            AboutSectionCard(
                title = stringResource(R.string.songs_settings_group),
                subtitle = stringResource(R.string.songs_settings_hint),
            ) {
                Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                    SongsOpt.entries.forEach { opt ->
                        key(opt) {
                            val saved = v.getValue(opt)
                            var drag by remember { mutableStateOf<Float?>(null) }
                            val value = drag ?: saved
                            val shown = if (opt.step < 1f) "%.1f".format(value) else value.roundToInt().toString()
                            Text("${stringResource(opt.label)}: $shown ${opt.unit}")
                            Slider(
                                value = value,
                                onValueChange = { drag = (it / opt.step).roundToInt() * opt.step },
                                valueRange = opt.min..opt.max,
                                onValueChangeFinished = {
                                    val end = drag
                                    if (end != null) {
                                        scope.launch {
                                            prefs.setFloat(opt.key, end)
                                            drag = null
                                        }
                                    }
                                },
                            )
                        }
                    }
                    TextButton(
                        onClick = { scope.launch { SongsOpt.entries.forEach { prefs.setFloat(it.key, it.default) } } },
                    ) {
                        Text(stringResource(R.string.songs_view_reset))
                    }
                }
            }
        }
    }
}
