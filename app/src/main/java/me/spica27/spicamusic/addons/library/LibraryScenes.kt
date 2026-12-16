package me.spica27.spicamusic.addons.library

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import me.spica27.spicamusic.addons.icons.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.layout
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kyant.shapes.RoundedCornerStyle
import com.kyant.shapes.RoundedRectangle
import kotlinx.coroutines.launch
import me.spica27.spicamusic.R
import me.spica27.spicamusic.artwork.artwork
import me.spica27.spicamusic.common.entity.Song
import me.spica27.spicamusic.core.preferences.PreferencesManager
import me.spica27.spicamusic.ui.about.AboutItemDivider
import me.spica27.spicamusic.ui.about.AboutRow
import me.spica27.spicamusic.ui.about.AboutScaffold
import me.spica27.spicamusic.ui.about.AboutSectionCard
import me.spica27.spicamusic.ui.home.HomeViewModel
import me.spica27.spicamusic.ui.navigation.LibraryRoute
import me.spica27.spicamusic.ui.navigation.LocalBackStack
import me.spica27.spicamusic.ui.navigation.SongInfoRoute
import me.spica27.spicamusic.ui.navigation.SongMenuRoute
import me.spica27.spicamusic.ui.navigation.SongsViewRoute
import me.spica27.spicamusic.ui.player.LocalPlayerViewModel
import me.spica27.spicamusic.ui.widget.AudioCover
import me.spica27.spicamusic.ui.widget.combinedClickHighlight
import me.spica27.spicamusic.ui.widget.displayName
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinActivityViewModel
import kotlin.math.max
import kotlin.math.min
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
                    // Disabled for now: the original songs list is shown on the main screen.
                    subtitle = stringResource(R.string.songs_settings_disabled),
                    icon = Icons.Default.MusicNote,
                    modifier = Modifier.alpha(0.5f),
                )
                AboutItemDivider()
                AboutRow(
                    title = stringResource(R.string.library_album),
                    subtitle = stringResource(R.string.library_coming_soon),
                    icon = Icons.Default.Album,
                )
                AboutItemDivider()
                AboutRow(
                    title = stringResource(R.string.library_artist),
                    subtitle = stringResource(R.string.library_coming_soon),
                    icon = Icons.Default.Person,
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

/**
 * What the new main screen shows for the view picked in the bottom bar Library menu.
 * [bottomInset] is the height of the bottom bar + mini player, so the list can scroll above them.
 */
@Composable
internal fun LibraryCanvasPane(
    view: String,
    bottomInset: Dp,
) {
    if (view == "songs") {
        SongsPane(bottomInset)
    } else {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(
                text = stringResource(R.string.library_coming_soon),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun SongsPane(bottomInset: Dp) {
    val home: HomeViewModel = koinActivityViewModel()
    val player = LocalPlayerViewModel.current
    val songs by home.allSongs.collectAsStateWithLifecycle()
    val v = rememberSongsValues()

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        // The end gap keeps the title clear of the floating settings button.
        Text(
            text = stringResource(R.string.songs_view_title),
            style = MaterialTheme.typography.headlineLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(start = 20.dp, end = 84.dp, top = 12.dp, bottom = 8.dp),
        )
        if (songs.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = stringResource(R.string.songs_view_empty),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = bottomInset + 16.dp),
                verticalArrangement = Arrangement.spacedBy(v.getValue(SongsOpt.Spacing).dp),
            ) {
                items(items = songs, key = { "song:${it.mediaStoreId}" }) { song ->
                    SongRow(
                        song = song,
                        v = v,
                        onPlay = {
                            player.updatePlaylistWithSongs(
                                songs = songs,
                                startSong = song,
                                autoStart = true,
                            )
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun SongRow(
    song: Song,
    v: Map<SongsOpt, Float>,
    onPlay: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val backStack = LocalBackStack.current
    var menuOpen by remember { mutableStateOf(false) }

    val shape = RoundedRectangle(v.getValue(SongsOpt.Corner).dp, RoundedCornerStyle.Continuous)
    val outline = v.getValue(SongsOpt.Outline).dp
    val outlineAlpha = v.getValue(SongsOpt.OutlineAlpha) / 100f
    val textFromAlbum = v.getValue(SongsOpt.TextFromAlbum)
    val titleSize = v.getValue(SongsOpt.TitleSize)
    val artistSize = v.getValue(SongsOpt.ArtistSize)
    val gap = v.getValue(SongsOpt.TextGap).dp

    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .combinedClickHighlight(
                    onClick = onPlay,
                    // Holding a song opens the same menu as the three dots.
                    onLongClick = { menuOpen = true },
                ).padding(horizontal = v.getValue(SongsOpt.Padding).dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AudioCover(
            artwork = song.artwork(),
            modifier =
                Modifier
                    .size(v.getValue(SongsOpt.AlbumSize).dp)
                    .clip(shape)
                    .then(
                        // 0.dp would still draw a hairline, so skip the border completely.
                        if (outline > 0.dp) {
                            Modifier.border(outline, colors.onSurface.copy(alpha = outlineAlpha), shape)
                        } else {
                            Modifier
                        },
                    ),
        )
        // Padding can't be negative, so a negative value shifts the text with offset instead.
        Spacer(Modifier.width(max(0f, textFromAlbum).dp))
        Column(Modifier.weight(1f).offset(x = min(0f, textFromAlbum).dp)) {
            Text(
                text = song.displayName,
                color = colors.onSurface,
                style =
                    MaterialTheme.typography.bodyLarge.copy(
                        fontSize = titleSize.sp,
                        lineHeight = (titleSize * 1.25f).sp,
                        fontWeight = FontWeight.SemiBold,
                    ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = song.artist.ifBlank { stringResource(R.string.unknown_artist) },
                color = colors.onSurfaceVariant,
                style =
                    MaterialTheme.typography.bodyMedium.copy(
                        fontSize = artistSize.sp,
                        lineHeight = (artistSize * 1.25f).sp,
                    ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier =
                    Modifier.layout { measurable, constraints ->
                        val placeable = measurable.measure(constraints)
                        val g = gap.roundToPx()
                        layout(placeable.width, (placeable.height + g).coerceAtLeast(0)) {
                            placeable.placeRelative(0, g)
                        }
                    },
            )
        }
        // Plain Material menu (no glass).
        Box {
            IconButton(onClick = { menuOpen = true }) {
                Icon(
                    imageVector = Icons.Default.MoreVert,
                    contentDescription = stringResource(R.string.songs_more_cd),
                    tint = colors.onSurfaceVariant,
                )
            }
            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.songs_menu_play)) },
                    onClick = {
                        menuOpen = false
                        onPlay()
                    },
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.songs_menu_options)) },
                    onClick = {
                        menuOpen = false
                        backStack.add(SongMenuRoute(song))
                    },
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.songs_menu_info)) },
                    onClick = {
                        menuOpen = false
                        backStack.add(SongInfoRoute(song))
                    },
                )
            }
        }
    }
}
