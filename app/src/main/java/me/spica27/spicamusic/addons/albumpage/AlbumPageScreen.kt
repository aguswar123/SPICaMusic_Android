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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.layout.LazyLayoutCacheWindow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Placeable
import androidx.compose.ui.layout.layoutId
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import dev.chrisbanes.haze.ExperimentalHazeApi
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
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
 * The head of the page, one list item (as the cover is in the AETHER album page): the 3:4 cover is
 * always its full height, and the title block sits on top of it at [titleOffset] from the cover's
 * bottom edge (negative values pull the title block up over the cover). The cover scrolls with the
 * page, is never hidden, and the stock overscroll stretches it together with the list.
 * The "On cover" bubbles (if any) sit 10dp above the title block.
 * The optional haze (Haze v2 blur) is a layer from [AlbumHaze.top] to [AlbumHaze.down], measured from
 * the top of the cover. It may reach below the head, behind the song list: the list is drawn above
 * it, so only the background is blurred. The page background under the cover and a fade at the
 * cover's bottom are Haze sources too, so the cover melts into the background.
 */
@Composable
private fun AlbumPageHead(
    titleOffset: Dp,
    cover: @Composable () -> Unit,
    showOnCover: Boolean,
    onCover: @Composable () -> Unit,
    header: @Composable () -> Unit,
    haze: AlbumHaze? = null,
    hazeState: HazeState? = null,
) {
    Layout(
        content = {
            Box(Modifier.layoutId("cover")) { cover() }
            if (haze != null && hazeState != null) {
                Box(Modifier.layoutId("fill")) { AlbumPageHazeFill(hazeState) }
                Box(Modifier.layoutId("fade")) { AlbumPageHazeFade(hazeState) }
                Box(Modifier.layoutId("haze")) { AlbumPageHaze(state = hazeState, haze = haze) }
            }
            if (showOnCover) Box(Modifier.layoutId("onCover")) { onCover() }
            Box(Modifier.layoutId("header")) { header() }
        },
    ) { measurables, constraints ->
        val width = constraints.maxWidth
        val coverHeight = (width * 4f / 3f).roundToInt()
        val coverPlaceable =
            measurables.first { it.layoutId == "cover" }
                .measure(Constraints.fixed(width, coverHeight))
        val headerPlaceable =
            measurables.first { it.layoutId == "header" }
                .measure(Constraints(minWidth = width, maxWidth = width))
        val onCoverPlaceable =
            measurables.firstOrNull { it.layoutId == "onCover" }
                ?.measure(Constraints(maxWidth = width))
        val headerY = (coverHeight + titleOffset.roundToPx()).coerceAtLeast(0)
        val height = maxOf(coverHeight, headerY + headerPlaceable.height)

        // Haze layers. They may reach below the head (over the song list); they are only drawn there.
        var fillPlaceable: Placeable? = null
        var fadePlaceable: Placeable? = null
        var hazePlaceable: Placeable? = null
        var fadeHeight = 0
        var hazeTop = 0
        if (haze != null && hazeState != null) {
            val downPx = haze.down.roundToPx()
            val fillHeight = (downPx - coverHeight).coerceAtLeast(0)
            if (fillHeight > 0) {
                fillPlaceable =
                    measurables.firstOrNull { it.layoutId == "fill" }
                        ?.measure(Constraints.fixed(width, fillHeight))
            }
            fadeHeight = minOf(haze.fade.roundToPx(), coverHeight).coerceAtLeast(0)
            if (fadeHeight > 0) {
                fadePlaceable =
                    measurables.firstOrNull { it.layoutId == "fade" }
                        ?.measure(Constraints.fixed(width, fadeHeight))
            }
            hazeTop = haze.top.roundToPx().coerceAtLeast(0)
            val hazeHeight = (downPx - hazeTop).coerceAtLeast(0)
            if (hazeHeight > 0) {
                hazePlaceable =
                    measurables.firstOrNull { it.layoutId == "haze" }
                        ?.measure(Constraints.fixed(width, hazeHeight))
            }
        }
        layout(width, height) {
            coverPlaceable.place(0, 0)
            fillPlaceable?.place(0, coverHeight)
            fadePlaceable?.place(0, coverHeight - fadeHeight)
            hazePlaceable?.place(0, hazeTop)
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
 * New album page: the 3:4 cover, the title block, the Play and Shuffle buttons, the info bubbles,
 * the song list and More from artist.
 * The song list uses the Songs view settings and More from artist uses the Albums view settings.
 * The cover haze blurs the bottom of the cover and the background under it. The scroll effects follow in the next patches.
 */
@OptIn(ExperimentalFoundationApi::class, ExperimentalHazeApi::class)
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
    val haze = albumHazeOf(v)
    val hazeState = rememberHazeState()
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

    // Keeps the items round the screen made (as the AETHER album page does), so the cover is not
    // made again while you scroll near it.
    val listState =
        rememberLazyListState(cacheWindow = LazyLayoutCacheWindow(ahead = 1200.dp, behind = 1200.dp))
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        // No overscrollEffect is given: the list uses the system's own overscroll (the stretch on
        // Android 12+), as the AETHER album page does. The cover is inside the list, so it stretches too.
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(0.dp),
        ) {
            // The head: cover + "On cover" bubbles + title + bubbles + buttons, in one item. The title
            // position slider moves the title block (and so everything below it) from the cover's bottom.
            item(key = "head", contentType = "head") {
                AlbumPageHead(
                    titleOffset = titleY.dp,
                    haze = haze,
                    hazeState = hazeState,
                    cover = {
                        AudioCover(
                            artwork = coverArtwork,
                            modifier =
                                Modifier
                                    .fillMaxSize()
                                    .then(if (haze != null) Modifier.hazeSource(hazeState) else Modifier),
                        )
                    },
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
