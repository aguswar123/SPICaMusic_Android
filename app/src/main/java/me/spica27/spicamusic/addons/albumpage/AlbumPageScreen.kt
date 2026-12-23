package me.spica27.spicamusic.addons.albumpage

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.layout.LazyLayoutCacheWindow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layoutId
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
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
import me.spica27.spicamusic.ui.widget.artistDisplay
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf
import kotlin.math.roundToInt

private val LIST_GAP = 16.dp

/**
 * The head of the page, one list item: room for the cover (drawn behind the list by
 * [AlbumCoverArt]), with the title block at [titleOffset] from the cover's bottom edge (negative
 * values pull the title block up over the cover).
 * The "On cover" bubbles (if any) sit 10dp above the title block.
 */
@Composable
private fun AlbumPageHead(
    titleOffset: Dp,
    modifier: Modifier = Modifier,
    showOnCover: Boolean,
    onCover: @Composable () -> Unit,
    header: @Composable () -> Unit,
) {
    Layout(
        modifier = modifier,
        content = {
            if (showOnCover) Box(Modifier.layoutId("onCover")) { onCover() }
            Box(Modifier.layoutId("header")) { header() }
        },
    ) { measurables, constraints ->
        val width = constraints.maxWidth
        val coverHeight = (width * COVER_RATIO).roundToInt()
        val headerPlaceable =
            measurables.first { it.layoutId == "header" }
                .measure(Constraints(minWidth = width, maxWidth = width))
        val onCoverPlaceable =
            measurables.firstOrNull { it.layoutId == "onCover" }
                ?.measure(Constraints(maxWidth = width))
        val headerY = (coverHeight + titleOffset.roundToPx()).coerceAtLeast(0)
        val height = maxOf(coverHeight, headerY + headerPlaceable.height)

        layout(width, height) {
            onCoverPlaceable?.place(
                (width - onCoverPlaceable.width) / 2,
                headerY - 10.dp.roundToPx() - onCoverPlaceable.height,
            )
            headerPlaceable.place(0, headerY)
        }
    }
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
 * New album page: the cover, the title block, the Play and Shuffle buttons, the info bubbles,
 * the song list and More from artist.
 * The song list uses the Songs view settings and More from artist uses the Albums view settings.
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

    // Keeps the items round the screen made (as the AETHER album page does).
    val listState =
        rememberLazyListState(cacheWindow = LazyLayoutCacheWindow(ahead = 1200.dp, behind = 1200.dp))
    val coverBlur = rememberAlbumCoverBlur(v)
    val coverMotion = rememberAlbumCoverMotion(v)
    // Saved, so the cover is placed right when you come back to a scrolled page.
    var headHeight by rememberSaveable { mutableIntStateOf(0) }
    var rowHeight by rememberSaveable { mutableIntStateOf(0) }
    val gapPx = with(LocalDensity.current) { LIST_GAP.toPx() }
    // How far the page has scrolled: the head, then the gap, then song rows of one height.
    val scrolled =
        remember(listState, gapPx, songs.size) {
            {
                val index = listState.firstVisibleItemIndex
                val before =
                    when (index) {
                        0 -> 0f
                        1 -> headHeight.toFloat()
                        else -> headHeight + gapPx + (index - 2).coerceAtMost(songs.size) * rowHeight
                    }
                before + listState.firstVisibleItemScrollOffset
            }
        }
    var pageWidth by rememberSaveable { mutableIntStateOf(0) }
    if (v.getValue(AlbumPageOpt.TopBarOn) >= 0.5f) {
        AlbumPageTopBarLink(album.id, v.getValue(AlbumPageOpt.TopBarHeight)) {
            albumTopBarProgress(scrolled(), pageWidth * COVER_RATIO)
        }
    }
    Box(
        Modifier
            .fillMaxSize()
            .onSizeChanged { pageWidth = it.width }
            .background(MaterialTheme.colorScheme.background),
    ) {
        // The cover and its blur, behind the list.
        Box(Modifier.fillMaxWidth().wrapContentHeight(Alignment.Top, unbounded = true)) {
            AlbumCoverArt(coverArtwork, coverBlur, coverMotion, scrolled) {
                AlbumPageInstantCover(coverArtwork)
            }
        }
        // No overscrollEffect is given: the list uses the system's own overscroll (the stretch on
        // Android 12+). The cover is behind the list, so it does not stretch.
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(0.dp),
        ) {
            // The head: room for the cover + "On cover" bubbles + title + bubbles + buttons, in one item. The title
            // position slider moves the title block (and so everything below it) from the cover's bottom.
            item(key = "head", contentType = "head") {
                AlbumPageHead(
                    modifier = Modifier.onSizeChanged { headHeight = it.height },
                    titleOffset = titleY.dp,
                    showOnCover = bubblePos == AlbumBubblePos.OnCover,
                    onCover = {
                        AlbumPageBubbles(
                            album = album,
                            songs = songs,
                            values = v,
                            onCover = true,
                        )
                    },
                    header = {
                        Column(Modifier.fillMaxWidth()) {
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
                            if (bubblePos == AlbumBubblePos.AboveButtons) {
                                AlbumPageBubbles(
                                    album = album,
                                    songs = songs,
                                    values = v,
                                    onCover = false,
                                    modifier = Modifier.padding(top = 14.dp),
                                )
                            }
                            AlbumPageButtons(
                                songs = songs,
                                viewModel = viewModel,
                                values = v,
                                modifier = Modifier.padding(top = 16.dp),
                            )
                            if (bubblePos == AlbumBubblePos.BelowButtons) {
                                AlbumPageBubbles(
                                    album = album,
                                    songs = songs,
                                    values = v,
                                    onCover = false,
                                    modifier = Modifier.padding(top = 14.dp),
                                )
                            }
                        }
                    },
                )
            }
            item(key = "list_gap", contentType = "gap") {
                Spacer(Modifier.height(LIST_GAP))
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
                    // The last row has no divider, so it is not the one measured.
                    modifier =
                        if (index == songs.lastIndex) Modifier else Modifier.onSizeChanged { rowHeight = it.height },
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
