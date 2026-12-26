package me.spica27.spicamusic.addons.artistpage

import me.spica27.spicamusic.addons.animation.rememberPageLanded
import androidx.compose.runtime.CompositionLocalProvider
import dev.chrisbanes.haze.rememberHazeState
import me.spica27.spicamusic.addons.albumpage.AlbumPageTopBar
import me.spica27.spicamusic.addons.albumpage.ArtistCoverGroups
import me.spica27.spicamusic.addons.albumpage.LocalCoverGroups
import me.spica27.spicamusic.addons.artwork.ArtistArtworkHost
import me.spica27.spicamusic.addons.artwork.ArtistVideoCover
import me.spica27.spicamusic.addons.artwork.artworkTarget
import me.spica27.spicamusic.addons.artwork.rememberArtistLogo
import me.spica27.spicamusic.addons.artwork.rememberArtistVideo
import me.spica27.spicamusic.addons.colordodge.rememberColorDodgeArtistLogo
import me.spica27.spicamusic.addons.colorfulx.ColorfulXArtistGradient
import me.spica27.spicamusic.addons.colorfulx.ColorfulXArtistTheme
import me.spica27.spicamusic.addons.colorfulx.isColorfulXArtist
import me.spica27.spicamusic.addons.mainscreen.hazeBarsSource
import me.spica27.spicamusic.addons.mainscreen.rememberHazeBars
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberOverscrollEffect
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import kotlin.math.roundToInt
import me.spica27.spicamusic.R
import me.spica27.spicamusic.addons.albumpage.AlbumBubblePos
import me.spica27.spicamusic.addons.albumpage.AlbumCoverArt
import me.spica27.spicamusic.addons.albumpage.AlbumPageBubbles
import me.spica27.spicamusic.addons.albumpage.AlbumPageButtonsRow
import me.spica27.spicamusic.addons.albumpage.AlbumPageHead
import me.spica27.spicamusic.addons.albumpage.AlbumPageInfoText
import me.spica27.spicamusic.addons.albumpage.AlbumPageInstantCover
import me.spica27.spicamusic.addons.albumpage.AlbumPageOpt
import me.spica27.spicamusic.addons.albumpage.AlbumTitleBar
import me.spica27.spicamusic.addons.albumpage.AlbumTitleBlock
import me.spica27.spicamusic.addons.albumpage.AlbumTitleDock
import me.spica27.spicamusic.addons.albumpage.AlbumTitleLook
import me.spica27.spicamusic.addons.albumpage.AlbumTitleMeasure
import me.spica27.spicamusic.addons.albumpage.COVER_RATIO
import me.spica27.spicamusic.addons.albumpage.albumTopBarProgress
import me.spica27.spicamusic.addons.albumpage.bubblePosOf
import me.spica27.spicamusic.addons.albumpage.isGlassBubbles
import me.spica27.spicamusic.addons.albumpage.isGlassButtons
import me.spica27.spicamusic.addons.albumpage.rememberAlbumCoverBlur
import me.spica27.spicamusic.addons.albumpage.rememberAlbumCoverMotion
import me.spica27.spicamusic.addons.albumpage.rememberAlbumSongsStyle
import me.spica27.spicamusic.addons.albumpage.rememberMoreFromStyle
import me.spica27.spicamusic.addons.colordodge.rememberColorDodgeAlbumTitle
import me.spica27.spicamusic.addons.fonts.FontRole
import me.spica27.spicamusic.addons.fonts.LocalFontRoles
import me.spica27.spicamusic.addons.library.AlbumsStyle
import me.spica27.spicamusic.addons.library.AlbumsStyledCard
import me.spica27.spicamusic.addons.library.SongsStyle
import me.spica27.spicamusic.addons.mainscreen.AddonBarSpace
import me.spica27.spicamusic.addons.mainscreen.rememberMainScreenUiActive
import me.spica27.spicamusic.artwork.artwork
import me.spica27.spicamusic.common.entity.Album
import me.spica27.spicamusic.common.entity.Artist
import me.spica27.spicamusic.common.entity.Song
import me.spica27.spicamusic.feature.library.domain.PlayHistoryUseCases
import me.spica27.spicamusic.ui.artistdetail.ArtistDetailScreen
import me.spica27.spicamusic.ui.artistdetail.ArtistDetailViewModel
import me.spica27.spicamusic.ui.navigation.AlbumDetailRoute
import me.spica27.spicamusic.ui.navigation.LocalBackStack
import me.spica27.spicamusic.ui.navigation.SongMenuRoute
import me.spica27.spicamusic.ui.player.LocalPlayerViewModel
import me.spica27.spicamusic.ui.widget.displayName
import me.spica27.spicamusic.ui.widget.rememberIOSOverScrollEffect
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

private const val SHORT_LIST = 10
private const val GRID_COLUMNS = 3
private const val MAX_SUMMED_ITEMS = 40

/**
 * Hook target for AppEntryProvider: the new artist page while the Main screen UI is on,
 * the original artist page otherwise.
 */
@Composable
fun ArtistPageOrOriginal(artist: Artist) {
    if (rememberMainScreenUiActive() == true) {
        ColorfulXArtistTheme(artist) { ArtistPageScreen(artist) } // add-on hook
    } else {
        ArtistDetailScreen(artist)
    }
    ArtistArtworkHost(artist)
}

/**
 * New artist page: header, info line, most listened songs, Albums, Appears on, Composed and
 * Lyrics by. Song lists use the Songs view settings and album grids the Albums view settings.
 */
@Composable
private fun ArtistPageScreen(artist: Artist) {
    val backStack = LocalBackStack.current
    val viewModel: ArtistDetailViewModel =
        koinViewModel(key = "ArtistDetailViewModel_${artist.artistId}") { parametersOf(artist.artistId) }
    val content by viewModel.content.collectAsStateWithLifecycle()
    val history = koinInject<PlayHistoryUseCases>()
    // Time listened per song (ms). A song that is not in the map was never played.
    val listened by produceState(ArtistPageIndex.listened, history) {
        val loaded = history.getTopSongsByDuration(Int.MAX_VALUE).associate { it.songId to it.totalDuration }
        ArtistPageIndex.listened = loaded
        value = loaded
    }

    // Longest listened first. The list arrives sorted A-Z and the sort is stable, so ties (and
    // never played songs, at the end) stay A-Z.
    val songs =
        remember(content, listened) {
            val times = listened
            if (times == null) {
                emptyList()
            } else {
                content?.songs.orEmpty().sortedByDescending { times[it.mediaStoreId] ?: -1L }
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

    val songsStyle = rememberAlbumSongsStyle()
    val showListened = rememberShowListeningTime()
    val outerDividers = rememberArtistOuterDividers()
    val titleSpacing = rememberArtistTitleSpacing()
    var rowHeight by rememberSaveable { mutableIntStateOf(0) }
    val gridStyle = rememberMoreFromStyle()
    val listState = rememberLazyListState()
    val landed = rememberPageLanded() // sections and video wait until the page has opened

    // Header: the album page's parts, with the artist page's own settings.
    val v = rememberArtistPageValues()
    val sections = rememberArtistSections()
    val artistName = artist.displayName()
    val nameLogo = rememberArtistLogo(artist.artworkTarget())
    val coverArtwork = artist.artwork()
    val glassBackdrop = if (isGlassBubbles(v) || isGlassButtons(v)) rememberLayerBackdrop() else null
    val bubbleBackdrop = glassBackdrop.takeIf { isGlassBubbles(v) }
    val coverBlur = rememberAlbumCoverBlur(v)
    val coverMotion = rememberAlbumCoverMotion(v)
    val bubblePos = bubblePosOf(v)
    val headSongs = content?.songs.orEmpty().ifEmpty { playList }

    // How far the page has scrolled, from the measured heights of the items above the first one.
    var headHeight by rememberSaveable { mutableIntStateOf(0) }
    val itemSizes = remember { HashMap<Int, Int>() }
    val scrolled =
        remember(listState, itemSizes) {
            {
                val first = listState.firstVisibleItemIndex
                listState.layoutInfo.visibleItemsInfo.forEach { itemSizes[it.index] = it.size }
                var sum = listState.firstVisibleItemScrollOffset.toFloat()
                if (first > 0) {
                    // Far down only "past the cover" matters, so the sum is kept short.
                    sum += headHeight
                    for (index in 1 until minOf(first, MAX_SUMMED_ITEMS)) sum += itemSizes[index] ?: 0
                }
                sum
            }
        }

    var pageWidth by rememberSaveable { mutableIntStateOf(0) }
    var restX by rememberSaveable { mutableIntStateOf(0) }
    var restY by rememberSaveable { mutableIntStateOf(0) }
    var restWidth by rememberSaveable { mutableIntStateOf(0) }
    val titleMeasure = remember { AlbumTitleMeasure() }
    val headCoordinates = remember { arrayOfNulls<LayoutCoordinates>(1) }
    val density = LocalDensity.current
    val statusBar = WindowInsets.statusBars.getTop(density)
    val nameSize = v.getValue(AlbumPageOpt.NameSize)
    val titleFont = LocalFontRoles.current?.get(FontRole.AlbumTitle)
    val textStyle = LocalTextStyle.current
    val titleDodge = rememberColorDodgeAlbumTitle()
    val logoDodge = rememberColorDodgeArtistLogo()
    val look =
        AlbumTitleLook(
            title = artistName,
            artist = null,
            titleSize = nameSize * (titleFont?.scale ?: 1f),
            artistSize = v.getValue(AlbumPageOpt.ArtistSize),
            gap = v.getValue(AlbumPageOpt.NameGap),
            place = v.getValue(AlbumPageOpt.TextAlign).roundToInt().coerceIn(0, 2),
            style = textStyle,
            titleStyle =
                if (titleFont == null) {
                    textStyle
                } else {
                    textStyle.copy(
                        fontFamily = titleFont.family,
                        fontSynthesis = titleFont.synthesis,
                        letterSpacing = if (titleFont.script) 0.sp else textStyle.letterSpacing,
                    )
                },
            titleWeight = titleFont?.weight ?: FontWeight.Bold,
            dodge = titleDodge,
            logo = nameLogo,
            logoDodge = logoDodge,
        )
    val titleBar =
        with(density) {
            AlbumTitleBar(
                width = pageWidth.toFloat(),
                statusBar = statusBar.toFloat(),
                height = v.getValue(AlbumPageOpt.TopBarHeight).dp.toPx(),
                offset = v.getValue(AlbumPageOpt.TopBarOffset).dp.toPx(),
                left = v.getValue(AlbumPageOpt.TopBarLeft).dp.toPx(),
                right = v.getValue(AlbumPageOpt.TopBarRight).dp.toPx(),
                scale = v.getValue(AlbumPageOpt.TopBarTextSize) / nameSize,
                resizeFrom = v.getValue(AlbumPageOpt.TopBarResizeFrom) / 100f,
                margin = 24.dp.toPx(),
                guide = v.getValue(AlbumPageOpt.TopBarGuide) >= 0.5f,
            )
        }
    val dock =
        remember(look, titleBar, titleMeasure, scrolled) {
            AlbumTitleDock(look, titleBar, titleMeasure, { restX }, { restY }, { restWidth }, scrolled)
        }
    val topBarOn = v.getValue(AlbumPageOpt.TopBarOn) >= 0.5f
    // The page's own picture for the top bar blur.
    val barHaze = rememberHazeBars()
    val barOn = topBarOn && rememberMainScreenUiActive() == true

    // Section titles are short phrases with their own totals.
    val years = albums.map { it.year }.filter { it > 0 }
    val albumsTotal = pluralStringResource(R.plurals.artist_page_album_count, albums.size, albums.size)
    val titleAlbums =
        when {
            years.isEmpty() -> albumsTotal
            years.min() == years.max() -> stringResource(R.string.artist_page_title_albums_year, albumsTotal, years.min())
            else -> stringResource(R.string.artist_page_title_albums_years, albumsTotal, years.min(), years.max())
        }
    val titleAppears =
        stringResource(
            R.string.artist_page_title_appears,
            pluralStringResource(R.plurals.artist_page_album_count, appearances.size, appearances.size),
        )
    val titleComposed =
        stringResource(
            R.string.artist_page_title_composed,
            pluralStringResource(R.plurals.artist_page_song_count, composed.size, composed.size),
        )
    val titleWritten =
        stringResource(
            R.string.artist_page_title_lyrics,
            pluralStringResource(R.plurals.artist_page_song_count, written.size, written.size),
        )

    Box(
        Modifier
            .fillMaxSize()
            .onSizeChanged { pageWidth = it.width }
            .background(MaterialTheme.colorScheme.background),
    ) {
        Box(
            Modifier
                .matchParentSize()
                .then(if (barOn) Modifier.hazeBarsSource(barHaze) else Modifier)
                .background(MaterialTheme.colorScheme.background),
        ) {
            // The cover and its blur, behind the list. Glass bubbles and buttons look through this layer.
            val pageColor = MaterialTheme.colorScheme.background
            Box(
                Modifier
                    .matchParentSize()
                    .then(
                        if (glassBackdrop != null) {
                            Modifier.layerBackdrop(glassBackdrop).background(pageColor)
                        } else {
                            Modifier
                        },
                    ),
            ) {
                ColorfulXArtistGradient(Modifier.matchParentSize()) // add-on hook
                Box(Modifier.fillMaxWidth().wrapContentHeight(Alignment.Top, unbounded = true)) {
                    val video = rememberArtistVideo(artist.artworkTarget()).takeIf { landed }
                    val videoHaze = rememberHazeState()
                    CompositionLocalProvider(LocalCoverGroups provides ArtistCoverGroups) { // saved artist pictures only
                        AlbumCoverArt(coverArtwork, coverBlur, coverMotion, scrolled, live = videoHaze.takeIf { video != null }, clearFade = isColorfulXArtist()) {
                            if (video == null) {
                                AlbumPageInstantCover(coverArtwork)
                            } else {
                                ArtistVideoCover(video, scrolled, pageWidth, coverMotion?.parallax ?: 0f) {
                                    AlbumPageInstantCover(coverArtwork)
                                }
                            }
                        }
                    }
                }
            }
            val overscroll =
                if (titleDodge != null) rememberIOSOverScrollEffect(Orientation.Vertical) else rememberOverscrollEffect()
            LazyColumn(
                state = listState,
                overscrollEffect = overscroll,
                modifier = Modifier.fillMaxSize(),
            ) {
                item(key = "head", contentType = "head") {
                    AlbumPageHead(
                        modifier =
                            Modifier
                                .onSizeChanged { headHeight = it.height }
                                .onPlaced { headCoordinates[0] = it },
                        titleOffset = v.getValue(AlbumPageOpt.TitleY).dp,
                        showOnCover = bubblePos == AlbumBubblePos.OnCover,
                        onCover = {
                            AlbumPageBubbles(songs = headSongs, values = v, onCover = true, backdrop = bubbleBackdrop)
                        },
                        header = {
                            Column(Modifier.fillMaxWidth()) {
                                AlbumTitleBlock(
                                    look,
                                    Modifier
                                        .fillMaxWidth()
                                        .padding(start = 20.dp, end = 20.dp, top = 18.dp)
                                        .onPlaced { title ->
                                            headCoordinates[0]?.takeIf { it.isAttached }?.let { head ->
                                                val at = head.localPositionOf(title, Offset.Zero)
                                                restX = at.x.roundToInt()
                                                restY = at.y.roundToInt()
                                                restWidth = title.size.width
                                            }
                                        }.graphicsLayer { alpha = if (topBarOn && dock.inBar()) 0f else 1f },
                                )
                                if (bubblePos == AlbumBubblePos.AboveButtons) {
                                    AlbumPageBubbles(
                                        songs = headSongs,
                                        values = v,
                                        onCover = false,
                                        backdrop = bubbleBackdrop,
                                        modifier = Modifier.padding(top = 14.dp),
                                    )
                                }
                                AlbumPageButtonsRow(
                                    songs = playList,
                                    fromThisPage = fromArtist,
                                    onPlayClick = {
                                        if (fromArtist) {
                                            viewModel.togglePlayPause()
                                        } else if (playList.isNotEmpty()) {
                                            playerViewModel.updatePlaylistWithSongs(playList, autoStart = true)
                                        }
                                    },
                                    values = v,
                                    modifier = Modifier.padding(top = 16.dp),
                                    backdrop = glassBackdrop.takeIf { isGlassButtons(v) },
                                )
                                ArtistInfoLine(albums.size, content?.songs.orEmpty(), v)
                                if (bubblePos == AlbumBubblePos.BelowButtons) {
                                    AlbumPageBubbles(
                                        songs = headSongs,
                                        values = v,
                                        onCover = false,
                                        backdrop = bubbleBackdrop,
                                        modifier = Modifier.padding(top = 14.dp),
                                    )
                                }
                            }
                        },
                    )
                }

                val titleAlign =
                    when (v.getValue(AlbumPageOpt.MoreAlign).roundToInt()) {
                        1 -> TextAlign.Center
                        2 -> TextAlign.End
                        else -> TextAlign.Start
                    }

                // Song rows and album grids carry empty space of their own. It is taken off the title's
                // padding, so the gap above and under a title looks the same.
                val rowInset =
                if (rowHeight > 0 && songsStyle.albumSize > 0.dp) {
                    with(density) { (rowHeight.toDp() - songsStyle.albumSize) / 2 }.coerceAtLeast(0.dp)
                } else {
                    songsStyle.verticalPadding
                }
                // With the first and last divider on, a song list starts and ends at a line, not at its cover.
                val listEdge = if (outerDividers && songsStyle.showDividers) 0.dp else rowInset
                var spaceAbove = 0.dp

                fun titleSpace(below: Dp) =
                PaddingValues(
                    top = (titleSpacing - spaceAbove).coerceAtLeast(0.dp),
                    bottom = (titleSpacing - below).coerceAtLeast(0.dp),
                )

                fun songSection(
                    id: String,
                    title: String?,
                    list: List<Song>,
                    open: Boolean,
                    onToggle: () -> Unit,
                ) {
                    songList(
                        id = id,
                        titlePadding = titleSpace(listEdge),
                        onRowHeight = { rowHeight = it },
                        title = title,
                        titleAlign = titleAlign,
                        songs = list,
                        open = open,
                        onToggle = onToggle,
                        style = songsStyle,
                        playingId = playingId,
                        artistName = artist.name,
                        // Nothing is shown until the times are loaded.
                        listened = listened.takeIf { showListened },
                        outerDividers = outerDividers,
                        onClick = { viewModel.playSongInList(it, list) },
                        onMore = { backStack.add(SongMenuRoute(it)) },
                    )
                    // The Show all line has the lower half of its text under it.
                    if (list.isNotEmpty()) spaceAbove = if (list.size > SHORT_LIST) SHOW_ALL_UNDER_LINE else listEdge
                }

                fun gridSection(
                    id: String,
                    title: String,
                    list: List<Album>,
                ) {
                    albumGrid(id, title, titleAlign, titleSpace(0.dp), list, gridStyle) { backStack.add(AlbumDetailRoute(it)) }
                    if (list.isNotEmpty()) spaceAbove = gridStyle.gapY
                }

                // The sections wait until the page has opened.
                if (landed) {
                    songSection("songs", null, songs.takeIf { ArtistSection.Songs in sections }.orEmpty(), songsOpen) { songsOpen = !songsOpen }
                    gridSection("albums", titleAlbums, albums.takeIf { ArtistSection.Albums in sections }.orEmpty())
                    gridSection("appears", titleAppears, appearances.takeIf { ArtistSection.AppearsOn in sections }.orEmpty())
                    songSection("composed", titleComposed, composed.takeIf { ArtistSection.Composed in sections }.orEmpty(), composedOpen) { composedOpen = !composedOpen }
                    songSection("written", titleWritten, written.takeIf { ArtistSection.Lyrics in sections }.orEmpty(), writtenOpen) { writtenOpen = !writtenOpen }
                }

                item(key = "bottom_space", contentType = "space") { AddonBarSpace() }
            }
        }
        if (barOn) {
            AlbumPageTopBar(barHaze, v.getValue(AlbumPageOpt.TopBarHeight), dock) {
                albumTopBarProgress(scrolled(), pageWidth * COVER_RATIO)
            }
        }
    }
}

/** "5 Albums · 33 Songs · 130 Minutes", in the album page's info line style. */
@Composable
private fun ArtistInfoLine(
    albumCount: Int,
    songs: List<Song>,
    values: Map<AlbumPageOpt, Float>,
) {
    if (values.getValue(AlbumPageOpt.InfoShow) < 0.5f) return
    val resources = LocalContext.current.resources
    val minutes = (songs.sumOf { it.duration } / 60_000.0).roundToInt().coerceAtLeast(if (songs.isEmpty()) 0 else 1)
    val line =
        listOfNotNull(
            albumCount.takeIf { it > 0 }?.let { resources.getQuantityString(R.plurals.artist_page_album_count, it, it) },
            songs.size.takeIf { it > 0 }?.let { resources.getQuantityString(R.plurals.artist_page_song_count, it, it) },
            minutes.takeIf { it > 0 }?.let { resources.getQuantityString(R.plurals.artist_page_minute_count, it, it) },
        ).joinToString(" · ")
    AlbumPageInfoText(line, values)
}

@Composable
private fun ArtistSectionTitle(
    text: String,
    align: TextAlign,
    padding: PaddingValues,
) {
    // Styled as the info line; its place and spacing come from the Section titles settings.
    AlbumPageInfoText(
        line = text,
        values = rememberArtistPageValues(),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(padding),
        textAlign = align,
    )
}

/** A song list: 10 rows, and a More button for the rest. Without a [title] it starts with a small gap.
 * Nothing when the list is empty. */
private fun LazyListScope.songList(
    id: String,
    titlePadding: PaddingValues,
    onRowHeight: (Int) -> Unit,
    title: String?,
    titleAlign: TextAlign,
    songs: List<Song>,
    open: Boolean,
    onToggle: () -> Unit,
    style: SongsStyle,
    playingId: String?,
    artistName: String,
    listened: Map<Long, Long>?,
    outerDividers: Boolean,
    onClick: (Song) -> Unit,
    onMore: (Song) -> Unit,
) {
    if (songs.isEmpty()) return
    item(key = "${id}_title", contentType = "section_title") {
        if (title == null) Spacer(Modifier.height(16.dp)) else ArtistSectionTitle(title, titleAlign, titlePadding)
    }
    val shown = if (open) songs.size else minOf(songs.size, SHORT_LIST)
    val hasMore = songs.size > SHORT_LIST
    items(
        count = shown,
        key = { index -> "$id:${songs[index].mediaStoreId}" },
        contentType = { "song" },
    ) { index ->
        val song = songs[index]
        ArtistPageSongRow(
            song = song,
            artistName = artistName,
            // Above the Show all line the last row keeps to one line.
            listening =
                if (listened == null || (hasMore && index == shown - 1)) null else listeningText(listened[song.mediaStoreId]),
            isPlaying = playingId == song.mediaStoreId.toString(),
            style = style,
            isFirst = index == 0,
            // The last row on screen, so it follows More and Show less.
            isLast = index == shown - 1,
            outerDividers = outerDividers,
            // With Show all, the divider under the last row is the one holding that text.
            textBelow = hasMore,
            onClick = { onClick(song) },
            onMore = { onMore(song) },
            // The last row can be shorter, so it is not the one measured.
            modifier = if (index == shown - 1) Modifier else Modifier.onSizeChanged { onRowHeight(it.height) },
        )
    }
    if (hasMore) {
        item(key = "${id}_more", contentType = "more") {
            ArtistShowAllDivider(
                text =
                    if (open) {
                        stringResource(R.string.artist_page_show_less)
                    } else {
                        stringResource(R.string.artist_page_show_all, songs.size)
                    },
                style = style,
                onClick = onToggle,
            )
        }
    }
}

/** A titled album grid with 3 per row. Nothing when there are no albums. */
private fun LazyListScope.albumGrid(
    id: String,
    title: String,
    titleAlign: TextAlign,
    titlePadding: PaddingValues,
    albums: List<Album>,
    style: AlbumsStyle,
    onAlbumClick: (Album) -> Unit,
) {
    if (albums.isEmpty()) return
    item(key = "${id}_title", contentType = "section_title") { ArtistSectionTitle(title, titleAlign, titlePadding) }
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
