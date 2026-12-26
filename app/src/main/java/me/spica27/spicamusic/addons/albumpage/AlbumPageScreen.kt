package me.spica27.spicamusic.addons.albumpage

import me.spica27.spicamusic.addons.animation.rememberPageLanded
import dev.chrisbanes.haze.rememberHazeState
import me.spica27.spicamusic.addons.artwork.AlbumArtworkHost
import me.spica27.spicamusic.addons.artwork.ArtistVideoCover
import me.spica27.spicamusic.addons.artwork.artworkTarget
import me.spica27.spicamusic.addons.artwork.rememberArtistLogo
import me.spica27.spicamusic.addons.artwork.rememberArtistVideo
import me.spica27.spicamusic.addons.colordodge.rememberColorDodgeArtistLogo
import me.spica27.spicamusic.addons.colorfulx.ColorfulXAlbumTheme
import me.spica27.spicamusic.addons.colorfulx.ColorfulXArtistGradient
import me.spica27.spicamusic.addons.colorfulx.isColorfulXArtist
import me.spica27.spicamusic.addons.mainscreen.hazeBarsSource
import me.spica27.spicamusic.addons.mainscreen.rememberHazeBars
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import me.spica27.spicamusic.ui.widget.rememberIOSOverScrollEffect
import androidx.compose.foundation.rememberOverscrollEffect
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.layout.LazyLayoutCacheWindow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.layoutId
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import me.spica27.spicamusic.addons.fonts.LocalFontRoles
import me.spica27.spicamusic.addons.fonts.FontRole
import androidx.compose.ui.unit.sp
import me.spica27.spicamusic.addons.colordodge.rememberColorDodgeAlbumTitle
import androidx.compose.ui.text.font.FontWeight
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlin.math.roundToInt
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

private val LIST_GAP = 16.dp
private val TITLE_TOP_PADDING = 18.dp
private val BUTTONS_TOP_PADDING = 16.dp

/**
 * The head of the page, one list item: room for the cover (drawn behind the list by
 * [AlbumCoverArt]), with the title block at [titleOffset] from the cover's bottom edge (negative
 * values pull the title block up over the cover).
 * The "On cover" bubbles (if any) sit 10dp above the title block.
 */
@Composable
internal fun AlbumPageHead(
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
                // The title has TITLE_TOP_PADDING inside the header. The bubbles end BUTTONS_TOP_PADDING
                // above its text, the same space as between the title and the buttons.
                headerY + (TITLE_TOP_PADDING - BUTTONS_TOP_PADDING).roundToPx() - onCoverPlaceable.height,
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
    if (rememberMainScreenUiActive() == true) {
        ColorfulXAlbumTheme(album) { AlbumPageScreen(album) } // add-on hook
    } else {
        AlbumDetailScreen(album)
    }
    AlbumArtworkHost(album)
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
    val landed = rememberPageLanded() // song rows, More from artist and video wait until the page has opened
    val viewModel: AlbumDetailViewModel =
        koinViewModel(key = "AlbumDetailViewModel_${album.id}") { parametersOf(album.id) }
    val songs by viewModel.songs.collectAsStateWithLifecycle()
    val otherAlbums by viewModel.otherAlbums.collectAsStateWithLifecycle()
    val v = rememberAlbumPageValues()

    val coverArtwork = album.artwork()
    val artworkTarget = album.artworkTarget()
    val nameLogo = rememberArtistLogo(artworkTarget)
    val logoDodge = rememberColorDodgeArtistLogo()
    val nameSize = v.getValue(AlbumPageOpt.NameSize)
    val artistSize = v.getValue(AlbumPageOpt.ArtistSize)
    val nameGap = v.getValue(AlbumPageOpt.NameGap)
    val titleY = v.getValue(AlbumPageOpt.TitleY)
    val showArtist = v.getValue(AlbumPageOpt.ShowArtist) >= 0.5f
    val place = v.getValue(AlbumPageOpt.TextAlign).roundToInt()
    val bubblePos = bubblePosOf(v)
    // What the glass bubbles and buttons look through: the page background and the cover, not the list.
    val glassBackdrop = if (isGlassBubbles(v) || isGlassButtons(v)) rememberLayerBackdrop() else null
    val bubbleBackdrop = glassBackdrop.takeIf { isGlassBubbles(v) }
    val songsStyle = rememberAlbumSongsStyle()
    val moreFromStyle = rememberMoreFromStyle()
    val artistName = album.artistDisplay()
    val playerViewModel = LocalPlayerViewModel.current
    val currentMediaItem by playerViewModel.currentMediaItem.collectAsStateWithLifecycle()
    val playingMediaId = currentMediaItem?.mediaId
    // Keeps the items round the screen made (as the AETHER album page does).
    val listState =
        rememberLazyListState(cacheWindow = LazyLayoutCacheWindow(ahead = 1200.dp, behind = 1200.dp))
    val coverBlur = rememberAlbumCoverBlur(v)
    val coverMotion = rememberAlbumCoverMotion(v)
    // Saved, so the cover is placed right when you come back to a scrolled page.
    var headHeight by rememberSaveable { mutableIntStateOf(0) }
    val listening = rememberAlbumListening()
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
    val topBarOn = v.getValue(AlbumPageOpt.TopBarOn) >= 0.5f
    val titleFont = LocalFontRoles.current?.get(FontRole.AlbumTitle)
    val textStyle = LocalTextStyle.current
    val titleDodge = rememberColorDodgeAlbumTitle()
    val look =
        AlbumTitleLook(
            title = album.title,
            artist = if (showArtist) artistName else null,
            titleSize = nameSize * (titleFont?.scale ?: 1f),
            artistSize = artistSize,
            gap = nameGap,
            place = place.coerceIn(0, 2),
            style = textStyle,
            titleStyle =
                if (titleFont == null) {
                    textStyle
                } else {
                    textStyle.copy(
                        fontFamily = titleFont.family,
                        fontSynthesis = titleFont.synthesis,
                        // The script font joins its letters, so it is never spaced out.
                        letterSpacing = if (titleFont.script) 0.sp else textStyle.letterSpacing,
                    )
                },
            titleWeight = titleFont?.weight ?: FontWeight.Bold,
            dodge = titleDodge,
            logo = nameLogo,
            logoDodge = logoDodge,
        )
    // The title block's place in the page at rest. Saved, for coming back to a scrolled page.
    var restX by rememberSaveable { mutableIntStateOf(0) }
    var restY by rememberSaveable { mutableIntStateOf(0) }
    var restWidth by rememberSaveable { mutableIntStateOf(0) }
    val titleMeasure = remember { AlbumTitleMeasure() }
    val headCoordinates = remember { arrayOfNulls<LayoutCoordinates>(1) }
    val density = LocalDensity.current
    val statusBar = WindowInsets.statusBars.getTop(density)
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
    // The page's own picture for the top bar blur.
    val barHaze = rememberHazeBars()
    val barOn = topBarOn && rememberMainScreenUiActive() == true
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
            // The cover and its blur, behind the list.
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
                    val video = rememberArtistVideo(artworkTarget).takeIf { landed }
                    val videoHaze = rememberHazeState()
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
            // Normally the list uses the system's own overscroll (the stretch on Android 12+).
            // The cover is behind the list, so it does not stretch.
            // The system stretch draws the list into its own layer, where the Color Dodge title has
            // nothing to blend with. With it on, the page bounces instead (it only moves the list).
            val overscroll =
                if (titleDodge != null) rememberIOSOverScrollEffect(Orientation.Vertical) else rememberOverscrollEffect()
            LazyColumn(
                state = listState,
                overscrollEffect = overscroll,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(0.dp),
            ) {
                // The head: room for the cover + "On cover" bubbles + title + bubbles + buttons, in one item. The title
                // position slider moves the title block (and so everything below it) from the cover's bottom.
                item(key = "head", contentType = "head") {
                    AlbumPageHead(
                        modifier =
                            Modifier
                                .onSizeChanged { headHeight = it.height }
                                .onPlaced { headCoordinates[0] = it },
                        titleOffset = titleY.dp,
                        showOnCover = bubblePos == AlbumBubblePos.OnCover,
                        onCover = {
                            AlbumPageBubbles(
                                songs = songs,
                                values = v,
                                onCover = true,
                                backdrop = bubbleBackdrop,
                            )
                        },
                        header = {
                            Column(Modifier.fillMaxWidth()) {
                                AlbumTitleBlock(
                                    look,
                                    Modifier
                                        .fillMaxWidth()
                                        .padding(start = 20.dp, end = 20.dp, top = TITLE_TOP_PADDING)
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
                                        songs = songs,
                                        values = v,
                                        onCover = false,
                                        backdrop = bubbleBackdrop,
                                        modifier = Modifier.padding(top = 14.dp),
                                    )
                                }
                                AlbumPageButtons(
                                    backdrop = glassBackdrop.takeIf { isGlassButtons(v) },
                                    songs = songs,
                                    viewModel = viewModel,
                                    values = v,
                                    modifier = Modifier.padding(top = BUTTONS_TOP_PADDING),
                                )
                                AlbumPageInfoLine(album, artistName, songs, v)
                                if (bubblePos == AlbumBubblePos.BelowButtons) {
                                    AlbumPageBubbles(
                                        songs = songs,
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
                item(key = "list_gap", contentType = "gap") {
                    Spacer(Modifier.height(LIST_GAP))
                }
                items(
                    count = if (landed) songs.size else 0,
                    key = { index -> songs[index].mediaStoreId },
                    contentType = { "song" },
                ) { index ->
                    val song = songs[index]
                    AlbumPageSongRow(
                        song = song,
                        listening = listening,
                        albumArtist = album.artist,
                        isPlaying = playingMediaId == song.mediaStoreId.toString(),
                        isLast = index == songs.lastIndex,
                        isFirst = index == 0,
                        spacingAdjust = v.getValue(AlbumPageOpt.SongSpacing).dp,
                        outerDividers = v.getValue(AlbumPageOpt.SongOuterDividers) >= 0.5f,
                        showTrack = v.getValue(AlbumPageOpt.TrackShow) >= 0.5f,
                        trackGap = v.getValue(AlbumPageOpt.TrackGap).dp,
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
                    albums = if (landed) otherAlbums else emptyList(),
                    style = moreFromStyle,
                    titleAlign =
                        when (v.getValue(AlbumPageOpt.MoreAlign).roundToInt()) {
                            1 -> TextAlign.Center
                            2 -> TextAlign.End
                            else -> TextAlign.Start
                        },
                    onAlbumClick = { backStack.add(AlbumDetailRoute(it)) },
                )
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
