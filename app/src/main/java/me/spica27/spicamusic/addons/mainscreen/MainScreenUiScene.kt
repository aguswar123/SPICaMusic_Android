package me.spica27.spicamusic.addons.mainscreen

import me.spica27.spicamusic.addons.core.collectWarm
import me.spica27.spicamusic.addons.animation.AnimationEntryCard
import me.spica27.spicamusic.addons.animation.BlurTabs
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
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
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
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
import androidx.compose.ui.layout.onSizeChanged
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
import me.spica27.spicamusic.addons.player.MochyPlayerOverlay
import me.spica27.spicamusic.addons.player.MochyPlayerState
import me.spica27.spicamusic.addons.player.PlayerLayoutSettingsCard
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.saveable.SaveableStateHolder
import androidx.compose.ui.unit.Dp
import me.spica27.spicamusic.addons.topbar.LocalTopBarHost
import me.spica27.spicamusic.addons.topbar.TopBarOverlay
import me.spica27.spicamusic.addons.topbar.TopBarSettingsCard
import me.spica27.spicamusic.addons.topbar.rememberTopBarHost
import me.spica27.spicamusic.ui.home.HomePage
import me.spica27.spicamusic.ui.home.HomeViewModel
import me.spica27.spicamusic.ui.home.page.FinderPage
import me.spica27.spicamusic.ui.home.page.LibraryPage
import me.spica27.spicamusic.ui.home.page.MusicPage
import me.spica27.spicamusic.ui.navigation.HomeRoute
import org.koin.compose.viewmodel.koinActivityViewModel
import me.spica27.spicamusic.addons.icons.IconsEntryCard
import me.spica27.spicamusic.addons.library.LibraryEntryCard
import me.spica27.spicamusic.addons.morph.MorphEntryRow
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
        item(key = "animation") { AnimationEntryCard() }
        item(key = "morph") {
            AboutSectionCard(title = stringResource(R.string.main_ui_group_menu)) {
                MorphEntryRow()
            }
        }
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
internal fun MainScreenUiCanvas() {
    val prefs = koinInject<PreferencesManager>()
    val backStack = LocalBackStack.current
    val scope = rememberCoroutineScope()
    val savedX by prefs.getFloat(FabXKey, -1f).collectWarm(FabXKey.name, -1f)
    val savedY by prefs.getFloat(FabYKey, -1f).collectWarm(FabYKey.name, -1f)
    val buttonSize = 56.dp
    // The original pages (Discover / Music / Library). The page is chosen by the bottom bar tabs.
    val homeViewModel: HomeViewModel = koinActivityViewModel()
    val pageStateHolder = rememberSaveableStateHolder()
    val topBarHost = rememberTopBarHost()
    // Saved, so a returning page has its bottom space on the first frame and keeps its position.
    var stackHeightPx by rememberSaveable { mutableIntStateOf(0) }

    // The picture behind the glass tabs (only used when Liquid glass v2 is on).
    val glassBackdrop = rememberLayerBackdrop()
    // Only record the pages for the glass while Liquid glass v2 is on.
    val glassOn = rememberGlassValues(listOf(GlassOpt.Enabled)).getValue(GlassOpt.Enabled) > 0.5f
    val hazeBars = rememberHazeBars()
    val mochyPlayer = remember(scope) { MochyPlayerState(scope) }
    Box(Modifier.fillMaxSize()) {
        Box(
            Modifier
                .fillMaxSize()
                .then(if (glassOn) Modifier.layerBackdrop(glassBackdrop) else Modifier)
                .hazeBarsSource(hazeBars)
                .background(MaterialTheme.colorScheme.background),
        ) {
            val bottomInset = with(LocalDensity.current) { stackHeightPx.toDp() }
            // Pages wait until the top bar switch is known, so the old headers never flash.
            if (topBarHost.ready) {
                CompositionLocalProvider(LocalTopBarHost provides topBarHost, LocalMochyPlayer provides mochyPlayer) {
                    AddonPages(homeViewModel, pageStateHolder, bottomInset)
                }
            }
        }
        HazeBarLayers(
            hazeBars,
            topBase = if (topBarHost.active) topBarHost.contentTop else 0.dp,
            bottomBase = with(LocalDensity.current) { stackHeightPx.toDp() },
        )
        // Drawn before the settings button, so the button always stays on top.
        CompositionLocalProvider(
            LocalGlassBackdrop provides glassBackdrop,
            LocalTopBarHost provides topBarHost,
            LocalMochyPlayer provides mochyPlayer,
        ) {
            AddonBottomStack(Modifier.align(Alignment.BottomCenter).onSizeChanged { stackHeightPx = it.height })
            TopBarOverlay(Modifier.align(Alignment.TopCenter))
        }
        BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding().padding(12.dp)) {
            val density = LocalDensity.current
            val maxX = with(density) { (maxWidth - buttonSize).toPx() }.coerceAtLeast(0f)
            val maxY = with(density) { (maxHeight - buttonSize).toPx() }.coerceAtLeast(0f)
            // With the top bar on, the default spot is just under its right button.
            val topDefault = if (topBarHost.active && maxY > 0f) with(density) { (topBarHost.contentTop - 12.dp).toPx() } / maxY else 0f
            // Default spot: top right. Saved as fractions so rotation / other screens still fit.
            val base = Offset(
                (if (savedX < 0f) 1f else savedX).coerceIn(0f, 1f) * maxX,
                (if (savedY < 0f) topDefault else savedY).coerceIn(0f, 1f) * maxY,
            )
            val currentBase by rememberUpdatedState(base)
            var drag by remember { mutableStateOf<Offset?>(null) }
            val pos = drag ?: base

            Box(
                Modifier
                    .offset { IntOffset(pos.x.roundToInt(), pos.y.roundToInt()) }
                    .size(buttonSize)
                    .shadow(6.dp, CircleShape)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer)
                    .clickable { backStack.add(SettingsRoute) }
                    .pointerInput(maxX, maxY) {
                        detectDragGestures(
                            onDragStart = { drag = currentBase },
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
                                (cur.y + amount.y).coerceIn(0f, maxY),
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
        // Last, so the player covers the whole screen.
        MochyPlayerOverlay(mochyPlayer)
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
    BlurTabs(currentPage) { page ->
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
