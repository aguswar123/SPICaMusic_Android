@file:Suppress("FunctionName")

package me.spica27.spicamusic.ui.home.page

import me.spica27.spicamusic.addons.fonts.textShadow
import me.spica27.spicamusic.addons.fonts.textColor
import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.updateTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.MutatePriority
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.stopScroll
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.FormatListNumbered
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Scanner
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SortByAlpha
import androidx.compose.material.icons.rounded.MusicNote
import me.spica27.spicamusic.addons.animation.KeepAliveTabs
import me.spica27.spicamusic.addons.animation.LocalPageVisible
import me.spica27.spicamusic.addons.animation.LocalStillPages
import me.spica27.spicamusic.addons.animation.rememberRowsAnimation
import me.spica27.spicamusic.addons.animation.rowsOffsetSpec
import me.spica27.spicamusic.addons.debug.DebugLog
import me.spica27.spicamusic.addons.icons.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import me.spica27.spicamusic.R
import me.spica27.spicamusic.artwork.artwork
import me.spica27.spicamusic.common.entity.Album
import me.spica27.spicamusic.common.entity.Artist
import me.spica27.spicamusic.common.entity.Song
import me.spica27.spicamusic.addons.library.AlbumCornerRef
import me.spica27.spicamusic.addons.library.AlbumsStyledCard
import me.spica27.spicamusic.addons.library.CellMotion
import me.spica27.spicamusic.addons.library.ArtistsStyledCard
import me.spica27.spicamusic.addons.library.gridCell
import me.spica27.spicamusic.addons.library.rememberArtistsStyle
import me.spica27.spicamusic.addons.thumbnails.ThumbGroup
import me.spica27.spicamusic.addons.artistpage.listeningText
import me.spica27.spicamusic.addons.library.SongsCover
import me.spica27.spicamusic.addons.library.SongsListening
import me.spica27.spicamusic.addons.library.SongsListeningLine
import me.spica27.spicamusic.addons.library.SongsTitleRow
import me.spica27.spicamusic.addons.library.SongsTitleTag
import me.spica27.spicamusic.addons.library.rememberSongsListening
import me.spica27.spicamusic.addons.library.SongsDuration
import me.spica27.spicamusic.addons.library.SongsOneLineText
import me.spica27.spicamusic.addons.library.SongsGap
import me.spica27.spicamusic.addons.library.SongsMoreButton
import me.spica27.spicamusic.addons.library.SongsStyle
import me.spica27.spicamusic.addons.library.addonScrollbar
import me.spica27.spicamusic.addons.library.rememberAddonMusicSort
import me.spica27.spicamusic.addons.library.rememberRowsMotion
import me.spica27.spicamusic.addons.library.rowsLayer
import me.spica27.spicamusic.addons.library.rememberAlbumsStyle
import me.spica27.spicamusic.addons.library.rememberSongEdge
import me.spica27.spicamusic.addons.library.rememberSongsStyle
import me.spica27.spicamusic.ui.dialog.SortMenuOption
import me.spica27.spicamusic.addons.topbar.LocalTopBarHost
import me.spica27.spicamusic.ui.home.HomeViewModel
import me.spica27.spicamusic.ui.navigation.AlbumDetailRoute
import me.spica27.spicamusic.ui.navigation.ArtistDetailRoute
import me.spica27.spicamusic.ui.navigation.LocalBackStack
import me.spica27.spicamusic.ui.navigation.PopupAnchor
import me.spica27.spicamusic.ui.navigation.ScannerRoute
import me.spica27.spicamusic.ui.navigation.SongMenuRoute
import me.spica27.spicamusic.ui.navigation.AddonSortMenuRoute
import me.spica27.spicamusic.ui.navigation.SortMenuDialogRoute
import me.spica27.spicamusic.ui.player.LocalPlayerViewModel
import me.spica27.spicamusic.ui.theme.ENTRANCE_GATE_MILLIS
import me.spica27.spicamusic.ui.theme.EaseOutEmphasized
import me.spica27.spicamusic.ui.theme.LayoutTokens
import me.spica27.spicamusic.ui.theme.LocalReducedMotion
import me.spica27.spicamusic.ui.theme.ScaleEnterFrom
import me.spica27.spicamusic.ui.theme.ScaleExitTo
import me.spica27.spicamusic.ui.theme.Shapes
import me.spica27.spicamusic.ui.theme.Spacing
import me.spica27.spicamusic.ui.theme.entrance
import me.spica27.spicamusic.ui.widget.AnimatedCursorTextField
import me.spica27.spicamusic.ui.widget.AudioCover
import me.spica27.spicamusic.ui.widget.artistDisplay
import me.spica27.spicamusic.ui.widget.clickHighlight
import me.spica27.spicamusic.ui.widget.combinedClickHighlight
import me.spica27.spicamusic.ui.widget.displayName
import me.spica27.spicamusic.ui.widget.rememberIOSOverScrollEffect
import org.koin.compose.viewmodel.koinActivityViewModel
import androidx.compose.foundation.layout.offset

/** 音乐页：歌曲 / 专辑 / 歌手浏览 */

/** 大标题收缩距离上限 */
private val MastheadCollapseDistance = 140.dp

/** 分类标签和工具按钮的最小触控尺寸 */
private val ControlHeight = 48.dp

/** 列表行封面尺寸 */
private val RowCoverSize = 48.dp

/** 首屏入场槽位：刊头 0、工具栏 1，条目从 2 起 */
private const val ENTRANCE_ORDER_ITEM_BASE = 2
private const val ENTRANCE_MAX_ORDER = 10
private const val SEARCH_DEBOUNCE_MILLIS = 300L
private const val SEARCH_TRANSITION_MILLIS = 240
private const val SEARCH_REVEAL_DELAY_MILLIS = 48

/** 搜索、排序等列表更新使用短淡入淡出；标签切换由 entrance 负责入场。 */
private val ItemFadeInSpec = tween<Float>(durationMillis = 160, easing = LinearOutSlowInEasing)
private val ItemFadeOutSpec = tween<Float>(durationMillis = 100, easing = LinearEasing)

/** 条目重排平稳归位，不越过目标位置或回弹。 */
private val ItemPlacementSpringSpec =
    spring<IntOffset>(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = Spring.StiffnessMedium,
        visibilityThreshold = IntOffset.VisibilityThreshold,
    )

@Immutable
private enum class MusicBrowserTab(
    @param:StringRes val titleRes: Int,
    @param:StringRes val searchHintRes: Int,
    @param:StringRes val foundRes: Int,
) {
    Songs(
        titleRes = R.string.music_tab_songs,
        searchHintRes = R.string.music_search_songs_hint,
        foundRes = R.string.music_found_songs,
    ),
    Albums(
        titleRes = R.string.music_tab_albums,
        searchHintRes = R.string.music_search_albums_hint,
        foundRes = R.string.music_found_albums,
    ),
    Artists(
        titleRes = R.string.music_tab_artists,
        searchHintRes = R.string.music_search_artists_hint,
        foundRes = R.string.music_found_artists,
    ),
}

// 各标签页的排序方式。

@Immutable
private enum class SongSortMode(
    val option: SortMenuOption,
    val comparator: Comparator<Song>,
) {
    TitleAsc(
        SortMenuOption("title_asc", R.string.sort_song_title_az, Icons.Default.SortByAlpha),
        compareBy(String.CASE_INSENSITIVE_ORDER) { it.displayName },
    ),
    TitleDesc(
        SortMenuOption("title_desc", R.string.sort_song_title_za, Icons.Default.SortByAlpha),
        compareBy(String.CASE_INSENSITIVE_ORDER, Song::displayName).reversed(),
    ),
    ArtistAsc(
        SortMenuOption("artist_asc", R.string.sort_song_artist_az, Icons.Default.Person),
        compareBy(String.CASE_INSENSITIVE_ORDER) { it.artist },
    ),
    ArtistDesc(
        SortMenuOption("artist_desc", R.string.sort_song_artist_za, Icons.Default.Person),
        compareBy(String.CASE_INSENSITIVE_ORDER, Song::artist).reversed(),
    ),
    DurationAsc(
        SortMenuOption("duration_asc", R.string.sort_song_duration_asc, Icons.Default.Schedule),
        compareBy { it.duration },
    ),
    DurationDesc(
        SortMenuOption("duration_desc", R.string.sort_song_duration_desc, Icons.Default.Schedule),
        compareByDescending { it.duration },
    ),
}

@Immutable
private enum class AlbumSortMode(
    val option: SortMenuOption,
    val comparator: Comparator<Album>,
) {
    TitleAsc(
        SortMenuOption("title_asc", R.string.sort_album_title_az, Icons.Default.SortByAlpha),
        compareBy(String.CASE_INSENSITIVE_ORDER) { it.title },
    ),
    TitleDesc(
        SortMenuOption("title_desc", R.string.sort_album_title_za, Icons.Default.SortByAlpha),
        compareBy(String.CASE_INSENSITIVE_ORDER, Album::title).reversed(),
    ),
    ArtistAsc(
        SortMenuOption("artist_asc", R.string.sort_album_artist_az, Icons.Default.Person),
        compareBy(String.CASE_INSENSITIVE_ORDER) { it.artist },
    ),
    ArtistDesc(
        SortMenuOption("artist_desc", R.string.sort_album_artist_za, Icons.Default.Person),
        compareBy(String.CASE_INSENSITIVE_ORDER, Album::artist).reversed(),
    ),
    CountDesc(
        SortMenuOption("count_desc", R.string.sort_album_count_desc, Icons.Default.FormatListNumbered),
        compareByDescending { it.numberOfSongs },
    ),
    CountAsc(
        SortMenuOption("count_asc", R.string.sort_album_count_asc, Icons.Default.FormatListNumbered),
        compareBy { it.numberOfSongs },
    ),
}

@Immutable
private enum class ArtistSortMode(
    val option: SortMenuOption,
    val comparator: Comparator<Artist>,
) {
    NameAsc(
        SortMenuOption("name_asc", R.string.sort_artist_name_az, Icons.Default.SortByAlpha),
        compareBy(String.CASE_INSENSITIVE_ORDER) { it.name },
    ),
    NameDesc(
        SortMenuOption("name_desc", R.string.sort_artist_name_za, Icons.Default.SortByAlpha),
        compareBy(String.CASE_INSENSITIVE_ORDER, Artist::name).reversed(),
    ),
    CountDesc(
        SortMenuOption("count_desc", R.string.sort_artist_count_desc, Icons.Default.FormatListNumbered),
        compareByDescending { it.songCount },
    ),
    CountAsc(
        SortMenuOption("count_asc", R.string.sort_artist_count_asc, Icons.Default.FormatListNumbered),
        compareBy { it.songCount },
    ),
}

@Composable
fun MusicPage(
    bottomContentPadding: Dp = 0.dp,
    active: Boolean = true,
) {
    val backStack = LocalBackStack.current
    val homeViewModel: HomeViewModel = koinActivityViewModel()
    val playerViewModel = LocalPlayerViewModel.current
    // Add-on hook (Top bar): when it is on, the bar replaces the masthead and the toolbar.
    val topBarHost = LocalTopBarHost.current
    // Add-on hook (kept-alive tabs): items stay still, and only the visible page acts.
    val stillPages = LocalStillPages.current
    val pageVisible = LocalPageVisible.current
    DebugLog.count("compose:MusicPage")
    val reducedMotion = LocalReducedMotion.current
    val itemPlacementSpec = if (reducedMotion || stillPages) null else ItemPlacementSpringSpec

    val allSongs by homeViewModel.allSongs.collectAsStateWithLifecycle()
    val currentMediaItem by playerViewModel.currentMediaItem.collectAsStateWithLifecycle()
    val playingMediaId = currentMediaItem?.mediaId

    // 专辑与艺人由应用按标签建立，同一位艺人的不同写法、多艺人署名都已合并
    val albums by homeViewModel.albums.collectAsStateWithLifecycle()
    val artists by homeViewModel.artists.collectAsStateWithLifecycle()
    val songSortId by homeViewModel.musicSongSortId.collectAsStateWithLifecycle()
    val albumSortId by homeViewModel.musicAlbumSortId.collectAsStateWithLifecycle()
    val artistSortId by homeViewModel.musicArtistSortId.collectAsStateWithLifecycle()
    val songSortMode =
        remember(songSortId) { SongSortMode.entries.firstOrNull { it.option.id == songSortId } ?: SongSortMode.TitleAsc }
    val albumSortMode =
        remember(albumSortId) { AlbumSortMode.entries.firstOrNull { it.option.id == albumSortId } ?: AlbumSortMode.TitleAsc }
    val artistSortMode =
        remember(artistSortId) { ArtistSortMode.entries.firstOrNull { it.option.id == artistSortId } ?: ArtistSortMode.NameAsc }

    var browseTab by rememberSaveable { mutableStateOf(MusicBrowserTab.Songs) }
    var searchTab by rememberSaveable { mutableStateOf(MusicBrowserTab.Songs) }
    var isSearchMode by rememberSaveable { mutableStateOf(false) }
    var requestSearchFocus by remember { mutableStateOf(false) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var debouncedQuery by rememberSaveable { mutableStateOf("") }

    val selectedTab = if (isSearchMode) searchTab else browseTab
    val songsGridState = rememberLazyGridState()
    // Add-on hook (new main screen): Albums and Artists keep their own scroll position, so
    // switching back to a sub-tab returns to where you were. Without the new UI there is one
    // shared browse list state, exactly as before.
    val albumsGridState = rememberLazyGridState()
    val artistsGridState = rememberLazyGridState()

    fun browseStateFor(tab: MusicBrowserTab): LazyGridState =
        if (!topBarHost.active) {
            songsGridState
        } else {
            when (tab) {
                MusicBrowserTab.Albums -> albumsGridState
                MusicBrowserTab.Artists -> artistsGridState
                else -> songsGridState
            }
        }

    val browseGridState = browseStateFor(browseTab)
    val searchGridState = rememberLazyGridState()
    val gridState = if (isSearchMode) searchGridState else browseGridState
    val scrollScope = key(gridState) { rememberCoroutineScope() }
    val searchTransition = updateTransition(isSearchMode, label = "musicSearchMode")

    // 刊头与工具栏只在首屏入场；列表在每次切换分类时重新入场。
    var playEntrance by remember { mutableStateOf(!stillPages) }
    var playItemEntrance by remember { mutableStateOf(!stillPages) }
    var itemEntranceReplayKey by remember { mutableIntStateOf(0) }
    LaunchedEffect(itemEntranceReplayKey) {
        delay(ENTRANCE_GATE_MILLIS)
        playEntrance = false
        playItemEntrance = false
    }
    val itemEntranceOrderBase = if (itemEntranceReplayKey == 0) ENTRANCE_ORDER_ITEM_BASE else 0
    val itemFadeInSpec = if (playItemEntrance || stillPages) null else ItemFadeInSpec

    fun selectTab(tab: MusicBrowserTab) {
        DebugLog.event("subtab", "select ${selectedTab.name} -> ${tab.name} search=$isSearchMode")
        if (tab == selectedTab) {
            scrollScope.launch { gridState.animateScrollToItem(0) }
            return
        }
        playEntrance = false
        playItemEntrance = !stillPages
        itemEntranceReplayKey++
        if (isSearchMode) {
            searchGridState.requestScrollToItem(0)
            searchTab = tab
        } else {
            if (topBarHost.active) {
                // The new list state of this sub-tab already holds its own position.
                DebugLog.event("subtab", "keep scroll of ${tab.name}: item ${browseStateFor(tab).firstVisibleItemIndex}")
            } else {
                // 工具栏已贴顶时，切换分类也从列表顶部开始浏览。
                browseGridState.requestScrollToItem(if (browseGridState.firstVisibleItemIndex > 0) 1 else 0)
            }
            browseTab = tab
        }
    }

    fun applySearchQuery(query: String) {
        if (debouncedQuery == query) return
        searchGridState.requestScrollToItem(0)
        debouncedQuery = query
    }

    LaunchedEffect(isSearchMode) {
        val previousGridState = if (isSearchMode) browseGridState else searchGridState
        // 两个网格在过渡中同时留在布局，停止旧网格的惯性滚动后再保留位置。
        if (previousGridState.isScrollInProgress) {
            previousGridState.stopScroll(MutatePriority.PreventUserInput)
        }
        if (isSearchMode) {
            snapshotFlow { searchQuery.trim() }.collectLatest { query ->
                if (query.isNotEmpty()) delay(SEARCH_DEBOUNCE_MILLIS)
                applySearchQuery(query)
            }
        }
    }

    val originalSongs = remember(allSongs, songSortMode) { allSongs.sortedWith(songSortMode.comparator) }
    val originalAlbums = remember(albums, albumSortMode) { albums.sortedWith(albumSortMode.comparator) }
    val originalArtists = remember(artists, artistSortMode) { artists.sortedWith(artistSortMode.comparator) }
    // Add-on hook (Main screen UI): its own sort orders. Null keeps the original ones.
    val addonSort = rememberAddonMusicSort(browseTab.ordinal, allSongs, albums, artists)
    val songsStyle = rememberSongsStyle()
    val songsListening = if (songsStyle != null) rememberSongsListening(playingMediaId) else null
    val albumsStyle = rememberAlbumsStyle()
    val artistsStyle = rememberArtistsStyle()
    val sortedSongs = addonSort?.songs ?: originalSongs
    val sortedAlbums = addonSort?.albums ?: originalAlbums
    val sortedArtists = addonSort?.artists ?: originalArtists
    val sortIsDefault =
        addonSort?.isDefault ?: when (browseTab) {
            MusicBrowserTab.Songs -> songSortMode == SongSortMode.TitleAsc
            MusicBrowserTab.Albums -> albumSortMode == AlbumSortMode.TitleAsc
            MusicBrowserTab.Artists -> artistSortMode == ArtistSortMode.NameAsc
        }

    val keyboardController = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    val dismissKeyboard = {
        keyboardController?.hide()
        focusManager.clearFocus()
    }

    fun enterSearch() {
        if (isSearchMode) return
        // 搜索独立保存分类和滚动位置，取消后直接恢复浏览现场。
        searchTab = browseTab
        searchGridState.requestScrollToItem(0)
        searchQuery = ""
        debouncedQuery = ""
        playEntrance = false
        playItemEntrance = false
        requestSearchFocus = true
        isSearchMode = true
    }

    fun exitSearch() {
        if (!isSearchMode) return
        dismissKeyboard()
        requestSearchFocus = false
        isSearchMode = false
        playItemEntrance = false
    }

    BackHandler(enabled = active && pageVisible && isSearchMode, onBack = ::exitSearch)

    LaunchedEffect(isSearchMode, searchGridState, keyboardController, focusManager) {
        if (isSearchMode) {
            // 仅在用户拖动时收键盘，筛选结果主动回到顶部时保留输入焦点。
            searchGridState.interactionSource.interactions.filterIsInstance<DragInteraction.Start>().collect {
                dismissKeyboard()
            }
        }
    }

    // 排序菜单按触发按钮在窗口中的位置显示。
    fun openSortMenu(anchor: PopupAnchor) {
        if (isSearchMode) return
        dismissKeyboard.invoke()
        // Add-on hook (Music sort): its own menu with order and sort fields.
        val addonMenu = addonSort?.menu
        if (addonMenu != null) {
            backStack.add(AddonSortMenuRoute(content = addonMenu, anchor = anchor))
            return
        }
        val route =
            when (browseTab) {
                MusicBrowserTab.Songs ->
                    SortMenuDialogRoute(
                        anchorIcon = Icons.AutoMirrored.Filled.Sort,
                        options = SongSortMode.entries.map { it.option },
                        selectedId = songSortMode.option.id,
                        onSelect = homeViewModel::setMusicSongSortId,
                        anchor = anchor,
                    )

                MusicBrowserTab.Albums ->
                    SortMenuDialogRoute(
                        anchorIcon = Icons.AutoMirrored.Filled.Sort,
                        options = AlbumSortMode.entries.map { it.option },
                        selectedId = albumSortMode.option.id,
                        onSelect = homeViewModel::setMusicAlbumSortId,
                        anchor = anchor,
                    )

                MusicBrowserTab.Artists ->
                    SortMenuDialogRoute(
                        anchorIcon = Icons.AutoMirrored.Filled.Sort,
                        options = ArtistSortMode.entries.map { it.option },
                        selectedId = artistSortMode.option.id,
                        onSelect = homeViewModel::setMusicArtistSortId,
                        anchor = anchor,
                    )
            }
        backStack.add(route)
    }

    LaunchedEffect(topBarHost.controls.musicView, topBarHost.controls.searching, topBarHost.controls.searchRequested, topBarHost.controls.sortRequest != null, pageVisible, selectedTab) {
        DebugLog.event("music", "topbar view=${topBarHost.controls.musicView} searching=${topBarHost.controls.searching} searchRequested=${topBarHost.controls.searchRequested} sortOpen=${topBarHost.controls.sortRequest != null} pageVisible=$pageVisible tab=$selectedTab")
    }

    // Add-on hook (Top bar): the top bar picks the view, starts search and opens the sort menu.
    LaunchedEffect(topBarHost.active, topBarHost.controls.musicView, pageVisible) {
        if (pageVisible && topBarHost.active) {
            val wanted = MusicBrowserTab.entries[topBarHost.controls.musicView.coerceIn(0, 2)]
            if (wanted != selectedTab) selectTab(wanted)
        }
    }
    LaunchedEffect(topBarHost.controls.searchRequested, pageVisible) {
        if (pageVisible && topBarHost.controls.searchRequested) {
            topBarHost.controls.searchRequested = false
            enterSearch()
        }
    }
    // Search through the top bar: its middle is the text field, so the old search layer stays hidden.
    LaunchedEffect(isSearchMode, pageVisible) {
        if (!pageVisible) return@LaunchedEffect
        topBarHost.controls.searching = isSearchMode
        if (!isSearchMode) topBarHost.controls.query = ""
    }
    LaunchedEffect(topBarHost.controls.query, pageVisible) {
        if (pageVisible && topBarHost.active && isSearchMode) searchQuery = topBarHost.controls.query
    }
    LaunchedEffect(topBarHost.controls.closeSearchRequested, pageVisible) {
        if (pageVisible && topBarHost.controls.closeSearchRequested) {
            topBarHost.controls.closeSearchRequested = false
            exitSearch()
        }
    }
    LaunchedEffect(topBarHost.controls.sortRequest, pageVisible) {
        val anchor = topBarHost.controls.sortRequest
        if (pageVisible && anchor != null) {
            topBarHost.controls.sortRequest = null
            openSortMenu(anchor)
        }
    }

    // 用户开始浏览时结束本轮入场，避免滚动中新出现或复用的条目继续等待入场。
    LaunchedEffect(gridState, itemEntranceReplayKey) {
        snapshotFlow { gridState.isScrollInProgress }
            .filter { it }
            .collect {
                playEntrance = false
                playItemEntrance = false
            }
    }

    Box(
        modifier =
            Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                // With the top bar on, the list runs up behind the status bar like the other pages.
                .then(if (topBarHost.active) Modifier else Modifier.statusBarsPadding())
                .imePadding(),
    ) {
        // 退场时保留结果和输入内容，画面收起后再清空。
        LaunchedEffect(isSearchMode, searchTransition) {
            if (!isSearchMode) {
                snapshotFlow { !searchTransition.currentState && !searchTransition.isRunning }.first { it }
                searchQuery = ""
                debouncedQuery = ""
            }
        }

        // The list body is a local function now, so it can be drawn from more than one place
        // (prepares keeping the Songs / Albums / Artists lists alive). Nothing else changed.
        @Composable
        fun MusicListContent(
            showingSearch: Boolean,
            visibilityScope: AnimatedVisibilityScope,
            // Set by the kept-alive sub-tab lists (new main screen): which list this is.
            tabOverride: MusicBrowserTab? = null,
        ) {
            val isTarget = showingSearch == isSearchMode
            // 保留退场画面，但播歌、进详情等触摸操作仅由目标网格接收。
            val inputModifier =
                if (isTarget) {
                    Modifier
                } else {
                    Modifier.clearAndSetSemantics {}.pointerInput(Unit) {
                        awaitPointerEventScope {
                            while (true) {
                                awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() }
                            }
                        }
                    }
                }
            val selectedTab = tabOverride ?: if (showingSearch) searchTab else browseTab
            DebugLog.count("grid:${if (showingSearch) "search" else "browse"}:${selectedTab.name}")
            val gridState =
                if (showingSearch) {
                    searchGridState
                } else if (tabOverride != null) {
                    browseStateFor(tabOverride)
                } else {
                    browseGridState
                }
            val filterQuery = if (showingSearch) debouncedQuery else ""
            val filteredSongs = remember(sortedSongs, filterQuery) { sortedSongs.filterSongsBy(filterQuery) }
            val filteredAlbums = remember(sortedAlbums, filterQuery) { sortedAlbums.filterAlbumsBy(filterQuery) }
            val filteredArtists = remember(sortedArtists, filterQuery) { sortedArtists.filterArtistsBy(filterQuery) }
            val visibleCount =
                when (selectedTab) {
                    MusicBrowserTab.Songs -> filteredSongs.size
                    MusicBrowserTab.Albums -> filteredAlbums.size
                    MusicBrowserTab.Artists -> filteredArtists.size
                }

            // Add-on hook (styled grid): the Albums / Artists tabs use their own column count and gap.
            val styledGrid =
                when (tabOverride ?: browseTab) {
                    MusicBrowserTab.Albums -> albumsStyle
                    MusicBrowserTab.Artists -> artistsStyle
                    else -> null
                }
            DebugLog.state("grid_columns_${selectedTab.name}", (styledGrid?.columns ?: 2).toString())
            // Add-on hook (rows animation): the cards slide (and scale) to their new place when the
            // grid count changes. rows is null while the animation is off: the cards just jump.
            val rowsAnim = rememberRowsAnimation()
            val rowsReduced = LocalReducedMotion.current
            val rows =
                rememberRowsMotion(
                    tab = tabOverride ?: browseTab,
                    columns = styledGrid?.columns,
                    anim = rowsAnim,
                    enabled = albumsStyle != null && rowsAnim.on && !rowsReduced,
                )
            LazyVerticalGrid(
                state = gridState,
                columns = GridCells.Fixed(styledGrid?.columns ?: 2),
                // Add-on hook (Music scrollbar): a thin thumb on the right edge.
                modifier =
                    Modifier.fillMaxSize().then(inputModifier).addonScrollbar(
                        state = gridState,
                        topInset = if (topBarHost.active) WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + topBarHost.contentTop else 0.dp,
                        bottomInset = bottomContentPadding,
                    ),
                contentPadding =
                    PaddingValues(
                        start = LayoutTokens.MusicHeaderHorizontalPadding,
                        end = LayoutTokens.MusicHeaderHorizontalPadding,
                        top = if (topBarHost.active) WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + topBarHost.contentTop else 0.dp,
                        bottom = bottomContentPadding + Spacing.Large,
                    ),
                horizontalArrangement = Arrangement.spacedBy(styledGrid?.gapX ?: Spacing.Medium),
                overscrollEffect = rememberIOSOverScrollEffect(Orientation.Vertical),
                userScrollEnabled = isTarget,
            ) {
                if (!showingSearch && !topBarHost.active) {
                    item(key = "masthead", span = { GridItemSpan(maxLineSpan) }, contentType = "masthead") {
                        val titleTransition =
                            if (reducedMotion) {
                                Modifier
                            } else {
                                with(visibilityScope) {
                                    val origin = TransformOrigin(0f, 0f)
                                    val enterSpec = tween<Float>(durationMillis = 210, easing = EaseOutEmphasized)
                                    val exitSpec = tween<Float>(durationMillis = 165, easing = EaseOutEmphasized)
                                    // 刊头回到左上角收起，与搜索框的缩放各自独立。
                                    Modifier.animateEnterExit(
                                        enter = fadeIn(enterSpec) + scaleIn(enterSpec, initialScale = 0.88f, transformOrigin = origin),
                                        exit = fadeOut(exitSpec) + scaleOut(exitSpec, targetScale = 0.88f, transformOrigin = origin),
                                        label = "musicSearchMasthead",
                                    )
                                }
                            }
                        MusicMasthead(
                            songsCount = allSongs.size,
                            albumsCount = albums.size,
                            artistsCount = artists.size,
                            modifier =
                                Modifier
                                    .padding(vertical = Spacing.Large)
                                    .entrance(order = 0, play = playEntrance)
                                    .then(titleTransition)
                                    .graphicsLayer {
                                        val t = mastheadCollapse(browseGridState)
                                        transformOrigin = TransformOrigin(0f, 0f)
                                        alpha = 1f - t
                                        translationY = -t * 16.dp.toPx()
                                        scaleX = 1f - 0.18f * t
                                        scaleY = 1f - 0.18f * t
                                    },
                        )
                    }
                }

                if (!topBarHost.active) stickyHeader(key = if (showingSearch) "search_controls" else "browse_controls", contentType = "music_controls") {
                    Column(
                        modifier =
                            Modifier
                                .bleedHorizontal(LayoutTokens.MusicHeaderHorizontalPadding)
                                .background(MaterialTheme.colorScheme.background)
                                .padding(horizontal = LayoutTokens.MusicHeaderHorizontalPadding),
                    ) {
                        if (showingSearch) {
                            val inputReady = active && isTarget && searchTransition.currentState && !searchTransition.isRunning
                            val fieldTransition =
                                if (reducedMotion) {
                                    Modifier
                                } else {
                                    with(visibilityScope) {
                                        val origin = TransformOrigin(0.5f, 0f)
                                        val enterSpec =
                                            tween<Float>(
                                                durationMillis = SEARCH_TRANSITION_MILLIS - SEARCH_REVEAL_DELAY_MILLIS,
                                                delayMillis = SEARCH_REVEAL_DELAY_MILLIS,
                                                easing = EaseOutEmphasized,
                                            )
                                        val exitSpec = tween<Float>(durationMillis = 145, easing = EaseOutEmphasized)
                                        Modifier.animateEnterExit(
                                            enter = fadeIn(enterSpec) + scaleIn(enterSpec, initialScale = 0.88f, transformOrigin = origin),
                                            exit = fadeOut(exitSpec) + scaleOut(exitSpec, targetScale = 0.90f, transformOrigin = origin),
                                            label = "musicSearchField",
                                        )
                                    }
                                }
                            MusicSearchBar(
                                query = searchQuery,
                                hint = stringResource(selectedTab.searchHintRes),
                                requestFocus = inputReady && requestSearchFocus,
                                inputEnabled = inputReady,
                                onFocusRequested = { requestSearchFocus = false },
                                onQueryChange = { if (isSearchMode) searchQuery = it },
                                onBack = ::exitSearch,
                                onClear = {
                                    searchQuery = ""
                                    applySearchQuery("")
                                },
                                onSubmit = {
                                    applySearchQuery(searchQuery.trim())
                                    dismissKeyboard()
                                },
                                modifier = Modifier.padding(top = Spacing.Small).then(fieldTransition),
                            )
                            MusicSearchCategories(
                                selectedTab = selectedTab,
                                resultLabel = if (filterQuery.isNotEmpty()) stringResource(selectedTab.foundRes, visibleCount) else null,
                                onSelect = { if (isTarget) selectTab(it) },
                            )
                        } else {
                            val actionsTransition =
                                if (reducedMotion) {
                                    Modifier
                                } else {
                                    with(visibilityScope) {
                                        Modifier.animateEnterExit(
                                            enter = fadeIn(tween(durationMillis = 140, delayMillis = 44, easing = EaseOutEmphasized)),
                                            exit = fadeOut(tween(durationMillis = 112, easing = EaseOutEmphasized)),
                                            label = "musicSearchActions",
                                        )
                                    }
                                }
                            MusicBrowseToolbar(
                                selectedTab = selectedTab,
                                sortActive = !sortIsDefault,
                                onSelect = { if (isTarget) selectTab(it) },
                                onSearch = ::enterSearch,
                                onSort = ::openSortMenu,
                                modifier = Modifier.entrance(order = 1, play = playEntrance),
                                actionsModifier = actionsTransition,
                            )
                        }
                    }
                }

                when (selectedTab) {
                    MusicBrowserTab.Songs -> {
                        if (filteredSongs.isEmpty()) {
                            item(key = "songs_empty", span = { GridItemSpan(maxLineSpan) }, contentType = "empty") {
                                MusicEmptyState(
                                    title =
                                        stringResource(
                                            if (allSongs.isEmpty()) {
                                                R.string.music_no_songs_title
                                            } else {
                                                R.string.music_empty_songs_title
                                            },
                                        ),
                                    subtitle =
                                        stringResource(
                                            if (allSongs.isEmpty()) {
                                                R.string.music_no_songs_subtitle
                                            } else {
                                                R.string.music_empty_songs_subtitle
                                            },
                                        ),
                                    actionLabel = stringResource(R.string.scan_local_music).takeIf { allSongs.isEmpty() },
                                    onActionClick =
                                        {
                                            backStack.add(ScannerRoute)
                                            Unit
                                        }.takeIf { allSongs.isEmpty() },
                                    modifier =
                                        Modifier
                                            .animateItem(
                                                fadeInSpec = itemFadeInSpec,
                                                placementSpec = null,
                                                fadeOutSpec = if (stillPages) null else ItemFadeOutSpec,
                                            ).entrance(
                                                order = itemEntranceOrderBase,
                                                play = playItemEntrance,
                                                replayKey = itemEntranceReplayKey,
                                            ),
                                )
                            }
                        } else {
                            itemsIndexed(
                                items = filteredSongs,
                                key = { i, song -> sortRowKey("song:${song.mediaStoreId}", i, showingSearch) },
                                span = { _, _ -> GridItemSpan(maxLineSpan) },
                                contentType = { _, _ -> "song" },
                            ) { index, song ->
                                MusicSongRow(
                                    song = song,
                                    isPlaying = playingMediaId == song.mediaStoreId.toString(),
                                    onClick = {
                                        if (showingSearch) dismissKeyboard()
                                        playerViewModel.updatePlaylistWithSongs(
                                            songs = filteredSongs,
                                            startSong = song,
                                            autoStart = true,
                                        )
                                    },
                                    onLongClick = { backStack.add(SongMenuRoute(song)) },
                                    style = songsStyle,
                                    listening = songsListening,
                                    modifier =
                                        Modifier
                                            .animateItem(
                                                fadeInSpec = itemFadeInSpec,
                                                placementSpec = itemPlacementSpec,
                                                fadeOutSpec = if (stillPages) null else ItemFadeOutSpec,
                                            ).entrance(
                                                order = minOf(index, ENTRANCE_MAX_ORDER - ENTRANCE_ORDER_ITEM_BASE) + itemEntranceOrderBase,
                                                play = playItemEntrance,
                                                replayKey = itemEntranceReplayKey,
                                            ),
                                )
                            }
                        }
                    }

                    MusicBrowserTab.Albums -> {
                        if (filteredAlbums.isEmpty()) {
                            item(key = "albums_empty", span = { GridItemSpan(maxLineSpan) }, contentType = "empty") {
                                MusicEmptyState(
                                    title =
                                        stringResource(
                                            if (albums.isEmpty()) {
                                                R.string.music_no_albums_title
                                            } else {
                                                R.string.music_empty_albums_title
                                            },
                                        ),
                                    subtitle = stringResource(R.string.music_empty_albums_subtitle),
                                    modifier =
                                        Modifier
                                            .animateItem(
                                                fadeInSpec = itemFadeInSpec,
                                                placementSpec = null,
                                                fadeOutSpec = if (stillPages) null else ItemFadeOutSpec,
                                            ).entrance(
                                                order = itemEntranceOrderBase,
                                                play = playItemEntrance,
                                                replayKey = itemEntranceReplayKey,
                                            ),
                                )
                            }
                        } else if (albumsStyle != null) {
                            // Add-on style (Library > Album): one cell per album, so a new grid count keeps every card.
                            itemsIndexed(
                                items = filteredAlbums,
                                key = { i, album -> sortRowKey("album:${album.id}", i, showingSearch) },
                                contentType = { _, _ -> "albumcell" },
                            ) { index, album ->
                                val cell = remember { CellMotion() }
                                cell.setColumns(albumsStyle.columns)
                                val cornerFn: (() -> Float)? =
                                    rows?.let { r -> { cell.layerCornerDp(r.progress.floatValue, albumsStyle.corner.value, AlbumCornerRef, rowsAnim.style) } }
                                AlbumsStyledCard(
                                    album = album,
                                    style = albumsStyle,
                                    corner = cornerFn,
                                    onClick = {
                                        if (showingSearch) dismissKeyboard()
                                        backStack.add(AlbumDetailRoute(album))
                                    },
                                    modifier =
                                        Modifier
                                            .animateItem(
                                                fadeInSpec = itemFadeInSpec,
                                                placementSpec = if (rows != null) rowsOffsetSpec(rowsAnim) else null,
                                                fadeOutSpec = if (stillPages) null else ItemFadeOutSpec,
                                            ).gridCell(
                                                column = index % albumsStyle.columns,
                                                columns = albumsStyle.columns,
                                                bleed = LayoutTokens.MusicHeaderHorizontalPadding - albumsStyle.padding,
                                            ).then(if (rows != null) Modifier.rowsLayer(rows, cell, rowsAnim.style) else Modifier)
                                            .padding(bottom = albumsStyle.gapY)
                                            .entrance(
                                                order = minOf(index / albumsStyle.columns, ENTRANCE_MAX_ORDER - ENTRANCE_ORDER_ITEM_BASE) + itemEntranceOrderBase,
                                                play = playItemEntrance,
                                                replayKey = itemEntranceReplayKey,
                                            ),
                                )
                            }
                        } else {
                            itemsIndexed(
                                items = filteredAlbums,
                                key = { i, album -> sortRowKey("album:${album.id}", i, showingSearch) },
                                contentType = { _, _ -> "album" },
                            ) { index, album ->
                                // 同排两张卡共用一个槽位
                                val row = index / 2
                                MusicAlbumCard(
                                    album = album,
                                    onClick = {
                                        if (showingSearch) dismissKeyboard()
                                        backStack.add(AlbumDetailRoute(album))
                                    },
                                    modifier =
                                        Modifier
                                            .animateItem(
                                                fadeInSpec = itemFadeInSpec,
                                                placementSpec = itemPlacementSpec,
                                                fadeOutSpec = if (stillPages) null else ItemFadeOutSpec,
                                            ).entrance(
                                                order = minOf(row, ENTRANCE_MAX_ORDER - ENTRANCE_ORDER_ITEM_BASE) + itemEntranceOrderBase,
                                                play = playItemEntrance,
                                                replayKey = itemEntranceReplayKey,
                                            ),
                                )
                            }
                        }
                    }

                    MusicBrowserTab.Artists -> {
                        if (filteredArtists.isEmpty()) {
                            item(key = "artists_empty", span = { GridItemSpan(maxLineSpan) }, contentType = "empty") {
                                MusicEmptyState(
                                    title =
                                        stringResource(
                                            if (artists.isEmpty()) {
                                                R.string.music_no_artists_title
                                            } else {
                                                R.string.music_empty_artists_title
                                            },
                                        ),
                                    subtitle = stringResource(R.string.music_empty_artists_subtitle),
                                    modifier =
                                        Modifier
                                            .animateItem(
                                                fadeInSpec = itemFadeInSpec,
                                                placementSpec = null,
                                                fadeOutSpec = if (stillPages) null else ItemFadeOutSpec,
                                            ).entrance(
                                                order = itemEntranceOrderBase,
                                                play = playItemEntrance,
                                                replayKey = itemEntranceReplayKey,
                                            ),
                                )
                            }
                        } else if (artistsStyle != null) {
                            // Add-on style (Library > Artist): one cell per artist, so a new grid count keeps every card.
                            itemsIndexed(
                                items = filteredArtists,
                                key = { i, artist -> sortRowKey("artist:${artist.artistId}", i, showingSearch) },
                                contentType = { _, _ -> "artistcell" },
                            ) { index, artist ->
                                val cell = remember { CellMotion() }
                                cell.setColumns(artistsStyle.columns)
                                val cornerFn: (() -> Float)? =
                                    rows?.let { r -> { cell.layerCornerDp(r.progress.floatValue, artistsStyle.corner.value, AlbumCornerRef, rowsAnim.style) } }
                                ArtistsStyledCard(
                                    artist = artist,
                                    style = artistsStyle,
                                    corner = cornerFn,
                                    onClick = {
                                        if (showingSearch) dismissKeyboard()
                                        backStack.add(ArtistDetailRoute(artist))
                                    },
                                    modifier =
                                        Modifier
                                            .animateItem(
                                                fadeInSpec = itemFadeInSpec,
                                                placementSpec = if (rows != null) rowsOffsetSpec(rowsAnim) else null,
                                                fadeOutSpec = if (stillPages) null else ItemFadeOutSpec,
                                            ).gridCell(
                                                column = index % artistsStyle.columns,
                                                columns = artistsStyle.columns,
                                                bleed = LayoutTokens.MusicHeaderHorizontalPadding - artistsStyle.padding,
                                            ).then(if (rows != null) Modifier.rowsLayer(rows, cell, rowsAnim.style) else Modifier)
                                            .padding(bottom = artistsStyle.gapY)
                                            .entrance(
                                                order = minOf(index / artistsStyle.columns, ENTRANCE_MAX_ORDER - ENTRANCE_ORDER_ITEM_BASE) + itemEntranceOrderBase,
                                                play = playItemEntrance,
                                                replayKey = itemEntranceReplayKey,
                                            ),
                                )
                            }
                        } else {
                            itemsIndexed(
                                items = filteredArtists,
                                key = { i, artist -> sortRowKey("artist:${artist.artistId}", i, showingSearch) },
                                span = { _, _ -> GridItemSpan(maxLineSpan) },
                                contentType = { _, _ -> "artist" },
                            ) { index, artist ->
                                MusicArtistRow(
                                    artist = artist,
                                    onClick = {
                                        if (showingSearch) dismissKeyboard()
                                        backStack.add(ArtistDetailRoute(artist))
                                    },
                                    modifier =
                                        Modifier
                                            .animateItem(
                                                fadeInSpec = itemFadeInSpec,
                                                placementSpec = itemPlacementSpec,
                                                fadeOutSpec = if (stillPages) null else ItemFadeOutSpec,
                                            ).entrance(
                                                order = minOf(index, ENTRANCE_MAX_ORDER - ENTRANCE_ORDER_ITEM_BASE) + itemEntranceOrderBase,
                                                play = playItemEntrance,
                                                replayKey = itemEntranceReplayKey,
                                            ),
                                )
                            }
                        }
                    }
                }
            }
        }

        searchTransition.AnimatedContent(
            transitionSpec = {
                if (reducedMotion) {
                    (EnterTransition.None togetherWith ExitTransition.None).using(null)
                } else {
                    val enterDelay = if (targetState) SEARCH_REVEAL_DELAY_MILLIS else 30
                    val enter = fadeIn(tween(SEARCH_TRANSITION_MILLIS - enterDelay, enterDelay, easing = EaseOutEmphasized))
                    val exit = fadeOut(tween(durationMillis = 150, delayMillis = 24)) + ExitTransition.KeepUntilTransitionsFinished
                    (enter togetherWith exit).using(null)
                }
            },
        ) { showingSearch ->
            val contentScope = this
            if (topBarHost.active && !showingSearch) {
                // Add-on (new main screen): Songs, Albums and Artists are three lists. Each is built the
                // first time it is opened and then kept, so switching is an instant snap.
                KeepAliveTabs(page = browseTab, all = MusicBrowserTab.entries, animate = false) { tab ->
                    MusicListContent(false, contentScope, tab)
                }
            } else {
                MusicListContent(showingSearch, contentScope)
            }
        }
    }
}

/** 大标题收缩进度：0f 展开，1f 收进顶栏；在绘制阶段读取 */
private fun Density.mastheadCollapse(gridState: LazyGridState): Float {
    if (gridState.firstVisibleItemIndex > 0) return 1f
    val layoutInfo = gridState.layoutInfo
    val masthead = layoutInfo.visibleItemsInfo.firstOrNull() ?: return 0f
    val scrollOutDistance =
        (masthead.size.height + layoutInfo.mainAxisItemSpacing)
            .toFloat()
            .coerceIn(1f, MastheadCollapseDistance.toPx())
    return (gridState.firstVisibleItemScrollOffset / scrollOutDistance).coerceIn(0f, 1f)
}

/** 让条目越过网格水平内边距通栏铺满，内容由自身 padding 对齐回页边距 */
private fun Modifier.bleedHorizontal(amount: Dp): Modifier =
    layout { measurable, constraints ->
        val extra = amount.roundToPx() * 2
        val placeable =
            measurable.measure(
                constraints.copy(
                    minWidth = constraints.minWidth + extra,
                    maxWidth = if (constraints.hasBoundedWidth) constraints.maxWidth + extra else constraints.maxWidth,
                ),
            )
        val width = (placeable.width - extra).coerceIn(constraints.minWidth, constraints.maxWidth)
        layout(width, placeable.height) {
            placeable.place(-extra / 2, 0)
        }
    }

/** 刊头 meta 行：文案与决定滚动方向的计数 */
@Immutable
private data class MusicMeta(
    val text: String,
    val count: Int,
)

/** 刊头：大标题和曲库数量。 */
@Composable
private fun MusicMasthead(
    songsCount: Int,
    albumsCount: Int,
    artistsCount: Int,
    modifier: Modifier = Modifier,
) {
    val summary = stringResource(R.string.music_summary_format, songsCount, albumsCount, artistsCount)
    val meta = MusicMeta(text = summary, count = songsCount + albumsCount + artistsCount)
    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = stringResource(R.string.music_page_title),
            style = MaterialTheme.typography.displaySmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        AnimatedContent(
            targetState = meta,
            transitionSpec = {
                val direction = if (targetState.count >= initialState.count) 1 else -1
                (
                    slideInVertically { height -> direction * height / 2 } +
                        fadeIn(tween(durationMillis = 240))
                ) togetherWith
                    (
                        slideOutVertically { height -> -direction * height / 2 } +
                            fadeOut(tween(durationMillis = 160))
                    ) using SizeTransform(clip = false)
            },
            modifier = Modifier.padding(top = 6.dp),
            label = "musicMetaRoll",
        ) { state ->
            Text(
                text = state.text,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** 浏览工具栏：分类文字与搜索、排序共用一行。 */
@Composable
private fun MusicBrowseToolbar(
    selectedTab: MusicBrowserTab,
    sortActive: Boolean,
    onSelect: (MusicBrowserTab) -> Unit,
    onSearch: () -> Unit,
    onSort: (PopupAnchor) -> Unit,
    modifier: Modifier = Modifier,
    actionsModifier: Modifier = Modifier,
) {
    Row(modifier = modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        MusicCategoryTabs(selectedTab, onSelect, Modifier.weight(1f))
        Row(modifier = actionsModifier, verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onSearch, modifier = Modifier.size(ControlHeight)) {
                Icon(
                    imageVector = Icons.Default.Search,
                    contentDescription = stringResource(R.string.search),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
            }
            MusicSortButton(active = sortActive, onClick = onSort)
        }
    }
}

@Composable
private fun MusicSearchCategories(
    selectedTab: MusicBrowserTab,
    resultLabel: String?,
    onSelect: (MusicBrowserTab) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.Small),
    ) {
        MusicCategoryTabs(selectedTab, onSelect, Modifier.weight(1f))
        if (resultLabel != null) {
            Text(
                text = resultLabel,
                modifier = Modifier.widthIn(max = 112.dp),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.End,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** 当前分类用主题色短下划线标记，可再次点击回到结果列表顶部。 */
@Composable
private fun MusicCategoryTabs(
    selectedTab: MusicBrowserTab,
    onSelect: (MusicBrowserTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = modifier.selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(Spacing.Small),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MusicBrowserTab.entries.forEach { tab ->
            val selected = selectedTab == tab
            Box(
                modifier =
                    Modifier
                        .weight(1f, fill = false)
                        .widthIn(min = ControlHeight)
                        .heightIn(min = ControlHeight)
                        .clip(Shapes.MediumCornerBasedShape)
                        .selectable(selected = selected, role = Role.Tab, onClick = { onSelect(tab) })
                        .padding(horizontal = Spacing.ExtraSmall),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(tab.titleRes),
                    modifier = Modifier.padding(bottom = Spacing.ExtraSmall),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = if (selected) colors.primary else colors.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (selected) {
                    Box(
                        Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = Spacing.ExtraSmall)
                            .size(width = 18.dp, height = 2.dp)
                            .background(colors.primary, CircleShape),
                    )
                }
            }
        }
    }
}

/** 搜索输入独占一行，返回和清除直接放在输入框两端。 */
@Composable
private fun MusicSearchBar(
    query: String,
    hint: String,
    requestFocus: Boolean,
    inputEnabled: Boolean,
    onFocusRequested: () -> Unit,
    onQueryChange: (String) -> Unit,
    onBack: () -> Unit,
    onClear: () -> Unit,
    onSubmit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val focusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current
    val colors = MaterialTheme.colorScheme
    LaunchedEffect(requestFocus) {
        if (requestFocus) {
            focusRequester.requestFocus()
            keyboardController?.show()
            onFocusRequested()
        }
    }

    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .heightIn(min = ControlHeight)
                .clip(CircleShape)
                .background(colors.surfaceContainerHigh),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onBack, modifier = Modifier.size(ControlHeight)) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = stringResource(R.string.close_search_cd),
                tint = colors.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
        }
        AnimatedCursorTextField(
            value = query,
            onValueChange = onQueryChange,
            modifier = Modifier.weight(1f).padding(vertical = Spacing.Small),
            enabled = inputEnabled,
            textStyle = MaterialTheme.typography.bodyMedium.copy(color = colors.onSurface),
            cursorColor = colors.primary,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            onImeAction = onSubmit,
            focusRequester = focusRequester,
            placeholder = {
                Text(
                    text = hint,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            },
        )
        if (query.isNotEmpty()) {
            IconButton(onClick = onClear, enabled = inputEnabled, modifier = Modifier.size(ControlHeight)) {
                Icon(
                    imageVector = Icons.Default.Clear,
                    contentDescription = stringResource(R.string.clear_input),
                    tint = colors.onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
            }
        } else {
            Spacer(Modifier.width(Spacing.Large))
        }
    }
}

/** 排序按钮：非默认排序时图标转主题色 */
@Composable
private fun MusicSortButton(
    active: Boolean,
    onClick: (PopupAnchor) -> Unit,
    modifier: Modifier = Modifier,
) {
    var anchor by remember { mutableStateOf<PopupAnchor?>(null) }
    val tint by animateColorAsState(
        targetValue =
            if (active) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
        animationSpec = tween(durationMillis = 200, easing = EaseOutEmphasized),
        label = "musicSortTint",
    )
    val label = stringResource(R.string.music_sort_cd)
    Box(
        modifier =
            modifier
                .size(ControlHeight)
                .onGloballyPositioned { coords ->
                    val pos = coords.positionInWindow()
                    anchor =
                        PopupAnchor(
                            x = pos.x,
                            y = pos.y,
                            width = coords.size.width.toFloat(),
                            height = coords.size.height.toFloat(),
                        )
                }.clip(CircleShape)
                .clickHighlight(
                    onClickLabel = label,
                    role = Role.Button,
                    onClick = { anchor?.let(onClick) },
                ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = Icons.AutoMirrored.Filled.Sort,
            contentDescription = label,
            tint = tint,
            modifier = Modifier.size(20.dp),
        )
    }
}

/** 通栏歌曲行：播放中标题转主题色、行尾换律动条 */
@Composable
internal fun MusicSongRow(
    song: Song,
    isPlaying: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
    style: SongsStyle? = null,
    // Add-on style: the second row (listening time and tag), or null for none.
    listening: SongsListening? = null,
) {
    val colors = MaterialTheme.colorScheme
    val highlight by animateColorAsState(
        targetValue = if (isPlaying) colors.primaryContainer.copy(alpha = 0.35f) else colors.primaryContainer.copy(alpha = 0.0f),
        label = "musicSongHighlight",
    )
    val titleColor by animateColorAsState(
        targetValue = if (isPlaying) colors.primary else colors.onSurface,
        label = "musicSongTitle",
    )
    // Add-on style: the Glasmio box of Song view settings, which replaces the divider.
    val edge = if (style != null) rememberSongEdge(song) else null
    Row(
        modifier =
            modifier
                .bleedHorizontal(LayoutTokens.MusicHeaderHorizontalPadding)
                .fillMaxWidth()
                .drawBehind { if (edge == null) drawRect(highlight) else edge.fill(this, highlight) }
                // Add-on style: optional divider line under the row.
                .then(style?.dividerModifier()?.takeIf { edge == null } ?: Modifier)
                .then(edge?.modifier ?: Modifier)
                .combinedClickHighlight(
                    onClick = onClick,
                    onLongClick = onLongClick,
                ).padding(
                    start = if (style == null) LayoutTokens.MusicHeaderHorizontalPadding else edge?.contentPadding(0.dp) ?: 0.dp,
                    end = style?.let { edge?.contentPadding(it.padding) ?: it.padding } ?: LayoutTokens.MusicHeaderHorizontalPadding,
                    top = style?.verticalPadding ?: Spacing.Small,
                    bottom = style?.verticalPadding ?: Spacing.Small,
                ),
        verticalAlignment = Alignment.CenterVertically,
        // Add-on style: gaps are placed by hand (they can be negative).
        horizontalArrangement = Arrangement.spacedBy(if (style == null) Spacing.Medium else 0.dp),
    ) {
        // Add-on style: optional duration column before the album.
        if (style != null) SongsDuration(style = style, song = song, font = style.durationFont, titleColor = titleColor)
        if (style != null) {
            SongsCover(style = style, song = song, isPlaying = isPlaying, highlight = edge?.cover ?: Modifier)
        } else {
            AudioCover(
                artwork = song.artwork(),
                thumb = ThumbGroup.Song,
                modifier =
                    Modifier
                        .size(RowCoverSize)
                        .clip(Shapes.MediumCornerBasedShape),
            )
        }
        if (style != null) SongsGap(style.albumGap)
        Column(modifier = Modifier.weight(1f).then(style?.columnModifier() ?: Modifier)) {
            // The second row only comes with the listening time.
            val timed = listening?.takeIf { it.showTime }
            if (style != null && (style.oneRow || timed != null)) {
                // Add-on style: title and artist on one line.
                if (timed != null) {
                    SongsTitleRow(style = style, song = song, titleColor = titleColor, row = timed)
                } else {
                    SongsTitleTag(style = style, song = song, titleColor = titleColor, row = listening) {
                        SongsOneLineText(style = style, song = song, titleColor = titleColor)
                    }
                }
                if (timed != null) {
                    SongsListeningLine(
                        song = song,
                        listening = listeningText(timed.times[song.mediaStoreId]),
                        style = style,
                        titleColor = titleColor,
                        row = timed,
                    )
                }
            } else {
            SongsTitleTag(style = style, song = song, titleColor = titleColor, row = listening) {
                Text(
                    text = song.displayName,
                    style =
                        (style?.titleStyle(MaterialTheme.typography.bodyLarge) ?: MaterialTheme.typography.bodyLarge)
                            .copy(shadow = style?.titleFont.textShadow()),
                    // Add-on style: the weight comes from the style (normal, or the Fonts add-on).
                    fontWeight = if (style != null) null else FontWeight.SemiBold,
                    color = style?.titleFont.textColor(null, titleColor, titleColor, colors.primary),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.offset(y = style?.titleShiftY ?: 0.dp),
                )
            }
            Text(
                text =
                    listOf(
                        song.artist.ifBlank { stringResource(R.string.unknown_artist) },
                        // Add-on style: "Artist · time" instead of "Artist · album".
                        if (style != null) (if (style.showDuration) "" else song.getFormattedDuration()) else song.album,
                    ).filter(String::isNotBlank)
                        .joinToString(" · "),
                style =
                    (style?.artistStyle(MaterialTheme.typography.bodySmall) ?: MaterialTheme.typography.bodySmall)
                        .copy(shadow = style?.artistFont.textShadow()),
                color = style?.artistFont.textColor(style?.titleFont, colors.onSurfaceVariant, titleColor, colors.primary),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = (style?.artistModifier() ?: Modifier).offset(y = style?.artistShiftY ?: 0.dp),
            )
            }
        }
        // Add-on style: three dots (same window as holding the song) instead of duration / bars.
        if (style != null) SongsMoreButton(style = style, onClick = onLongClick)
        if (style == null) AnimatedContent(
            targetState = isPlaying,
            transitionSpec = {
                (
                    fadeIn(tween(durationMillis = 200, easing = EaseOutEmphasized)) +
                        scaleIn(
                            animationSpec = tween(durationMillis = 200, easing = EaseOutEmphasized),
                            initialScale = ScaleEnterFrom,
                        )
                ) togetherWith
                    (
                        fadeOut(tween(durationMillis = 120)) +
                            scaleOut(animationSpec = tween(durationMillis = 120), targetScale = ScaleExitTo)
                    )
            },
            label = "musicSongTrailing",
        ) { playing ->
            if (playing) {
                PlayingBarsIndicator(modifier = Modifier.widthIn(min = 36.dp))
            } else {
                Text(
                    text = song.getFormattedDuration(),
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.onSurfaceVariant,
                    textAlign = TextAlign.End,
                    maxLines = 1,
                    modifier = Modifier.widthIn(min = 36.dp),
                )
            }
        }
    }
}

/** 专辑卡：方形封面 + 标题 + 「歌手 · N 首」 */
@Composable
private fun MusicAlbumCard(
    album: Album,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier =
            modifier
                .padding(bottom = Spacing.Medium)
                .clip(Shapes.ExtraLargeCornerBasedShape)
                .clickHighlight(onClick = onClick),
        verticalArrangement = Arrangement.spacedBy(Spacing.Small),
    ) {
        AudioCover(
            artwork = album.artwork(),
            thumb = ThumbGroup.Album,
            modifier =
                Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .clip(Shapes.ExtraLargeCornerBasedShape),
        )
        Column(
            modifier = Modifier.padding(bottom = Spacing.Small),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = album.title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "${album.artistDisplay()} · ${stringResource(R.string.songs_count_format, album.numberOfSongs)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** 通栏歌手行：圆形封面 + 名称 + 歌曲数 */
@Composable
private fun MusicArtistRow(
    artist: Artist,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier =
            modifier
                .bleedHorizontal(LayoutTokens.MusicHeaderHorizontalPadding)
                .fillMaxWidth()
                .clickHighlight(onClick = onClick)
                .padding(horizontal = LayoutTokens.MusicHeaderHorizontalPadding, vertical = Spacing.Small),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.Medium),
    ) {
        AudioCover(
            artwork = artist.artwork(),
            modifier =
                Modifier
                    .size(RowCoverSize)
                    .clip(CircleShape),
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = artist.displayName(),
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = stringResource(R.string.songs_count_format, artist.songCount),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
            modifier = Modifier.size(20.dp),
        )
    }
}

/** 播放中指示：三根错相起伏的竖条，降级动效时静止 */
@Composable
private fun PlayingBarsIndicator(modifier: Modifier = Modifier) {
    val reducedMotion = LocalReducedMotion.current
    val transition = rememberInfiniteTransition(label = "musicPlayingBars")
    val barHeights =
        List(3) { i ->
            transition.animateFloat(
                initialValue = 4f,
                targetValue = 14f,
                animationSpec =
                    infiniteRepeatable(
                        animation =
                            tween(
                                durationMillis = 420 + i * 130,
                                easing = FastOutSlowInEasing,
                            ),
                        repeatMode = RepeatMode.Reverse,
                    ),
                label = "bar$i",
            )
        }
    val staticHeights = listOf(8f, 13f, 6f)
    Row(
        modifier = modifier.height(16.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp, Alignment.End),
        verticalAlignment = Alignment.Bottom,
    ) {
        barHeights.forEachIndexed { index, heightAnim ->
            val barHeight = if (reducedMotion) staticHeights[index] else heightAnim.value
            Box(
                Modifier
                    .width(3.dp)
                    .height(barHeight.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(MaterialTheme.colorScheme.primary),
            )
        }
    }
}

/** 空态：浮动音符 + 文案，可选引导药丸 */
@Composable
private fun MusicEmptyState(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onActionClick: (() -> Unit)? = null,
) {
    val reducedMotion = LocalReducedMotion.current
    val floatTransition = rememberInfiniteTransition(label = "musicEmptyFloat")
    val bob by floatTransition.animateFloat(
        initialValue = -1f,
        targetValue = 1f,
        animationSpec =
            infiniteRepeatable(
                animation = tween(durationMillis = 2200, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
        label = "musicEmptyBob",
    )
    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .padding(top = Spacing.ExtraLarge, bottom = Spacing.Huge),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.Medium),
    ) {
        Box(
            modifier =
                Modifier
                    .size(56.dp)
                    .graphicsLayer {
                        if (!reducedMotion) {
                            translationY = bob * 5.dp.toPx()
                            rotationZ = bob * 6f
                        }
                    }.clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.MusicNote,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
        if (actionLabel != null && onActionClick != null) {
            Row(
                modifier =
                    Modifier
                        .padding(top = Spacing.ExtraSmall)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary)
                        .clickHighlight(onClick = onActionClick)
                        .padding(horizontal = Spacing.Large, vertical = Spacing.Small),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Spacing.ExtraSmall),
            ) {
                Icon(
                    imageVector = Icons.Default.Scanner,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = actionLabel,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onPrimary,
                )
            }
        }
    }
}

private fun List<Song>.filterSongsBy(query: String): List<Song> {
    val normalized = query.trim()
    if (normalized.isEmpty()) return this
    return filter { song ->
        song.displayName.contains(normalized, ignoreCase = true) ||
            song.artist.contains(normalized, ignoreCase = true) ||
            song.album.contains(normalized, ignoreCase = true)
    }
}

private fun List<Album>.filterAlbumsBy(query: String): List<Album> {
    val normalized = query.trim()
    if (normalized.isEmpty()) return this
    return filter { album ->
        album.title.contains(normalized, ignoreCase = true) ||
            album.artist.contains(normalized, ignoreCase = true)
    }
}

private fun List<Artist>.filterArtistsBy(query: String): List<Artist> {
    val normalized = query.trim()
    if (normalized.isEmpty()) return this
    return filter { artist ->
        artist.name.contains(normalized, ignoreCase = true)
    }
}

/**
 * Key of a row of the Music lists. While browsing, the position is part of the key (like the
 * BitChord local music list): after a new sort order every key is new, so the list stays where
 * it is (no scroll to the top) instead of following one row to wherever the order moved it. While searching the key
 * stays the same, so results keep their move animation.
 */
private fun sortRowKey(
    base: String,
    index: Int,
    searching: Boolean,
): String = if (searching) base else "$base:$index"
