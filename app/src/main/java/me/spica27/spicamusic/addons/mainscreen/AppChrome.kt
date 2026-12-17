package me.spica27.spicamusic.addons.mainscreen

import androidx.compose.runtime.rememberUpdatedState
import me.spica27.spicamusic.addons.topbar.SubPageTopBar
import me.spica27.spicamusic.ui.widget.displayName
import me.spica27.spicamusic.R
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import me.spica27.spicamusic.addons.topbar.TopBarOverlay
import me.spica27.spicamusic.addons.topbar.TopBarHost
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.MutableIntState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.backdrops.LayerBackdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import me.spica27.spicamusic.addons.player.LocalMochyPlayer
import me.spica27.spicamusic.addons.player.MochyPlayerOverlay
import me.spica27.spicamusic.addons.player.MochyPlayerState
import me.spica27.spicamusic.addons.topbar.LocalTopBarHost
import me.spica27.spicamusic.addons.topbar.rememberTopBarHost
import me.spica27.spicamusic.ui.navigation.AlbumDetailRoute
import me.spica27.spicamusic.ui.navigation.AllPlaylistsRoute
import me.spica27.spicamusic.ui.navigation.AppNavigator
import me.spica27.spicamusic.ui.navigation.ArtistDetailRoute
import me.spica27.spicamusic.ui.navigation.FavoriteRoute
import me.spica27.spicamusic.ui.navigation.HomeRoute
import me.spica27.spicamusic.ui.navigation.ListeningStatsRoute
import me.spica27.spicamusic.ui.navigation.LocalBackStack
import me.spica27.spicamusic.ui.navigation.PlaylistDetailRoute
import me.spica27.spicamusic.ui.navigation.ScreenRoute

/** State shared between the permanent bars and the main screen. It outlives every page. */
internal class AppChrome(
    val mochy: MochyPlayerState,
    val musicView: MutableIntState,
    val stackHeight: MutableIntState,
) {
    /** Playlist name, shown in the top bar of the playlist page (it can be renamed). */
    var playlistTitle by mutableStateOf<String?>(null)

    /** Opens the options of the playlist page. Set only while that page is browsing. */
    var playlistMenu by mutableStateOf<(() -> Unit)?>(null)
}

internal val LocalAppChrome = staticCompositionLocalOf<AppChrome?> { null }

/** The one top bar host. The main screen pages and both bars share its controls. */
internal val LocalAppTopBarHost = compositionLocalOf<TopBarHost?> { null }

@Composable
private fun subPageTitle(
    route: ScreenRoute?,
    chrome: AppChrome,
): String =
    when (route) {
        is AlbumDetailRoute -> route.album.title
        is ArtistDetailRoute -> route.artist.displayName()
        is PlaylistDetailRoute -> chrome.playlistTitle ?: route.playlist.playlistName
        is FavoriteRoute -> stringResource(R.string.addon_subbar_favourites)
        is ListeningStatsRoute -> stringResource(R.string.addon_subbar_stats)
        else -> ""
    }

private fun showsBars(route: ScreenRoute?) =
    route is HomeRoute ||
        route is ArtistDetailRoute ||
        route is AlbumDetailRoute ||
        route is FavoriteRoute ||
        route is PlaylistDetailRoute ||
        route is AllPlaylistsRoute ||
        route is ListeningStatsRoute

/** Leaves every other page and dialog, back to the main screen. */
internal fun AppNavigator.returnHome() {
    while (lastScreenOrNull() !is HomeRoute) {
        if (removeLastOrNull() == null) break
    }
}

/** Pages that draw their own top bar (playlist search and sort) ask the app top bar to step aside. */
private var topCoverCount by mutableIntStateOf(0)

@Composable
fun AddonHideTopBar(hide: Boolean) {
    if (!hide) return
    DisposableEffect(Unit) {
        topCoverCount++
        onDispose { topCoverCount-- }
    }
}

/** The playlist page tells the top bar its current name. */
@Composable
fun AddonPlaylistTitle(name: String) {
    val chrome = LocalAppChrome.current ?: return
    DisposableEffect(name) {
        chrome.playlistTitle = name
        onDispose { if (chrome.playlistTitle == name) chrome.playlistTitle = null }
    }
}

/** The playlist page gives the bottom bar its options menu (select, sort, rename, delete). */
@Composable
fun AddonPlaylistMenu(open: () -> Unit) {
    val chrome = LocalAppChrome.current ?: return
    val latest by rememberUpdatedState(open)
    DisposableEffect(chrome) {
        val action: () -> Unit = { latest() }
        chrome.playlistMenu = action
        onDispose { if (chrome.playlistMenu === action) chrome.playlistMenu = null }
    }
}

/**
 * Space an Artist/Album/Favourites/Playlist/Stats page keeps free under the app top bar (not
 * counting the status bar), or null while that page should keep its own header.
 */
@Composable
fun rememberAddonSubBarTop(): Dp? {
    val host = LocalAppTopBarHost.current ?: return null
    val on = rememberMainScreenUiActive() == true
    return if (on && host.active && host.ready) host.contentTop else null
}

private fun hasSubBar(route: ScreenRoute?) =
    route is ArtistDetailRoute ||
        route is AlbumDetailRoute ||
        route is FavoriteRoute ||
        route is PlaylistDetailRoute ||
        route is ListeningStatsRoute

/** Pages that open their own bottom toolbar (multi select) ask the bars to step aside. */
private var coverCount by mutableIntStateOf(0)

@Composable
fun AddonHideBars(hide: Boolean) {
    if (!hide) return
    DisposableEffect(Unit) {
        coverCount++
        onDispose { coverCount-- }
    }
}

/** Empty space at the end of a page, so its last rows can scroll above the bars. */
@Composable
fun AddonBarSpace() {
    if (rememberMainScreenUiActive() == true) Spacer(Modifier.height(200.dp))
}

/**
 * Hook for AppScaffold: the bottom bar, mini player and player live here, above all pages.
 * They are created once and stay while pages open and close.
 */
@Composable
fun AddonAppChrome(
    modifier: Modifier,
    content: @Composable () -> Unit,
) {
    val active = rememberMainScreenUiActive() == true
    val scope = rememberCoroutineScope()
    val mochy = remember(scope) { MochyPlayerState(scope) }
    val musicView = rememberSaveable { mutableIntStateOf(0) }
    val stackHeight = rememberSaveable { mutableIntStateOf(0) }
    val chrome = remember(mochy, musicView, stackHeight) { AppChrome(mochy, musicView, stackHeight) }
    val route = LocalBackStack.current.lastScreenOrNull()
    val shown = active && coverCount == 0 && showsBars(route)
    val backdrop = rememberLayerBackdrop()
    val glassOn = rememberGlassValues(listOf(GlassOpt.Enabled)).getValue(GlassOpt.Enabled) > 0.5f
    val hazeBars = rememberHazeBars()
    val topBarHost = rememberTopBarHost(musicView)
    // The top bar is only on the main screen for now.
    val topEligible = active && showsBars(route) && topCoverCount == 0
    val topShown = topEligible && route is HomeRoute
    val subShown = topEligible && hasSubBar(route) && topBarHost.active && topBarHost.ready

    Box(modifier) {
        Box(
            Modifier
                .fillMaxSize()
                // Pages are only recorded for blur and glass while the bars are on screen.
                .then(if ((shown || topShown || subShown) && glassOn) Modifier.layerBackdrop(backdrop) else Modifier)
                .then(if (shown || topShown || subShown) Modifier.hazeBarsSource(hazeBars) else Modifier)
                .background(MaterialTheme.colorScheme.background),
        ) {
            CompositionLocalProvider(
                LocalAppChrome provides chrome,
                LocalAppTopBarHost provides topBarHost,
            ) { content() }
        }
        if (active) {
            AppBars(chrome, topBarHost, backdrop, hazeBars, shown, topShown, subShown, route)
            CompositionLocalProvider(LocalMochyPlayer provides mochy) { MochyPlayerOverlay(mochy) }
        }
    }
}

@Composable
private fun AppBars(
    chrome: AppChrome,
    topBarHost: TopBarHost,
    backdrop: LayerBackdrop,
    hazeBars: HazeBars,
    shown: Boolean,
    topShown: Boolean,
    subShown: Boolean,
    route: ScreenRoute?,
) {
    // A search field that leaves the screen must not keep the keyboard open.
    val focusManager = LocalFocusManager.current
    var topFocused by remember { mutableStateOf(false) }
    LaunchedEffect(topShown) {
        if (!topShown && topFocused) focusManager.clearFocus()
    }
    CompositionLocalProvider(
        LocalGlassBackdrop provides backdrop,
        LocalTopBarHost provides topBarHost,
        LocalMochyPlayer provides chrome.mochy,
    ) {
        Box(Modifier.fillMaxSize().placedIf(shown)) {
            HazeBarLayers(
                hazeBars,
                topBase = 0.dp,
                bottomBase = with(LocalDensity.current) { chrome.stackHeight.intValue.toDp() },
                drawTop = false,
            )
            AddonBottomStack(
                Modifier.align(Alignment.BottomCenter).onSizeChanged { chrome.stackHeight.intValue = it.height },
            )
        }
        Box(Modifier.fillMaxSize().placedIf(topShown || subShown)) {
            HazeBarLayers(
                hazeBars,
                topBase = if (topBarHost.active) topBarHost.contentTop else 0.dp,
                bottomBase = 0.dp,
                drawBottom = false,
            )
        }
        // Kept alive on the other pages, only not placed.
        Box(Modifier.fillMaxSize().placedIf(subShown)) {
            SubPageTopBar(subPageTitle(route, chrome), Modifier.align(Alignment.TopCenter))
        }
        Box(Modifier.fillMaxSize().placedIf(topShown)) {
            TopBarOverlay(Modifier.align(Alignment.TopCenter).onFocusChanged { topFocused = it.hasFocus })
            AddonSettingsFab(topBarHost)
        }
    }
}

// Hidden layers are kept alive but not placed: nothing is drawn and they take no touches.
private fun Modifier.placedIf(shown: Boolean) =
    layout { measurable, constraints ->
        val placeable = measurable.measure(constraints)
        layout(placeable.width, placeable.height) { if (shown) placeable.place(0, 0) }
    }
