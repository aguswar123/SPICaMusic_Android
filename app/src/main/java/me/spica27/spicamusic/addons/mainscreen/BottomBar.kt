package me.spica27.spicamusic.addons.mainscreen

import me.spica27.spicamusic.addons.colorfulx.ColorfulXBarTheme
import me.spica27.spicamusic.addons.colorfulx.LocalPageTextPalette
import me.spica27.spicamusic.addons.colorfulx.fadeColor
import me.spica27.spicamusic.addons.artwork.ArtistArtworkStore
import me.spica27.spicamusic.addons.artwork.ArtworkUi
import me.spica27.spicamusic.addons.colorfulx.ArtistViewUi
import me.spica27.spicamusic.ui.navigation.AlbumDetailRoute
import me.spica27.spicamusic.ui.navigation.ArtistDetailRoute
import me.spica27.spicamusic.ui.navigation.PlaylistDetailRoute
import me.spica27.spicamusic.ui.navigation.HomeRoute
import me.spica27.spicamusic.addons.core.collectWarm
import android.os.Build
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.windowInsetsPadding
import me.spica27.spicamusic.addons.navbar.StableNavigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import me.spica27.spicamusic.addons.icons.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import me.spica27.spicamusic.addons.icons.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.graphics.painter.Painter
import me.spica27.spicamusic.addons.icons.rememberVectorPainter
import me.spica27.spicamusic.addons.topbar.LocalTopBarHost
import me.spica27.spicamusic.ui.home.HomePage
import me.spica27.spicamusic.ui.home.HomeViewModel
import org.koin.compose.viewmodel.koinActivityViewModel
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import me.spica27.spicamusic.R
import me.spica27.spicamusic.addons.animation.reportBackButton
import me.spica27.spicamusic.addons.core.Addon
import me.spica27.spicamusic.addons.core.rememberAddonManager
import me.spica27.spicamusic.addons.materialglass.GlassBarAddon
import me.spica27.spicamusic.addons.materialglass.GlassBarButtons
import me.spica27.spicamusic.addons.materialglass.MaterialGlassAddon
import me.spica27.spicamusic.core.preferences.PreferencesManager
import me.spica27.spicamusic.ui.about.AboutRow
import me.spica27.spicamusic.ui.about.AboutSectionCard
import me.spica27.spicamusic.ui.navigation.LocalBackStack
import me.spica27.spicamusic.ui.navigation.SettingsRoute
import org.koin.compose.koinInject
import kotlin.math.roundToInt

/** Back + menu buttons and the Discover / Library / Search bar, drawn above the mini player. */
object BottomBarAddon : Addon {
    override val id = "main_screen_bottom_bar"
    override val titleRes = R.string.bbar_title
    override val descriptionRes = R.string.bbar_desc
    override val defaultEnabled = true
}

private enum class BarOpt(
    id: String,
    @StringRes val label: Int,
    val min: Float,
    val max: Float,
    val default: Float,
    val unit: String,
) {
    Height("height", R.string.bbar_height, 40f, 64f, 48f, "dp"),
    Icon("icon", R.string.bbar_icon, 18f, 32f, 24f, "dp"),
    Gap("gap", R.string.bbar_gap, 0f, 32f, 10f, "dp"),
    LeftGap("left_gap", R.string.bbar_left_gap, 0f, 32f, 10f, "dp"),
    Radius("radius", R.string.bbar_radius, 0f, 32f, 32f, "dp"),
    ;

    val key = stringPreferencesKey("bottom_bar_$id")
}

private val SelectedKey = stringPreferencesKey("bottom_bar_selected")
internal val LibraryViewKey = stringPreferencesKey("bottom_bar_library_view")

// Same keys as the mini player settings (read only), so the bar lines up with it.
private val MiniSideKey = stringPreferencesKey("mini_player_side")
private val MiniBottomKey = stringPreferencesKey("mini_player_bottom")
private val MiniShowKey = stringPreferencesKey("mini_player_show")

@Composable
private fun barValues(): Map<BarOpt, Float> {
    val prefs = koinInject<PreferencesManager>()
    return BarOpt.entries.associateWith { opt ->
        val flow = remember(opt) { prefs.getFloat(opt.key, opt.default) }
        flow.collectWarm(opt.key.name, opt.default).value
    }
}

/** Bottom bar on top, mini player below it. */
@Composable
internal fun AddonBottomStack(modifier: Modifier = Modifier) {
    ColorfulXBarTheme { // add-on hook
        Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
            AddonBottomBar()
            AddonMiniPlayer()
        }
    }
}

@Composable
private fun AddonBottomBar() {
    val manager = rememberAddonManager()
    val activeFlow = remember(manager) { manager.isActive(BottomBarAddon) }
    val active by activeFlow.collectWarm("warm_bottom_bar", false)
    if (!active) return

    val prefs = koinInject<PreferencesManager>()
    val scope = rememberCoroutineScope()
    val v = barValues()
    val miniSide by prefs.getFloat(MiniSideKey, 16f).collectWarm(MiniSideKey.name, 16f)
    val miniBottom by prefs.getFloat(MiniBottomKey, 20f).collectWarm(MiniBottomKey.name, 20f)
    val miniShow by prefs.getFloat(MiniShowKey, 1f).collectWarm(MiniShowKey.name, 1f)
    // The tabs are the original Discover / Music / Library pages. The page lives in HomeViewModel.
    val homeVm: HomeViewModel = koinActivityViewModel()
    val currentPage by homeVm.currentPage.collectAsStateWithLifecycle()
    val glassOn = false
    // "Enable liquid glass v2" decides the look of the three tabs: on = glass tabs, off = plain pill.
    val lgOn = rememberGlassValues(listOf(GlassOpt.Enabled)).getValue(GlassOpt.Enabled) > 0.5f
    val glassBackdrop = LocalGlassBackdrop.current
    val liquidTabs = lgOn && glassBackdrop != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

    val colors = MaterialTheme.colorScheme
    val dark = colors.background.luminance() < 0.5f
    val h = v.getValue(BarOpt.Height).dp
    val iconSize = v.getValue(BarOpt.Icon).dp
    val radius = minOf(v.getValue(BarOpt.Radius), v.getValue(BarOpt.Height) / 2f)
    val pillShape = continuousShape(radius.dp)
    val cellH = h - 8.dp
    val cellW = h * 1.1f
    val cellShape = continuousShape(minOf(radius, v.getValue(BarOpt.Height) / 2f - 4f).dp)
    val selectedBg = if (dark) Color(0xD9141418) else Color(0xC7000000)
    val palette = LocalPageTextPalette.current // ColorfulX add-on
    val dim = fadeColor(palette?.first?.copy(alpha = 0.6f) ?: colors.onSurfaceVariant)

    // Back only goes back inside the app. It never closes the app.
    val safeBack = rememberSafeBack()
    val backStack = LocalBackStack.current

    val settingsLabel = stringResource(R.string.bbar_settings)
    // On the playlist page the dots menu also has the playlist options.
    val chrome = LocalAppChrome.current
    val playlistMenu = chrome?.playlistMenu
    val showPlaylistMenu = playlistMenu != null && backStack.lastScreenOrNull() is PlaylistDetailRoute
    val playlistLabel = stringResource(R.string.addon_bbar_playlist_options)
    val artworkLabel = stringResource(R.string.libmenu_customize_artwork)
    val showArtworkMenu =
        ArtistArtworkStore.active &&
            backStack.lastScreenOrNull().let { it is ArtistDetailRoute || it is AlbumDetailRoute }
    val editViewLabel = stringResource(R.string.libmenu_customize_appearance)
    val showEditView =
        ArtistViewUi.pages > 0 &&
            backStack.lastScreenOrNull().let { it is ArtistDetailRoute || it is AlbumDetailRoute } // ColorfulX add-on
    // On the Music page the dots menu picks the library view (songs, albums or artists).
    val topHost = LocalTopBarHost.current
    val showLibraryMenu =
        topHost.active && currentPage == HomePage.Music && backStack.lastScreenOrNull() is HomeRoute
    val songLibraryLabel = stringResource(R.string.libmenu_songs)
    val albumLibraryLabel = stringResource(R.string.libmenu_albums)
    val artistLibraryLabel = stringResource(R.string.libmenu_artists)
    val dotsItems =
        remember(settingsLabel, playlistLabel, showPlaylistMenu, showArtworkMenu, showEditView, showLibraryMenu) {
            listOfNotNull(
                if (showLibraryMenu) BarMenuItem(id = "library_songs", title = songLibraryLabel) else null,
                if (showLibraryMenu) BarMenuItem(id = "library_albums", title = albumLibraryLabel) else null,
                if (showLibraryMenu) BarMenuItem(id = "library_artists", title = artistLibraryLabel) else null,
                if (showPlaylistMenu) BarMenuItem(id = "playlist", title = playlistLabel) else null,
                if (showArtworkMenu) BarMenuItem(id = "artwork", title = artworkLabel) else null,
                if (showEditView) BarMenuItem(id = "edit_view", title = editViewLabel) else null,
                BarMenuItem(id = "settings", title = settingsLabel),
            )
        }
    val noItems = remember { emptyList<BarMenuItem>() }

    // Material Glass add-on: replaces the back and dots buttons when it can draw them.
    val glassBarFlow = remember(manager) {
        combine(manager.isActive(GlassBarAddon), manager.addonSwitch(MaterialGlassAddon)) { own, parent -> own && parent }
    }
    val glassBar by glassBarFlow.collectWarm("warm_glass_bar", false)
    val glassButtons = glassBar && liquidTabs

    Row(
        Modifier
            .widthIn(max = 480.dp)
            .fillMaxWidth()
            .then(
                if (miniShow > 0.5f) {
                    Modifier
                } else {
                    Modifier.windowInsetsPadding(StableNavigationBars).padding(bottom = miniBottom.dp)
                },
            ).padding(start = miniSide.dp, end = miniSide.dp, bottom = v.getValue(BarOpt.Gap).dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        // Material Glass add-on hook.
        val onDots: (String) -> Unit = {
            when (it) {
                "settings" -> if (backStack.lastScreenOrNull() !is SettingsRoute) backStack.add(SettingsRoute)
                "playlist" -> chrome?.playlistMenu?.invoke()
                "artwork" -> ArtworkUi.open = true
                "edit_view" -> ArtistViewUi.open = true
                "library_songs" -> topHost.controls.musicView = 0
                "library_albums" -> topHost.controls.musicView = 1
                "library_artists" -> topHost.controls.musicView = 2
            }
        }
        // Add-on hook: the circle animation closes into this Back button after a back swipe.
        Box(Modifier.reportBackButton()) {
            if (glassButtons && glassBackdrop != null) {
                GlassBarButtons(
                    backdrop = glassBackdrop,
                    size = h,
                    radius = radius.dp,
                    iconSize = iconSize,
                    spacing = v.getValue(BarOpt.LeftGap).dp,
                    showBack = backStack.lastScreenOrNull() !is HomeRoute,
                    backIcon = R.drawable.ic_bbar_back,
                    menuIcon = R.drawable.ic_bbar_dots,
                    items = dotsItems.map { it.id to it.title },
                    onBack = safeBack,
                    onSelect = onDots,
                )
            } else Row(horizontalArrangement = Arrangement.spacedBy(v.getValue(BarOpt.LeftGap).dp)) {
                BarCircle(
                    size = h,
                    glassOn = glassOn,
                    icon = R.drawable.ic_bbar_back,
                    label = stringResource(R.string.bbar_back),
                    iconSize = iconSize,
                    items = noItems,
                    onSelect = {},
                    onClick = safeBack,
                )
                BarCircle(
                    size = h,
                    glassOn = glassOn,
                    icon = R.drawable.ic_bbar_dots,
                    label = stringResource(R.string.bbar_menu),
                    iconSize = iconSize,
                    items = dotsItems,
                    onSelect = onDots,
                    onClick = null,
                )
            }
        }
        if (liquidTabs && glassBackdrop != null) {
            LiquidTabsBar(
                backdrop = glassBackdrop,
                width = cellW * 3 + 12.dp,
                barHeight = h,
                iconSize = iconSize,
                barShape = pillShape,
                indicatorShape = cellShape,
            )
        } else Row(
            Modifier
                .height(h)
                .clip(pillShape)
                .background(colors.surfaceContainerHigh.copy(alpha = 0.85f))
                .border(1.dp, colors.onSurface.copy(alpha = 0.15f), pillShape)
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            HomePage.entries.forEach { page ->
                TabCell(
                    w = cellW,
                    h = cellH,
                    shape = cellShape,
                    selected = currentPage == page,
                    selectedBg = selectedBg,
                    icon = rememberVectorPainter(page.icon),
                    label = stringResource(page.titleRes),
                    iconSize = iconSize,
                    dim = dim,
                    onClick = {
                        backStack.returnHome()
                        homeVm.navigateToPage(page)
                    },
                )
            }
        }
    }
}

/** One row of a dropdown menu of the bar. */
private class BarMenuItem(
    val id: String,
    val title: String,
    val checked: Boolean? = null,
)

@Composable
private fun BarCircle(
    size: Dp,
    glassOn: Boolean,
    @DrawableRes icon: Int,
    label: String,
    iconSize: Dp,
    items: List<BarMenuItem>,
    onSelect: (String) -> Unit,
    onClick: (() -> Unit)?,
) {
    val colors = MaterialTheme.colorScheme
    run {
        var open by remember { mutableStateOf(false) }
        Box(Modifier.size(size)) {
            Box(
                Modifier
                    .matchParentSize()
                    .clip(CircleShape)
                    .background(colors.surfaceContainerHigh)
                    .border(1.dp, colors.onSurface.copy(alpha = 0.15f), CircleShape)
                    .semantics { contentDescription = label }
                    .clickable(role = Role.Button) { if (onClick != null) onClick() else open = true },
                contentAlignment = Alignment.Center,
            ) {
                Icon(painterResource(icon), contentDescription = null, tint = colors.onSurface, modifier = Modifier.size(iconSize))
            }
            DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                items.forEach { item ->
                    DropdownMenuItem(
                        text = { Text(item.title) },
                        trailingIcon = if (item.checked == true) ({ Icon(Icons.Default.Check, contentDescription = null) }) else null,
                        onClick = {
                            open = false
                            onSelect(item.id)
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun TabCell(
    w: Dp,
    h: Dp,
    shape: androidx.compose.ui.graphics.Shape,
    selected: Boolean,
    selectedBg: Color,
    icon: Painter,
    label: String,
    iconSize: Dp,
    dim: Color,
    onClick: () -> Unit,
) {
    Box(
        Modifier
            .size(w, h)
            .clip(shape)
            .then(if (selected) Modifier.background(selectedBg) else Modifier)
            .semantics { contentDescription = label }
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = if (selected) fadeColor(LocalPageTextPalette.current?.first ?: Color.White) else dim, modifier = Modifier.size(iconSize))
    }
}

@Composable
private fun LibraryCell(
    w: Dp,
    h: Dp,
    shape: androidx.compose.ui.graphics.Shape,
    selected: Boolean,
    selectedBg: Color,
    iconSize: Dp,
    dim: Color,
    items: List<BarMenuItem>,
    onSelect: (String) -> Unit,
) {
    val label = stringResource(R.string.bbar_library)
    val tint = if (selected) Color.White else dim
    run {
        var open by remember { mutableStateOf(false) }
        Box(Modifier.size(w, h)) {
            Box(
                Modifier
                    .matchParentSize()
                    .clip(shape)
                    .then(if (selected) Modifier.background(selectedBg) else Modifier)
                    .semantics { contentDescription = label }
                    .clickable(role = Role.Button) { open = true },
                contentAlignment = Alignment.Center,
            ) {
                Icon(painterResource(R.drawable.ic_bbar_library), contentDescription = null, tint = tint, modifier = Modifier.size(iconSize))
            }
            DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                items.forEach { item ->
                    DropdownMenuItem(
                        text = { Text(item.title) },
                        trailingIcon = if (item.checked == true) ({ Icon(Icons.Default.Check, contentDescription = null) }) else null,
                        onClick = {
                            open = false
                            onSelect(item.id)
                        },
                    )
                }
            }
        }
    }
}

/** Settings card in the Main screen UI menu: switch, highlighted tab, sizes. */
@Composable
internal fun BottomBarSettingsCard() {
    val manager = rememberAddonManager()
    val prefs = koinInject<PreferencesManager>()
    val scope = rememberCoroutineScope()
    val on by manager.addonSwitch(BottomBarAddon).collectAsStateWithLifecycle(initialValue = true)
    val v = barValues()

    AboutSectionCard(title = stringResource(R.string.bbar_group)) {
        AboutRow(
            title = stringResource(R.string.bbar_switch),
            subtitle = stringResource(R.string.bbar_desc),
            icon = Icons.Default.Menu,
            onClick = { scope.launch { manager.setEnabled(BottomBarAddon, !on) } },
            trailingContent = {
                Switch(checked = on, onCheckedChange = { scope.launch { manager.setEnabled(BottomBarAddon, it) } })
            },
        )
        Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
            BarOpt.entries.forEach { opt ->
                key(opt) {
                    var drag by remember { mutableStateOf<Float?>(null) }
                    val value = drag ?: v.getValue(opt)
                    Text("${stringResource(opt.label)}: ${value.roundToInt()} ${opt.unit}")
                    Slider(
                        value = value,
                        onValueChange = { drag = it.roundToInt().toFloat() },
                        valueRange = opt.min..opt.max,
                        onValueChangeFinished = {
                            val end = drag
                            if (end != null) {
                                scope.launch {
                                    prefs.setFloat(opt.key, end)
                                    drag = null
                                }
                            }
                        },
                    )
                }
            }
            TextButton(
                onClick = {
                    scope.launch {
                        BarOpt.entries.forEach { prefs.setFloat(it.key, it.default) }
                    }
                },
            ) { Text(stringResource(R.string.bbar_reset)) }
        }
    }
}
