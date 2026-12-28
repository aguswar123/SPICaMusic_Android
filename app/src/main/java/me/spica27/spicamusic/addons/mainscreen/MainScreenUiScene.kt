package me.spica27.spicamusic.addons.mainscreen

import me.spica27.spicamusic.addons.colorfulx.HomeGradient
import me.spica27.spicamusic.addons.colorfulx.HomeTheme
import me.spica27.spicamusic.addons.colorfulx.ColorfulXBarTheme
import me.spica27.spicamusic.addons.topbar.TopBarOverlay
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.runtime.LaunchedEffect
import me.spica27.spicamusic.addons.topbar.TopBarHost
import me.spica27.spicamusic.addons.core.collectWarm
import me.spica27.spicamusic.addons.albumpage.AlbumPageEntryCard
import me.spica27.spicamusic.addons.artistpage.ArtistPageEntryCard
import me.spica27.spicamusic.addons.animation.AnimationEntryCard
import me.spica27.spicamusic.addons.animation.KeepAliveTabs
import me.spica27.spicamusic.addons.library.rememberLibraryStylesReady
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import me.spica27.spicamusic.addons.navbar.StableSafeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Settings
import me.spica27.spicamusic.addons.icons.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import me.spica27.spicamusic.R
import me.spica27.spicamusic.addons.core.rememberAddonManager
import me.spica27.spicamusic.addons.player.LocalMochyPlayer
import me.spica27.spicamusic.addons.player.PlayerLayoutSettingsCard
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.saveable.SaveableStateHolder
import androidx.compose.ui.unit.Dp
import me.spica27.spicamusic.addons.topbar.LocalTopBarHost
import me.spica27.spicamusic.addons.topbar.TopBarSettingsCard
import me.spica27.spicamusic.ui.home.HomePage
import me.spica27.spicamusic.ui.home.HomeViewModel
import me.spica27.spicamusic.ui.home.page.FinderPage
import me.spica27.spicamusic.ui.home.page.LibraryPage
import me.spica27.spicamusic.ui.home.page.MusicPage
import me.spica27.spicamusic.ui.navigation.HomeRoute
import org.koin.compose.viewmodel.koinActivityViewModel
import me.spica27.spicamusic.addons.icons.IconsEntryCard
import me.spica27.spicamusic.addons.library.LibraryEntryCard
import me.spica27.spicamusic.core.preferences.PreferencesManager
import me.spica27.spicamusic.ui.about.AboutItemDivider
import me.spica27.spicamusic.ui.about.AboutRow
import me.spica27.spicamusic.ui.about.AboutScaffold
import me.spica27.spicamusic.ui.about.AboutSectionCard
import me.spica27.spicamusic.ui.navigation.LocalBackStack
import me.spica27.spicamusic.ui.navigation.MainScreenUiRoute
import me.spica27.spicamusic.ui.navigation.SettingsRoute
import org.koin.compose.koinInject
import kotlin.math.roundToInt

/** Row shown in the Add-ons list. Opens the Main screen UI menu. */
@Composable
fun MainScreenUiEntryRow() {
    val manager = rememberAddonManager()
    val backStack = LocalBackStack.current
    val on by manager.addonSwitch(MainScreenUiAddon).collectAsStateWithLifecycle(initialValue = false)
    AboutRow(
        title = stringResource(R.string.main_ui_title),
        subtitle = stringResource(if (on) R.string.main_ui_entry_on else R.string.main_ui_entry_off),
        icon = Icons.Default.Dashboard,
        onClick = { backStack.add(MainScreenUiRoute) },
    )
}

/** The Main screen UI menu: the switch plus the two parts that are removed. */
@Composable
fun MainScreenUiScreen() {
    val manager = rememberAddonManager()
    val on by manager.addonSwitch(MainScreenUiAddon).collectAsStateWithLifecycle(initialValue = false)
    val scope = rememberCoroutineScope()
    val prefs = koinInject<PreferencesManager>()

    AboutScaffold(title = stringResource(R.string.main_ui_title)) {
        item(key = "switch") {
            AboutSectionCard(title = stringResource(R.string.main_ui_group_main)) {
                AboutRow(
                    title = stringResource(R.string.main_ui_switch),
                    subtitle = stringResource(R.string.main_ui_desc),
                    icon = Icons.Default.Dashboard,
                    onClick = { scope.launch { manager.setEnabled(MainScreenUiAddon, !on) } },
                    trailingContent = {
                        Switch(
                            checked = on,
                            onCheckedChange = { scope.launch { manager.setEnabled(MainScreenUiAddon, it) } },
                        )
                    },
                )
                AboutItemDivider()
                AboutRow(
                    title = stringResource(R.string.main_ui_reset_button),
                    subtitle = stringResource(R.string.main_ui_reset_button_desc),
                    icon = Icons.Default.Settings,
                    onClick = {
                        scope.launch {
                            prefs.setFloat(FabXKey, -1f)
                            prefs.setFloat(FabYKey, -1f)
                        }
                    },
                )
            }
        }
        item(key = "library") { LibraryEntryCard(enabled = on) }
        item(key = "album_page") { AlbumPageEntryCard(enabled = on) }
        item(key = "artist_page") { ArtistPageEntryCard(enabled = on) }
        item(key = "animation") { AnimationEntryCard() }
        item(key = "icons") { IconsEntryCard() }
        item(key = "top_bar") { TopBarSettingsCard() }
        item(key = "player_layout") { PlayerLayoutSettingsCard() }
        item(key = "mini_player") { MiniPlayerSettingsCard() }
        item(key = "bottom_bar") { BottomBarSettingsCard() }
        item(key = "haze_bars") { HazeBarsSettingsCard() }
        item(key = "liquid_glass") { LiquidGlassSettingsCard() }
    }
}

/** The blank canvas with a floating settings button the user can drag anywhere. */
@Composable
internal fun MainScreenUiCanvas() = HomeTheme { MainScreenUiPages() } // add-on hook

@Composable
private fun MainScreenUiPages() {
    // The original pages (Discover / Music / Library). The page is chosen by the bottom bar tabs.
    val homeViewModel: HomeViewModel = koinActivityViewModel()
    val pageStateHolder = rememberSaveableStateHolder()
    // The bottom bar and the player live above all pages (see AppChrome.kt).
    val chrome = checkNotNull(LocalAppChrome.current)
    val topBarHost = checkNotNull(LocalAppTopBarHost.current)
    // The top bar is part of this page, so it needs its own picture to blur and to use as glass.
    val hazeBars = rememberHazeBars()
    val backdrop = rememberLayerBackdrop()
    val glassOn = rememberGlassValues(listOf(GlassOpt.Enabled)).getValue(GlassOpt.Enabled) > 0.5f
    // A search field that leaves the screen must not keep the keyboard open.
    val focusManager = LocalFocusManager.current
    var topFocused by remember { mutableStateOf(false) }
    val onHome = LocalBackStack.current.lastScreenOrNull() is HomeRoute
    LaunchedEffect(onHome) {
        if (!onHome && topFocused) focusManager.clearFocus()
    }
    val pageColor = MaterialTheme.colorScheme.background
    Box(Modifier.fillMaxSize().background(pageColor)) {
        val bottomInset = with(LocalDensity.current) { chrome.stackHeight.intValue.toDp() }
        Box(
            Modifier
                .fillMaxSize()
                .then(if (glassOn) Modifier.layerBackdrop(backdrop) else Modifier)
                .hazeBarsSource(hazeBars)
                .background(pageColor),
        ) {
            HomeGradient(Modifier.matchParentSize()) // add-on hook: inside the glass picture
            // Pages wait until the top bar switch is known, so the old headers never flash.
            if (topBarHost.ready) {
                CompositionLocalProvider(LocalTopBarHost provides topBarHost, LocalMochyPlayer provides chrome.mochy) {
                    AddonPages(homeViewModel, pageStateHolder, bottomInset)
                }
            }
        }
        CompositionLocalProvider(
            LocalGlassBackdrop provides backdrop,
            LocalTopBarHost provides topBarHost,
            LocalMochyPlayer provides chrome.mochy,
        ) {
            Box(Modifier.fillMaxSize().placedIf(!barsCovered)) {
                HazeBarLayers(
                    hazeBars,
                    topBase = if (topBarHost.active) topBarHost.contentTop else 0.dp,
                    bottomBase = 0.dp,
                    drawBottom = false,
                )
                ColorfulXBarTheme { TopBarOverlay(Modifier.align(Alignment.TopCenter).onFocusChanged { topFocused = it.hasFocus }) }
                AddonSettingsFab(topBarHost, bottomInset)
            }
        }
    }
}

/**
 * The tab pages. The selected tab is read only here, so switching tabs does not run the whole
 * canvas (blur bands, bottom bar, mini player, settings button) again.
 */
@Composable
private fun AddonPages(
    homeViewModel: HomeViewModel,
    pageStateHolder: SaveableStateHolder,
    bottomInset: Dp,
) {
    val backStack = LocalBackStack.current
    val currentPage by homeViewModel.currentPage.collectAsStateWithLifecycle()
    // Wait for the Songs / Albums / Artists settings, so the Music tab never shows the default look first.
    if (!rememberLibraryStylesReady()) return
    KeepAliveTabs(currentPage, HomePage.entries) { page ->
        pageStateHolder.SaveableStateProvider(page) {
            when (page) {
                HomePage.Finder -> FinderPage(bottomContentPadding = bottomInset)
                HomePage.Music ->
                    MusicPage(
                        bottomContentPadding = bottomInset,
                        active = page == currentPage && backStack.lastOrNull() is HomeRoute,
                    )
                HomePage.Library -> LibraryPage(bottomContentPadding = bottomInset)
            }
        }
    }
}

/** The draggable settings button. Part of the main screen page, above its top bar. */
@Composable
internal fun AddonSettingsFab(
    topBarHost: TopBarHost,
    bottomBars: Dp,
) {
    // The bottom bar's dots menu has Settings, so the floating button is not needed then.
    val manager = rememberAddonManager()
    val barFlow = remember(manager) { manager.isActive(BottomBarAddon) }
    val barActive by barFlow.collectWarm("warm_bottom_bar", false)
    if (barActive) return

    val prefs = koinInject<PreferencesManager>()
    val backStack = LocalBackStack.current
    val scope = rememberCoroutineScope()
    val savedX by prefs.getFloat(FabXKey, -1f).collectWarm(FabXKey.name, -1f)
    val savedY by prefs.getFloat(FabYKey, -1f).collectWarm(FabYKey.name, -1f)
    val buttonSize = 56.dp
    BoxWithConstraints(Modifier.fillMaxSize().windowInsetsPadding(StableSafeDrawing).padding(12.dp)) {
        val density = LocalDensity.current
        val maxX = with(density) { (maxWidth - buttonSize).toPx() }.coerceAtLeast(0f)
        val maxY = with(density) { (maxHeight - buttonSize).toPx() }.coerceAtLeast(0f)
        // The bottom bar is drawn over this page, so the button stops above it.
        val covered = with(density) { (bottomBars - 12.dp).toPx() } - StableSafeDrawing.getBottom(density)
        val lowestY = (maxY - covered.coerceAtLeast(0f)).coerceAtLeast(0f)
        // With the top bar on, the default spot is just under its right button.
        val topDefault = if (topBarHost.active && maxY > 0f) with(density) { (topBarHost.contentTop - 12.dp).toPx() } / maxY else 0f
        // Default spot: top right. Saved as fractions so rotation / other screens still fit.
        val base = Offset(
            (if (savedX < 0f) 1f else savedX).coerceIn(0f, 1f) * maxX,
            (if (savedY < 0f) topDefault else savedY).coerceIn(0f, 1f) * maxY,
        )
        val currentBase by rememberUpdatedState(base)
        var drag by remember { mutableStateOf<Offset?>(null) }
        val pos = (drag ?: base).let { Offset(it.x, it.y.coerceAtMost(lowestY)) }

        Box(
            Modifier
                .offset { IntOffset(pos.x.roundToInt(), pos.y.roundToInt()) }
                .size(buttonSize)
                .shadow(6.dp, CircleShape)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer)
                .clickable { backStack.add(SettingsRoute) }
                .pointerInput(maxX, maxY, lowestY) {
                    detectDragGestures(
                        onDragStart = { drag = Offset(currentBase.x, currentBase.y.coerceAtMost(lowestY)) },
                        onDragCancel = { drag = null },
                        onDragEnd = {
                            val end = drag
                            if (end != null && maxX > 0f && maxY > 0f) {
                                scope.launch {
                                    prefs.setFloat(FabXKey, end.x / maxX)
                                    prefs.setFloat(FabYKey, end.y / maxY)
                                    drag = null
                                }
                            } else {
                                drag = null
                            }
                        },
                    ) { change, amount ->
                        change.consume()
                        val cur = drag ?: currentBase
                        drag = Offset(
                            (cur.x + amount.x).coerceIn(0f, maxX),
                            (cur.y + amount.y).coerceIn(0f, lowestY),
                        )
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Default.Settings,
                contentDescription = stringResource(R.string.main_ui_settings_button),
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
            )
        }
    }
}
