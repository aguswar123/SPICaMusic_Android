package me.spica27.spicamusic.addons.mainscreen

import me.spica27.spicamusic.ui.navigation.PlaylistDetailRoute
import me.spica27.spicamusic.ui.navigation.HomeRoute
import me.spica27.spicamusic.addons.core.collectWarm
import android.os.Build
import com.kyant.backdrop.Backdrop
import me.spica27.spicamusic.addons.liquidglass.components.LiquidButton
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.graphics.toArgb
import me.spica27.spicamusic.addons.icons.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.graphics.painter.Painter
import me.spica27.spicamusic.addons.icons.rememberVectorPainter
import me.spica27.spicamusic.addons.topbar.LocalTopBarHost
import me.spica27.spicamusic.addons.topbar.MusicViewMenu
import me.spica27.spicamusic.ui.home.HomePage
import me.spica27.spicamusic.ui.home.HomeViewModel
import org.koin.compose.viewmodel.koinActivityViewModel
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import me.spica27.spicamusic.R
import me.spica27.spicamusic.addons.core.Addon
import me.spica27.spicamusic.addons.core.rememberAddonManager
import me.spica27.spicamusic.addons.morph.MorphAddon
import me.spica27.spicamusic.addons.morph.MorphGlassButton
import me.spica27.spicamusic.addons.morph.MorphSettings
import me.spica27.spicamusic.addons.morph.engine.records.GlassMenuItemRecord
import me.spica27.spicamusic.addons.morph.rememberMorphSettingsStore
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
    Squircle("squircle", R.string.bbar_squircle, 0f, 100f, 0f, "%"),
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
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        AddonBottomBar()
        AddonMiniPlayer()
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
    // Morph is unbound from the bar buttons for now (original look). The Morph code stays for later.
    val morphOn = false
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
    val smooth = v.getValue(BarOpt.Squircle) / 100f
    val cornerStyle = rememberCornerStyle()
    val pillShape = cornerShape(cornerStyle, radius.dp, smooth)
    val cellH = h - 8.dp
    val cellW = h * 1.1f
    val cellShape = cornerShape(cornerStyle, minOf(radius, v.getValue(BarOpt.Height) / 2f - 4f).dp, smooth)
    val selectedBg = if (dark) Color(0xD9141418) else Color(0xC7000000)
    val dim = colors.onSurfaceVariant

    // Back only goes back inside the app. It never closes the app.
    val safeBack = rememberSafeBack()
    val glassValues = rememberGlassValues(listOf(GlassOpt.Enabled))
    val liquidOn = (glassValues[GlassOpt.Enabled] ?: GlassOpt.Enabled.default) >= 0.5f
    val liquidBackdrop = LocalGlassBackdrop.current
    val backStack = LocalBackStack.current

    val settingsLabel = stringResource(R.string.bbar_settings)
    // On the playlist page the dots menu also has the playlist options.
    val chrome = LocalAppChrome.current
    val playlistMenu = chrome?.playlistMenu
    val showPlaylistMenu = playlistMenu != null && backStack.lastScreenOrNull() is PlaylistDetailRoute
    val playlistLabel = stringResource(R.string.addon_bbar_playlist_options)
    val dotsItems =
        remember(settingsLabel, playlistLabel, showPlaylistMenu) {
            listOfNotNull(
                if (showPlaylistMenu) GlassMenuItemRecord(id = "playlist", title = playlistLabel) else null,
                GlassMenuItemRecord(id = "settings", title = settingsLabel),
            )
        }
    val noItems = remember { emptyList<GlassMenuItemRecord>() }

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
        Row(horizontalArrangement = Arrangement.spacedBy(v.getValue(BarOpt.LeftGap).dp)) {
            if (liquidOn && liquidBackdrop != null) {
                LiquidBarCircle(
                    backdrop = liquidBackdrop,
                    size = h,
                    icon = R.drawable.ic_bbar_back,
                    label = stringResource(R.string.bbar_back),
                    iconSize = iconSize,
                    onClick = safeBack,
                )
            } else {
                BarCircle(
                    size = h,
                    morphOn = morphOn,
                    glassOn = glassOn,
                    icon = R.drawable.ic_bbar_back,
                    label = stringResource(R.string.bbar_back),
                    iconSize = iconSize,
                    items = noItems,
                    onSelect = {},
                    onClick = safeBack,
                )
            }
            BarCircle(
                size = h,
                morphOn = morphOn,
                glassOn = glassOn,
                icon = R.drawable.ic_bbar_dots,
                label = stringResource(R.string.bbar_menu),
                iconSize = iconSize,
                items = dotsItems,
                onSelect = {
                    when (it) {
                        "settings" -> if (backStack.lastScreenOrNull() !is SettingsRoute) backStack.add(SettingsRoute)
                        "playlist" -> chrome?.playlistMenu?.invoke()
                    }
                },
                onClick = null,
            )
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
            // The Music tab opens the Songs / Albums / Artists list when it is tapped while selected.
            val topHost = LocalTopBarHost.current
            var musicMenu by remember { mutableStateOf(false) }
            HomePage.entries.forEach { page ->
                Box {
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
                            val onHome = backStack.lastScreenOrNull() is HomeRoute
                            if (onHome && page == HomePage.Music && currentPage == page && topHost.active) {
                                musicMenu = true
                            } else {
                                backStack.returnHome()
                                homeVm.navigateToPage(page)
                            }
                        },
                    )
                    if (page == HomePage.Music) MusicViewMenu(musicMenu) { musicMenu = false }
                }
            }
        }
    }
}

/** The back button as a Liquid button. The glass comes from Liquid glass v2 -> Glass look. */
@Composable
private fun LiquidBarCircle(
    backdrop: Backdrop,
    size: Dp,
    @DrawableRes icon: Int,
    label: String,
    iconSize: Dp,
    onClick: () -> Unit,
) {
    LiquidButton(
        onClick = onClick,
        backdrop = backdrop,
        modifier = Modifier.size(size).semantics { contentDescription = label },
    ) {
        Icon(
            painterResource(icon),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(iconSize),
        )
    }
}

@Composable
private fun BarCircle(
    size: Dp,
    morphOn: Boolean,
    glassOn: Boolean,
    @DrawableRes icon: Int,
    label: String,
    iconSize: Dp,
    items: List<GlassMenuItemRecord>,
    onSelect: (String) -> Unit,
    onClick: (() -> Unit)?,
) {
    val colors = MaterialTheme.colorScheme
    if (morphOn) {
        Box(Modifier.size(size), contentAlignment = Alignment.Center) {
            // Without real glass the Morph trigger draws only the icon, so give it a backing.
            if (!glassOn) Box(Modifier.matchParentSize().clip(CircleShape).background(colors.surfaceContainerHigh))
            MorphGlassButton(
                items = items,
                tint = colors.onSurface.toArgb(),
                label = label,
                onSelect = onSelect,
                buttonSize = size,
                iconRes = icon,
                iconPadding = (size - iconSize) / 2f,
                onClick = onClick,
            )
        }
    } else {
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
        Icon(icon, contentDescription = null, tint = if (selected) Color.White else dim, modifier = Modifier.size(iconSize))
    }
}

@Composable
private fun LibraryCell(
    w: Dp,
    h: Dp,
    shape: androidx.compose.ui.graphics.Shape,
    selected: Boolean,
    selectedBg: Color,
    morphOn: Boolean,
    iconSize: Dp,
    dim: Color,
    items: List<GlassMenuItemRecord>,
    onSelect: (String) -> Unit,
) {
    val label = stringResource(R.string.bbar_library)
    val tint = if (selected) Color.White else dim
    if (morphOn) {
        Box(Modifier.size(w, h).clip(shape).then(if (selected) Modifier.background(selectedBg) else Modifier)) {
            // glass = false: no glass bubble inside the bar, but the menu still morphs out of the icon.
            MorphGlassButton(
                items = items,
                tint = tint.toArgb(),
                label = label,
                onSelect = onSelect,
                buttonSize = h,
                buttonWidth = w,
                iconRes = R.drawable.ic_bbar_library,
                iconPadding = (h - iconSize) / 2f,
                glass = false,
            )
        }
    } else {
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
            val cornerStyle = rememberCornerStyle()
            Text(stringResource(R.string.bbar_corner_style))
            Row(
                Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                listOf(
                    CornerContinuous to R.string.bbar_style_continuous,
                    CornerCircular to R.string.bbar_style_circular,
                    CornerSquircle to R.string.bbar_style_squircle,
                ).forEach { (id, res) ->
                    FilterChip(
                        selected = cornerStyle == id,
                        onClick = { scope.launch { prefs.setString(CornerStyleKey, id) } },
                        label = { Text(stringResource(res)) },
                    )
                }
            }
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
                        prefs.setString(CornerStyleKey, CornerContinuous)
                    }
                },
            ) { Text(stringResource(R.string.bbar_reset)) }
        }
    }
}
