package me.spica27.spicamusic.addons.albumpage

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.OverscrollEffect
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.overscroll
import androidx.compose.foundation.rememberOverscrollEffect
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import me.spica27.spicamusic.addons.mainscreen.AddonBarSpace
import me.spica27.spicamusic.addons.mainscreen.rememberMainScreenUiActive
import me.spica27.spicamusic.artwork.artwork
import me.spica27.spicamusic.common.entity.Album
import me.spica27.spicamusic.ui.albumdetail.AlbumDetailScreen
import me.spica27.spicamusic.ui.albumdetail.AlbumDetailViewModel
import me.spica27.spicamusic.ui.navigation.AlbumDetailRoute
import me.spica27.spicamusic.ui.navigation.LocalBackStack
import me.spica27.spicamusic.ui.navigation.SongMenuRoute
import me.spica27.spicamusic.ui.player.LocalPlayerViewModel
import me.spica27.spicamusic.ui.widget.AudioCover
import me.spica27.spicamusic.ui.widget.artistDisplay
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf
import kotlin.math.roundToInt

/**
 * Hands the list's scroll and fling to [real], but draws nothing itself. The real effect is drawn
 * once, on the whole page (cover and list together), so the cover stretches with the list.
 */
private class PageOverscrollRelay(
    private val real: OverscrollEffect,
) : OverscrollEffect by real {
    override val node: DelegatableNode = object : Modifier.Node() {}
}

/**
 * Hook target for AppEntryProvider: the new album page while the Main screen UI is on,
 * the original album page otherwise.
 */
@Composable
fun AlbumPageOrOriginal(album: Album) {
    if (rememberMainScreenUiActive() == true) AlbumPageScreen(album) else AlbumDetailScreen(album)
}

/**
 * New album page: the 3:4 cover, the title block, the Play and Shuffle buttons, the info bubbles,
 * the song list and More from artist.
 * The song list uses the Songs view settings and More from artist uses the Albums view settings.
 * The cover haze and the scroll effects follow in the next patches.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AlbumPageScreen(album: Album) {
    val backStack = LocalBackStack.current
    val viewModel: AlbumDetailViewModel =
        koinViewModel(key = "AlbumDetailViewModel_${album.id}") { parametersOf(album.id) }
    val songs by viewModel.songs.collectAsStateWithLifecycle()
    val otherAlbums by viewModel.otherAlbums.collectAsStateWithLifecycle()
    val v = rememberAlbumPageValues()

    val coverArtwork = remember(album) { album.artwork() }
    val nameSize = v.getValue(AlbumPageOpt.NameSize)
    val artistSize = v.getValue(AlbumPageOpt.ArtistSize)
    val nameGap = v.getValue(AlbumPageOpt.NameGap)
    val titleY = v.getValue(AlbumPageOpt.TitleY)
    val showArtist = v.getValue(AlbumPageOpt.ShowArtist) >= 0.5f
    val place = v.getValue(AlbumPageOpt.TextAlign).roundToInt()
    val bubblePos = bubblePosOf(v)
    val songsStyle = rememberAlbumSongsStyle()
    val moreFromStyle = rememberMoreFromStyle()
    val artistName = album.artistDisplay()
    val playerViewModel = LocalPlayerViewModel.current
    val currentMediaItem by playerViewModel.currentMediaItem.collectAsStateWithLifecycle()
    val playingMediaId = currentMediaItem?.mediaId
    val horizontal =
        when (place) {
            0 -> Alignment.Start
            2 -> Alignment.End
            else -> Alignment.CenterHorizontally
        }
    val textAlign =
        when (place) {
            0 -> TextAlign.Start
            2 -> TextAlign.End
            else -> TextAlign.Center
        }

    val listState = rememberLazyListState()
    // The system's own overscroll (the stretch on Android 12+), as in the AETHER album page. It is
    // drawn on the whole page below, so the cover stretches with the list.
    val pageOverscroll: OverscrollEffect? = rememberOverscrollEffect()
    val listOverscroll = remember(pageOverscroll) { pageOverscroll?.let { PageOverscrollRelay(it) } }
    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .then(if (pageOverscroll != null) Modifier.overscroll(pageOverscroll) else Modifier),
    ) {
        val coverHeight = maxWidth * 4f / 3f
        val topSpace = (coverHeight + titleY.dp).coerceAtLeast(0.dp)
        val topSpacePx = with(LocalDensity.current) { topSpace.roundToPx() }
        // The cover is one layer behind the list. It is never removed while you scroll: it is only
        // moved up with the content (a draw-time move, no recomposition), so a future animated (MP4)
        // cover keeps its player and never has to start again. This is also how Mochy does it.
        Box(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .height(coverHeight)
                    .graphicsLayer {
                        // How far the list is scrolled: item 0 is the empty cover room, item 1 the title.
                        val distance =
                            when (listState.firstVisibleItemIndex) {
                                0 -> listState.firstVisibleItemScrollOffset.toFloat()
                                1 -> (topSpacePx + listState.firstVisibleItemScrollOffset).toFloat()
                                else -> size.height
                            }
                        translationY = -distance.coerceIn(0f, size.height)
                    },
        ) {
            AudioCover(artwork = coverArtwork, modifier = Modifier.fillMaxSize())
        }
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            overscrollEffect = listOverscroll,
            contentPadding = PaddingValues(0.dp),
        ) {
            // Empty room for the cover (the cover itself is drawn behind the list, see above). The
            // title position slider changes this height, so everything below moves with the title.
            // The "On cover" bubbles sit at the bottom of this room, 10dp above the title.
            item(key = "top", contentType = "top") {
                Box(
                    modifier = Modifier.fillMaxWidth().height(topSpace),
                    contentAlignment = Alignment.BottomCenter,
                ) {
                    if (bubblePos == AlbumBubblePos.OnCover) {
                        AlbumPageBubbles(
                            album = album,
                            songs = songs,
                            values = v,
                            onCover = true,
                            modifier = Modifier.padding(bottom = 10.dp),
                        )
                    }
                }
            }
            item(key = "title", contentType = "title") {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 18.dp),
                    horizontalAlignment = horizontal,
                ) {
                    Text(
                        text = album.title,
                        fontSize = nameSize.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = textAlign,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    if (showArtist) {
                        Text(
                            text = album.artistDisplay(),
                            fontSize = artistSize.sp,
                            fontWeight = FontWeight.Medium,
                            textAlign = textAlign,
                            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f),
                            modifier = Modifier.padding(top = nameGap.dp),
                        )
                    }
                }
            }
            if (bubblePos == AlbumBubblePos.AboveButtons) {
                item(key = "bubbles", contentType = "bubbles") {
                    AlbumPageBubbles(
                        album = album,
                        songs = songs,
                        values = v,
                        onCover = false,
                        modifier = Modifier.padding(top = 14.dp),
                    )
                }
            }
            item(key = "buttons", contentType = "buttons") {
                AlbumPageButtons(
                    songs = songs,
                    viewModel = viewModel,
                    values = v,
                    modifier = Modifier.padding(top = 16.dp),
                )
            }
            if (bubblePos == AlbumBubblePos.BelowButtons) {
                item(key = "bubbles", contentType = "bubbles") {
                    AlbumPageBubbles(
                        album = album,
                        songs = songs,
                        values = v,
                        onCover = false,
                        modifier = Modifier.padding(top = 14.dp),
                    )
                }
            }
            item(key = "list_gap", contentType = "gap") {
                Spacer(Modifier.height(16.dp))
            }
            items(
                count = songs.size,
                key = { index -> songs[index].mediaStoreId },
                contentType = { "song" },
            ) { index ->
                val song = songs[index]
                AlbumPageSongRow(
                    song = song,
                    albumArtist = album.artist,
                    isPlaying = playingMediaId == song.mediaStoreId.toString(),
                    isLast = index == songs.lastIndex,
                    style = songsStyle,
                    onClick = { viewModel.playSongInList(song) },
                    onMore = { backStack.add(SongMenuRoute(song)) },
                )
            }
            albumPageMoreFrom(
                artistName = artistName,
                albums = otherAlbums,
                style = moreFromStyle,
                onAlbumClick = { backStack.add(AlbumDetailRoute(it)) },
            )
            item(key = "bottom_space", contentType = "space") { AddonBarSpace() }
        }
    }
}
