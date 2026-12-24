package me.spica27.spicamusic.addons.mainscreen

import me.spica27.spicamusic.addons.albumpage.AlbumPageTopBar
import me.spica27.spicamusic.addons.albumpage.AlbumPageTopTitle
import me.spica27.spicamusic.addons.artistpage.artistTopBarKey
import me.spica27.spicamusic.ui.navigation.AudioEffectsRoute
import me.spica27.spicamusic.ui.navigation.PrivacyPolicyRoute
import me.spica27.spicamusic.ui.navigation.OpenSourceLicensesRoute
import me.spica27.spicamusic.ui.navigation.AppLicenseRoute
import me.spica27.spicamusic.ui.navigation.LiquidGlassV2PageRoute
import me.spica27.spicamusic.ui.navigation.LiquidGlassV2Route
import me.spica27.spicamusic.ui.navigation.RowsAnimationRoute
import me.spica27.spicamusic.ui.navigation.TabsAnimationRoute
import me.spica27.spicamusic.ui.navigation.AnimationRoute
import me.spica27.spicamusic.ui.navigation.AlbumPageViewRoute
import me.spica27.spicamusic.ui.navigation.ArtistPageViewRoute
import me.spica27.spicamusic.ui.navigation.AlbumsViewRoute
import me.spica27.spicamusic.ui.navigation.SongsViewRoute
import me.spica27.spicamusic.ui.navigation.LibraryRoute
import me.spica27.spicamusic.ui.navigation.IconsRoute
import me.spica27.spicamusic.ui.navigation.MainScreenUiRoute
import me.spica27.spicamusic.ui.navigation.AudioFeaturesRoute
import me.spica27.spicamusic.ui.navigation.AddonsRoute
import me.spica27.spicamusic.ui.navigation.AboutRoute
import androidx.compose.ui.draw.drawWithContent
import me.spica27.spicamusic.ui.navigation.SettingsRoute
import androidx.compose.runtime.rememberUpdatedState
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
    /** Opens the options of the playlist page. Set only while that page is browsing. */
    var playlistMenu by mutableStateOf<(() -> Unit)?>(null)
}

internal val LocalAppChrome = staticCompositionLocalOf<AppChrome?> { null }

/** The one top bar host. The main screen pages and both bars share its controls. */
internal val LocalAppTopBarHost = compositionLocalOf<TopBarHost?> { null }

private fun showsBars(route: ScreenRoute?) =
    route is HomeRoute ||
        route is ArtistDetailRoute ||
        route is AlbumDetailRoute ||
        route is FavoriteRoute ||
        route is PlaylistDetailRoute ||
        route is AllPlaylistsRoute ||
        route is ListeningStatsRoute ||
        route is SettingsRoute ||
        // Settings sub screens and every add-on settings screen (they all use AboutScaffold).
        route is AboutRoute ||
        route is AddonsRoute ||
        route is AudioFeaturesRoute ||
        route is MainScreenUiRoute ||
        route is IconsRoute ||
        route is LibraryRoute ||
        route is SongsViewRoute ||
        route is AlbumsViewRoute ||
        route is AlbumPageViewRoute ||
        route is ArtistPageViewRoute ||
        route is AnimationRoute ||
        route is TabsAnimationRoute ||
        route is RowsAnimationRoute ||
        route is LiquidGlassV2Route ||
        route is LiquidGlassV2PageRoute ||
        route is AppLicenseRoute ||
        route is OpenSourceLicensesRoute ||
        route is PrivacyPolicyRoute ||
        route is AudioEffectsRoute

/** Leaves every other page and dialog, back to the main screen. */
internal fun AppNavigator.returnHome() {
    while (lastScreenOrNull() !is HomeRoute) {
        if (removeLastOrNull() == null) break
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

/** Bottom space of a page's list: [default] normally, enough to clear the bars with the add-on. */
@Composable
fun addonBarBottom(default: Dp): Dp = if (rememberMainScreenUiActive() == true) 200.dp else default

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
    val topShown = shown && route is HomeRoute

    Box(modifier) {
        // The full player is opaque from edge to edge. While it is up, the pages and bars under it
        // are not drawn, so their blur and glass cost no GPU time. They stay composed and current.
        Box(Modifier.fillMaxSize().drawWithContent { if (!mochy.coversScreen) drawContent() }) {
            Box(
                Modifier
                    .fillMaxSize()
                    // Pages are only recorded for blur and glass while the bars are on screen.
                    .then(if (shown && glassOn) Modifier.layerBackdrop(backdrop) else Modifier)
                    .then(if (shown) Modifier.hazeBarsSource(hazeBars) else Modifier)
                    .background(MaterialTheme.colorScheme.background),
            ) {
                CompositionLocalProvider(
                    LocalAppChrome provides chrome,
                    LocalAppTopBarHost provides topBarHost,
                ) { content() }
            }
            // Album and artist pages share the album page's own top bar.
            val albumId =
                ((route as? AlbumDetailRoute)?.album?.id ?: (route as? ArtistDetailRoute)?.artist?.artistId?.let(::artistTopBarKey))
                    ?.takeIf { shown }
            if (active) AppBars(chrome, topBarHost, backdrop, hazeBars, shown, topShown, albumId)
        }
        if (active) {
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
    albumId: Long?,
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
        // The album page has its own top bar.
        if (albumId != null) {
            Box(Modifier.fillMaxSize()) {
                AlbumPageTopBar(hazeBars, albumId, Modifier.align(Alignment.TopCenter))
                AlbumPageTopTitle(albumId)
            }
        }
        Box(Modifier.fillMaxSize().placedIf(topShown)) {
            HazeBarLayers(
                hazeBars,
                topBase = if (topBarHost.active) topBarHost.contentTop else 0.dp,
                bottomBase = 0.dp,
                drawBottom = false,
            )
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
