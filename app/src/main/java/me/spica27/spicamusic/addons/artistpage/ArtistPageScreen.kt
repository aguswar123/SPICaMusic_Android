package me.spica27.spicamusic.addons.artistpage

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import me.spica27.spicamusic.R
import me.spica27.spicamusic.addons.albumpage.rememberMoreFromStyle
import me.spica27.spicamusic.addons.library.AlbumsStyle
import me.spica27.spicamusic.addons.library.AlbumsStyledCard
import me.spica27.spicamusic.addons.library.SongsStyle
import me.spica27.spicamusic.addons.library.rememberSongsStyle
import me.spica27.spicamusic.addons.mainscreen.AddonBarSpace
import me.spica27.spicamusic.addons.mainscreen.rememberAddonSubBarTop
import me.spica27.spicamusic.addons.mainscreen.rememberMainScreenUiActive
import me.spica27.spicamusic.artwork.artwork
import me.spica27.spicamusic.common.entity.Album
import me.spica27.spicamusic.common.entity.Artist
import me.spica27.spicamusic.common.entity.Song
import me.spica27.spicamusic.feature.library.domain.PlayHistoryUseCases
import me.spica27.spicamusic.ui.artistdetail.ArtistDetailScreen
import me.spica27.spicamusic.ui.artistdetail.ArtistDetailViewModel
import me.spica27.spicamusic.ui.home.page.MusicSongRow
import me.spica27.spicamusic.ui.navigation.AlbumDetailRoute
import me.spica27.spicamusic.ui.navigation.LocalBackStack
import me.spica27.spicamusic.ui.navigation.SongMenuRoute
import me.spica27.spicamusic.ui.player.LocalPlayerViewModel
import me.spica27.spicamusic.ui.theme.LayoutTokens
import me.spica27.spicamusic.ui.widget.AudioCover
import me.spica27.spicamusic.ui.widget.displayName
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf
import kotlin.math.roundToInt

private const val SHORT_LIST = 10
private const val GRID_COLUMNS = 3

/** Last loaded play counts, so coming back to the page shows the same order at once. */
private var lastPlayCounts: Map<Long, Long>? = null

/**
 * Hook target for AppEntryProvider: the new artist page while the Main screen UI is on,
 * the original artist page otherwise.
 */
@Composable
fun ArtistPageOrOriginal(artist: Artist) {
    if (rememberMainScreenUiActive() == true) ArtistPageScreen(artist) else ArtistDetailScreen(artist)
}

/**
 * New artist page: header, info line, most played songs, Albums, Appears on, Composed and
 * Lyrics by. Song lists use the Songs view settings and album grids the Albums view settings.
 */
@Composable
private fun ArtistPageScreen(artist: Artist) {
    val backStack = LocalBackStack.current
    val viewModel: ArtistDetailViewModel =
        koinViewModel(key = "ArtistDetailViewModel_${artist.artistId}") { parametersOf(artist.artistId) }
    val content by viewModel.content.collectAsStateWithLifecycle()
    val history = koinInject<PlayHistoryUseCases>()
    val playCounts by produceState(lastPlayCounts, history) {
        val loaded = history.getTopSongsByDuration(Int.MAX_VALUE).associate { it.songId to it.playCount }
        lastPlayCounts = loaded
        value = loaded
    }

    // Most played first. The list arrives sorted A-Z and the sort is stable, so songs with the
    // same count (and never played songs, at the end) stay A-Z.
    val songs =
        remember(content, playCounts) {
            val counts = playCounts
            if (counts == null) {
                emptyList()
            } else {
                content?.songs.orEmpty().sortedByDescending { counts[it.mediaStoreId] ?: 0L }
            }
        }
    val albums = content?.albums.orEmpty()
    val appearances = content?.appearances.orEmpty()
    val composed = content?.composedSongs.orEmpty()
    val written = content?.writtenSongs.orEmpty()
    // An artist who only composes or writes plays those songs.
    val playList = songs.ifEmpty { composed }.ifEmpty { written }

    var songsOpen by rememberSaveable { mutableStateOf(false) }
    var composedOpen by rememberSaveable { mutableStateOf(false) }
    var writtenOpen by rememberSaveable { mutableStateOf(false) }

    val playerViewModel = LocalPlayerViewModel.current
    val currentMediaItem by playerViewModel.currentMediaItem.collectAsStateWithLifecycle()
    val isPlaying by playerViewModel.isPlaying.collectAsStateWithLifecycle()
    val playingId = currentMediaItem?.mediaId
    val fromArtist =
        remember(playingId, content) {
            playingId != null &&
                content?.let { c ->
                    (c.songs + c.composedSongs + c.writtenSongs).any { it.mediaStoreId.toString() == playingId }
                } == true
        }

    val songsStyle = rememberSongsStyle()
    val gridStyle = rememberMoreFromStyle()
    val listState = rememberLazyListState()
    val barTop = rememberAddonSubBarTop()
    val statusBar = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()

    val titleSongs = stringResource(R.string.artist_page_songs)
    val titleAlbums = stringResource(R.string.artist_page_albums)
    val titleAppears = stringResource(R.string.artist_page_appears_on)
    val titleComposed = stringResource(R.string.artist_page_composed)
    val titleWritten = stringResource(R.string.artist_page_lyrics_by)

    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = statusBar + (barTop ?: 48.dp)),
        ) {
            item(key = "head", contentType = "head") {
                ArtistPageHead(
                    artist = artist,
                    albumCount = albums.size,
                    songs = content?.songs.orEmpty(),
                    playing = fromArtist && isPlaying,
                    enabled = playList.isNotEmpty(),
                    onPlay = {
                        if (fromArtist) {
                            viewModel.togglePlayPause()
                        } else {
                            playerViewModel.updatePlaylistWithSongs(playList, autoStart = true)
                        }
                    },
                    onShuffle = {
                        playerViewModel.updatePlaylistWithSongs(playList.shuffled(), autoStart = true)
                    },
                )
            }

            fun songSection(
                id: String,
                title: String,
                list: List<Song>,
                open: Boolean,
                onToggle: () -> Unit,
            ) = songList(
                id = id,
                title = title,
                songs = list,
                open = open,
                onToggle = onToggle,
                style = songsStyle,
                playingId = playingId,
                onClick = { viewModel.playSongInList(it, list) },
                onMore = { backStack.add(SongMenuRoute(it)) },
            )

            songSection("songs", titleSongs, songs, songsOpen) { songsOpen = !songsOpen }
            albumGrid("albums", titleAlbums, albums, gridStyle) { backStack.add(AlbumDetailRoute(it)) }
            albumGrid("appears", titleAppears, appearances, gridStyle) { backStack.add(AlbumDetailRoute(it)) }
            songSection("composed", titleComposed, composed, composedOpen) { composedOpen = !composedOpen }
            songSection("written", titleWritten, written, writtenOpen) { writtenOpen = !writtenOpen }

            item(key = "bottom_space", contentType = "space") { AddonBarSpace() }
        }

        // Without the app top bar the page needs its own way back.
        if (barTop == null) {
            IconButton(
                onClick = { backStack.removeLastOrNull() },
                modifier = Modifier.padding(start = 4.dp, top = statusBar),
            ) {
                Icon(
                    Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.artist_page_back),
                )
            }
        }
    }
}

@Composable
private fun ArtistPageHead(
    artist: Artist,
    albumCount: Int,
    songs: List<Song>,
    playing: Boolean,
    enabled: Boolean,
    onPlay: () -> Unit,
    onShuffle: () -> Unit,
) {
    val resources = LocalContext.current.resources
    val minutes = (songs.sumOf { it.duration } / 60_000.0).roundToInt().coerceAtLeast(if (songs.isEmpty()) 0 else 1)
    val info =
        listOfNotNull(
            albumCount.takeIf { it > 0 }?.let { resources.getQuantityString(R.plurals.artist_page_album_count, it, it) },
            songs.size.takeIf { it > 0 }?.let { resources.getQuantityString(R.plurals.artist_page_song_count, it, it) },
            minutes.takeIf { it > 0 }?.let { resources.getQuantityString(R.plurals.artist_page_minute_count, it, it) },
        ).joinToString(" · ")

    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        AudioCover(
            artwork = remember(artist) { artist.artwork() },
            modifier = Modifier.width(240.dp).aspectRatio(1f).clip(RoundedCornerShape(24.dp)),
        )
        Text(
            text = artist.displayName(),
            modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 18.dp),
            fontSize = 26.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Button(
                onClick = onPlay,
                enabled = enabled,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(16.dp),
                contentPadding = PaddingValues(vertical = 14.dp),
            ) {
                Icon(if (playing) Icons.Default.Pause else Icons.Default.PlayArrow, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(stringResource(if (playing) R.string.artist_page_pause else R.string.artist_page_play))
            }
            FilledTonalButton(
                onClick = onShuffle,
                enabled = enabled,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(16.dp),
                contentPadding = PaddingValues(vertical = 14.dp),
            ) {
                Icon(Icons.Default.Shuffle, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.artist_page_shuffle))
            }
        }
        Text(
            text = info,
            modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 16.dp),
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            letterSpacing = 0.5.sp,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun ArtistSectionTitle(text: String) {
    Text(
        text = text,
        modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 28.dp, bottom = 12.dp),
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onBackground,
    )
}

/** A titled song list: 10 rows, and a More button for the rest. Nothing when the list is empty. */
private fun LazyListScope.songList(
    id: String,
    title: String,
    songs: List<Song>,
    open: Boolean,
    onToggle: () -> Unit,
    style: SongsStyle?,
    playingId: String?,
    onClick: (Song) -> Unit,
    onMore: (Song) -> Unit,
) {
    if (songs.isEmpty()) return
    item(key = "${id}_title", contentType = "section_title") { ArtistSectionTitle(title) }
    val shown = if (open) songs.size else minOf(songs.size, SHORT_LIST)
    items(
        count = shown,
        key = { index -> "$id:${songs[index].mediaStoreId}" },
        contentType = { "song" },
    ) { index ->
        val song = songs[index]
        MusicSongRow(
            song = song,
            isPlaying = playingId == song.mediaStoreId.toString(),
            onClick = { onClick(song) },
            onLongClick = { onMore(song) },
            // The row is made to bleed out of this padding, as in the Songs view.
            modifier = Modifier.padding(horizontal = LayoutTokens.MusicHeaderHorizontalPadding),
            style = style,
        )
    }
    if (songs.size > SHORT_LIST) {
        item(key = "${id}_more", contentType = "more") {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                TextButton(onClick = onToggle) {
                    Text(stringResource(if (open) R.string.artist_page_show_less else R.string.artist_page_more))
                }
            }
        }
    }
}

/** A titled album grid with 3 per row. Nothing when there are no albums. */
private fun LazyListScope.albumGrid(
    id: String,
    title: String,
    albums: List<Album>,
    style: AlbumsStyle,
    onAlbumClick: (Album) -> Unit,
) {
    if (albums.isEmpty()) return
    item(key = "${id}_title", contentType = "section_title") { ArtistSectionTitle(title) }
    val rows = albums.chunked(GRID_COLUMNS)
    items(
        count = rows.size,
        key = { index -> "${id}_row_${rows[index].first().id}" },
        contentType = { "album_row" },
    ) { index ->
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = style.padding, end = style.padding, bottom = style.gapY),
            horizontalArrangement = Arrangement.spacedBy(style.gapX),
        ) {
            rows[index].forEach { album ->
                AlbumsStyledCard(
                    album = album,
                    style = style,
                    onClick = { onAlbumClick(album) },
                    modifier = Modifier.weight(1f),
                )
            }
            // A short last row keeps the same cell width.
            repeat(GRID_COLUMNS - rows[index].size) { Spacer(Modifier.weight(1f)) }
        }
    }
}
