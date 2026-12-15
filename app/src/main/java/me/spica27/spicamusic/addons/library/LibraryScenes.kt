package me.spica27.spicamusic.addons.library

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBackIos
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.layout
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kyant.shapes.RoundedCornerStyle
import com.kyant.shapes.RoundedRectangle
import kotlinx.coroutines.launch
import me.spica27.spicamusic.R
import me.spica27.spicamusic.addons.morph.MorphGlassButton
import me.spica27.spicamusic.addons.morph.engine.records.GlassMenuItemRecord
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

/** Library list: Songs, Album, Artist. Only Songs has a view for now. */
@Composable
fun LibraryScreen() {
    val backStack = LocalBackStack.current
    AboutScaffold(title = stringResource(R.string.library_screen_title)) {
        item(key = "views") {
            AboutSectionCard(title = stringResource(R.string.library_list_header)) {
                AboutRow(
                    title = stringResource(R.string.library_songs),
                    subtitle = stringResource(R.string.library_songs_desc),
                    icon = Icons.Default.MusicNote,
                    onClick = { backStack.add(SongsViewRoute) },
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

/** The Songs view: the real song list, tuned by the settings sheet (gear button). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SongsViewScreen() {
    val backStack = LocalBackStack.current
    val home: HomeViewModel = koinActivityViewModel()
    val player = LocalPlayerViewModel.current
    val songs by home.allSongs.collectAsStateWithLifecycle()
    val saved = rememberSongsValues()
    // Values being dragged right now, so the list updates live before they are saved.
    val live = remember { mutableStateMapOf<SongsOpt, Float>() }
    val v = SongsOpt.entries.associateWith { live[it] ?: saved.getValue(it) }
    var showSettings by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.songs_view_title), fontWeight = FontWeight.SemiBold) },
                navigationIcon = {
                    IconButton(onClick = { backStack.removeLastOrNull() }) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBackIos,
                            contentDescription = stringResource(R.string.back),
                        )
                    }
                },
                actions = {
                    IconButton(onClick = { showSettings = true }) {
                        Icon(
                            imageVector = Icons.Default.Settings,
                            contentDescription = stringResource(R.string.songs_view_settings),
                        )
                    }
                },
                colors =
                    TopAppBarDefaults.topAppBarColors(
                        containerColor = Color.Transparent,
                        scrolledContainerColor = Color.Transparent,
                    ),
            )
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface)) {
            if (songs.isEmpty()) {
                Text(
                    text = stringResource(R.string.songs_view_empty),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.align(Alignment.Center),
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding =
                        PaddingValues(
                            top = padding.calculateTopPadding() + 4.dp,
                            bottom = padding.calculateBottomPadding() + 24.dp,
                        ),
                    verticalArrangement = Arrangement.spacedBy(v.getValue(SongsOpt.Spacing).dp),
                ) {
                    items(items = songs, key = { "song:${it.mediaStoreId}" }) { song ->
                        SongViewRow(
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

    if (showSettings) {
        // Transparent scrim so the list stays fully visible while the sliders move.
        ModalBottomSheet(
            onDismissRequest = { showSettings = false },
            scrimColor = Color.Transparent,
        ) {
            SongsSettingsContent(v, live)
        }
    }
}

@Composable
private fun SongViewRow(
    song: Song,
    v: Map<SongsOpt, Float>,
    onPlay: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val backStack = LocalBackStack.current
    var openSignal by remember { mutableIntStateOf(0) }

    val shape = RoundedRectangle(v.getValue(SongsOpt.Corner).dp, RoundedCornerStyle.Continuous)
    val outline = v.getValue(SongsOpt.Outline).dp
    val outlineAlpha = v.getValue(SongsOpt.OutlineAlpha) / 100f
    val textFromAlbum = v.getValue(SongsOpt.TextFromAlbum)
    val titleSize = v.getValue(SongsOpt.TitleSize)
    val artistSize = v.getValue(SongsOpt.ArtistSize)
    val gap = v.getValue(SongsOpt.TextGap).dp

    val playTitle = stringResource(R.string.songs_menu_play)
    val optionsTitle = stringResource(R.string.songs_menu_options)
    val infoTitle = stringResource(R.string.songs_menu_info)
    val items =
        remember(playTitle, optionsTitle, infoTitle) {
            listOf(
                GlassMenuItemRecord(id = "play", title = playTitle, icon = "play"),
                GlassMenuItemRecord(id = "options", title = optionsTitle, icon = "ellipsis"),
                GlassMenuItemRecord(id = "info", title = infoTitle, icon = "list"),
            )
        }

    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .combinedClickHighlight(
                    onClick = onPlay,
                    // Holding a song opens the same floating menu as the three dots.
                    onLongClick = { openSignal++ },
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
        MorphGlassButton(
            items = items,
            tint = colors.onSurfaceVariant.toArgb(),
            label = stringResource(R.string.songs_more_cd),
            onSelect = { id ->
                when (id) {
                    "play" -> onPlay()
                    "options" -> backStack.add(SongMenuRoute(song))
                    "info" -> backStack.add(SongInfoRoute(song))
                }
            },
            buttonSize = 40.dp,
            iconRes = R.drawable.ic_songs_dots_vertical,
            iconPadding = 8.dp,
            openSignal = openSignal,
        )
    }
}

@Composable
private fun SongsSettingsContent(
    v: Map<SongsOpt, Float>,
    live: MutableMap<SongsOpt, Float>,
) {
    val prefs = koinInject<PreferencesManager>()
    val scope = rememberCoroutineScope()
    Column(
        Modifier
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 8.dp),
    ) {
        Text(
            text = stringResource(R.string.songs_view_settings),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
        )
        SongsOpt.entries.forEach { opt ->
            key(opt) {
                val value = v.getValue(opt)
                val shown = if (opt.step < 1f) "%.1f".format(value) else value.roundToInt().toString()
                Text(
                    text = "${stringResource(opt.label)}: $shown ${opt.unit}",
                    modifier = Modifier.padding(top = 12.dp),
                )
                Slider(
                    value = value,
                    onValueChange = { live[opt] = (it / opt.step).roundToInt() * opt.step },
                    valueRange = opt.min..opt.max,
                    onValueChangeFinished = {
                        val end = live[opt]
                        if (end != null) {
                            scope.launch {
                                prefs.setFloat(opt.key, end)
                                live.remove(opt)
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
