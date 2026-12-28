package me.spica27.spicamusic.addons.colorfulx

import kotlinx.coroutines.delay
import me.spica27.spicamusic.common.entity.Album
import kotlinx.coroutines.ExperimentalCoroutinesApi
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import me.spica27.spicamusic.storage.api.IAlbumRepository
import me.spica27.spicamusic.storage.api.ISongRepository
import me.spica27.spicamusic.ui.player.LocalPlayerViewModel
import androidx.compose.runtime.compositionLocalOf
import androidx.navigation3.runtime.NavEntry
import me.spica27.spicamusic.addons.colorfulx.engine.ColorfulXEngine
import me.spica27.spicamusic.ui.navigation.AlbumDetailRoute
import me.spica27.spicamusic.ui.navigation.ArtistDetailRoute
import me.spica27.spicamusic.ui.navigation.HomeRoute
import me.spica27.spicamusic.ui.navigation.Route
import me.spica27.spicamusic.ui.navigation.ScreenRoute
import android.app.Activity
import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.core.view.WindowCompat
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.launch
import me.spica27.spicamusic.R
import me.spica27.spicamusic.addons.core.collectWarm
import me.spica27.spicamusic.addons.core.rememberAddonManager
import me.spica27.spicamusic.core.preferences.PreferencesManager
import org.koin.compose.koinInject

/** "Apply to: Everything else". */
internal val ApplyOtherKey = booleanPreferencesKey("colorfulx_apply_other")
private val HomeModeKey = stringPreferencesKey("colorfulx_home_mode")
private val HomeAdaptiveKey = booleanPreferencesKey("colorfulx_home_adaptive")
private const val DARK = "dark"
private const val LIGHT = "light"

// Monochrome: black and grey shades for Dark, white shades for Light.
private val DarkColors = listOf(Color(0xFF0B0B0B), Color(0xFF232323), Color(0xFF151515))
private val LightColors = listOf(Color(0xFFF2F2F2), Color(0xFFFFFFFF), Color(0xFFE6E6E6))

/** Replaces the glass sliders' own blue while the look is on. */
internal val LocalHomeAccent = compositionLocalOf<Color?> { null }

internal class HomeLook(
    val dark: Boolean,
    val settings: ColorfulXSettings,
    val colors: List<ColorfulXColor>,
    val palette: PageTextPalette,
    val scheme: ColorScheme,
)

@Composable
internal fun isColorfulXOn(): Boolean {
    val manager = rememberAddonManager()
    val flow = remember(manager) { manager.isActive(ColorfulXAddon) }
    val on by flow.collectWarm("warm_colorfulx_active", false)
    return on
}

/** The shared background's colors, or null while it is off. */
@Composable
internal fun rememberHomeLook(): HomeLook? {
    val active = isColorfulXOn()
    val prefs = koinInject<PreferencesManager>()
    val applyFlow = remember(prefs) { prefs.getBoolean(ApplyOtherKey, false) }
    val apply by applyFlow.collectWarm(ApplyOtherKey.name, false)
    val modeFlow = remember(prefs) { prefs.getString(HomeModeKey, DARK) }
    val mode by modeFlow.collectWarm(HomeModeKey.name, DARK)
    val settingsFlow = remember(prefs) { ColorfulXStore(prefs).flow }
    val settings by settingsFlow.collectWarm("warm_colorfulx_settings", ColorfulXSettings())
    if (!active || !apply) return null
    val dark = mode != LIGHT
    val viewFlow = remember(prefs, dark) { prefs.getString(homeViewKey(dark), "") }
    val view by viewFlow.collectWarm(homeViewKey(dark).name, "")
    val chosen = remember(dark, view, settings) { homeLook(dark, ArtistView.decode(view).applyTo(settings)) }
    val adaptiveFlow = remember(prefs) { prefs.getBoolean(HomeAdaptiveKey, false) }
    val adaptive by adaptiveFlow.collectWarm(HomeAdaptiveKey.name, false)
    // Nothing playing: the last Dark or Light choice.
    return if (adaptive) rememberPlayingLook(settings) ?: chosen else chosen
}

// The last song's colors, kept so there is no jump while the next cover is read.
private var lastAdaptive by mutableStateOf<HomeLook?>(null)

/** The album colors of the playing song, with that album's own "Customize Appearance" changes. */
@OptIn(ExperimentalCoroutinesApi::class)
@Composable
private fun rememberPlayingAlbum(): Album? {
    val player = LocalPlayerViewModel.current
    val item by player.currentMediaItem.collectAsStateWithLifecycle()
    val mediaStoreId = item?.mediaId?.toLongOrNull() ?: return null
    val songs = koinInject<ISongRepository>()
    val albums = koinInject<IAlbumRepository>()
    val flow =
        remember(mediaStoreId) {
            flow { emit(songs.getSongByMediaStoreId(mediaStoreId)?.albumId) }
                .flatMapLatest { id -> if (id == null) flowOf(null) else albums.getAlbumFlow(id) }
        }
    val album by flow.collectAsStateWithLifecycle(initialValue = null)
    return album
}

/** The album colors of the playing song, with that album's own "Customize Appearance" changes. */
@Composable
private fun rememberPlayingLook(settings: ColorfulXSettings): HomeLook? {
    val player = LocalPlayerViewModel.current
    val item by player.currentMediaItem.collectAsStateWithLifecycle()
    if (item == null) return null
    val album = rememberPlayingAlbum()
    val found = album?.let { rememberAlbumColors(it, settings) }
    if (found != null) {
        val first by animateColorAsState(found.first, tween(600), label = "homeFirst")
        val second by animateColorAsState(found.second, tween(600), label = "homeSecond")
        val look =
            remember(found.colors, found.settings, first, second) {
                val base = found.colors.first()
                makeLook(true, found.settings, found.colors, Color(base.r, base.g, base.b), first, second)
            }
        SideEffect { lastAdaptive = look }
        return look
    }
    return lastAdaptive
}

private fun homeLook(
    dark: Boolean,
    s: ColorfulXSettings,
): HomeLook {
    // Brightness dims the shades; 60% is the normal level.
    val level = s.brightnessLimit / 0.6f
    val factor = if (dark) level else level.coerceIn(0.7f, 1f)

    fun shade(c: ColorfulXColor) =
        ColorfulXColor((c.r * factor).coerceAtMost(1f), (c.g * factor).coerceAtMost(1f), (c.b * factor).coerceAtMost(1f))
    val colors =
        (
            s.artBackground?.let { backgroundVariants(it) }
                ?: (if (dark) DarkColors else LightColors).map { ColorfulXColor(it.red, it.green, it.blue) }
        ).map { shade(it) }
    val page = colors.first()
    return makeLook(
        dark = dark,
        s = s,
        colors = colors,
        page = Color(page.r, page.g, page.b),
        first = s.artTitle?.let { Color(it) } ?: Color(if (dark) 0xFFF5F5F5 else 0xFF111111),
        second = s.artBody?.let { Color(it) } ?: Color(if (dark) 0xFFB0B0B0 else 0xFF555555),
    )
}

private fun homeViewKey(dark: Boolean) = stringPreferencesKey("colorfulx_home_view_${if (dark) "dark" else "light"}")

/** Auto colors plus the 5 shades offered for Dark or Light. */
private fun presetLook(dark: Boolean): ColorfulXArtworkLook {
    fun grey(v: Int) = ColorfulXColor(v / 255f, v / 255f, v / 255f)
    val shades = if (dark) listOf(0, 18, 30, 42, 56) else listOf(255, 245, 235, 222, 208)
    val texts = if (dark) listOf(255, 245, 215, 176, 140) else listOf(0, 17, 51, 85, 119)
    val base = if (dark) DarkColors else LightColors
    return ColorfulXArtworkLook(
        colors = base.map { ColorfulXColor(it.red, it.green, it.blue) },
        title = grey(if (dark) 245 else 17),
        body = grey(if (dark) 176 else 85),
        textSwatches = texts.map { grey(it) },
        backgroundSwatches = shades.map { grey(it) },
    )
}

/** "Customize Appearance": the album page's editor, for the look that is showing. */
@Composable
private fun HomeAppearanceEditor(onClose: () -> Unit) {
    val prefs = koinInject<PreferencesManager>()
    val scope = rememberCoroutineScope()
    val settingsFlow = remember(prefs) { ColorfulXStore(prefs).flow }
    val settings by settingsFlow.collectWarm("warm_colorfulx_settings", ColorfulXSettings())
    val modeFlow = remember(prefs) { prefs.getString(HomeModeKey, DARK) }
    val mode by modeFlow.collectWarm(HomeModeKey.name, DARK)
    val adaptiveFlow = remember(prefs) { prefs.getBoolean(HomeAdaptiveKey, false) }
    val adaptive by adaptiveFlow.collectWarm(HomeAdaptiveKey.name, false)
    val dark = mode != LIGHT
    // In Adaptive, the playing song's album is edited.
    val album = if (adaptive) rememberPlayingAlbum() else null
    val albumColors = album?.let { rememberAlbumColors(it, settings) }
    if (album != null && albumColors == null) return
    val key = if (album != null) ArtistView.albumKey(album.title, album.artist) else homeViewKey(dark)
    val savedFlow = remember(prefs, key) { prefs.getString(key, "") }
    val saved by savedFlow.collectWarm(key.name, "")
    var edit by remember(key) { mutableStateOf<ColorfulXSettings?>(null) }

    fun save() {
        val text = edit?.let { ArtistView.of(it, settings).encode() } ?: return
        scope.launch { prefs.setString(key, text) }
    }
    LaunchedEffect(edit) {
        if (edit != null) {
            delay(300)
            save()
        }
    }
    ArtworkEditSheet(
        live = edit ?: ArtistView.decode(saved).applyTo(settings),
        look = albumColors?.look ?: remember(dark) { presetLook(dark) },
        onChange = { edit = it },
        onDismiss = {
            save()
            onClose()
        },
    )
}

private fun makeLook(
    dark: Boolean,
    s: ColorfulXSettings,
    colors: List<ColorfulXColor>,
    page: Color,
    first: Color,
    second: Color,
): HomeLook {
    val raised = lerp(page, Color.White, if (dark) 0.08f else 0.6f)
    val start = if (dark) darkColorScheme() else lightColorScheme()
    val scheme =
        start.copy(
            primary = first,
            onPrimary = page,
            primaryContainer = first,
            onPrimaryContainer = page,
            secondary = second,
            tertiary = first,
            onTertiary = page,
            surfaceTint = first,
            surfaceBright = raised,
            surfaceDim = page,
            onSecondary = page,
            secondaryContainer = first.copy(alpha = 0.18f),
            onSecondaryContainer = first,
            background = page,
            onBackground = first,
            surface = page,
            onSurface = first,
            surfaceVariant = raised,
            onSurfaceVariant = second,
            tertiaryContainer = raised,
            onTertiaryContainer = first,
            inversePrimary = second,
            surfaceContainerLowest = page,
            surfaceContainerLow = raised,
            surfaceContainer = raised,
            surfaceContainerHigh = raised,
            surfaceContainerHighest = raised,
            outline = second,
            outlineVariant = second.copy(alpha = 0.3f),
        )
    return HomeLook(
        dark = dark,
        settings = s,
        colors = colors,
        palette = PageTextPalette(first = first, second = second, third = first, featured = second, logo = null),
        scheme = scheme,
    )
}

// One engine for every page, so the gradient carries on from page to page.
private val SharedEngine = ColorfulXEngine()
private val LocalHomeThemed = compositionLocalOf { false }

/** The gradient itself. Draws nothing while the look is off. */
@Composable
internal fun HomeGradient(
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val look = rememberHomeLook()
    if (look == null || !enabled) return
    val s = look.settings
    val context = LocalContext.current
    ColorfulXBackground(
        colors = look.colors,
        modifier = modifier.background(look.scheme.background),
        speed = s.speed,
        bias = s.bias,
        noise = s.noise,
        power = s.power,
        transitionSpeed = s.transitionSpeed,
        frameLimit = s.effectiveFrameLimit(context),
        renderScale = s.renderScale,
        repeats = s.repeats,
        engine = SharedEngine,
    )
}

/** The look's colors, without the gradient. [clearBackground] lets the gradient show through pages. */
@Composable
internal fun HomeTheme(
    enabled: Boolean = true,
    clearBackground: Boolean = true,
    content: @Composable () -> Unit,
) {
    // Already themed further up.
    if (LocalHomeThemed.current) {
        content()
        return
    }
    val look = rememberHomeLook()?.takeIf { enabled }
    if (look != null) StatusIcons(darkIcons = !look.dark)
    // "background" keeps its color value, so brightness checks still get the right answer.
    val scheme =
        look?.scheme?.let { if (clearBackground) it.copy(background = it.background.copy(alpha = 0f)) else it }
            ?: MaterialTheme.colorScheme
    ForceDark(look?.dark) {
        MaterialTheme(colorScheme = scheme) {
            CompositionLocalProvider(
                LocalHomeThemed provides (look != null),
                LocalHomeAccent provides look?.palette?.first,
                LocalContentColor provides (look?.palette?.first ?: LocalContentColor.current),
                content = content,
            )
        }
    }
}

/** A whole page: the gradient with the themed [content] on it. */
@Composable
internal fun HomeBackdrop(
    enabled: Boolean = true,
    content: @Composable () -> Unit,
) {
    // The same structure when off, so the pages keep their state.
    Box(Modifier.fillMaxSize()) {
        HomeGradient(Modifier.matchParentSize(), enabled)
        HomeTheme(enabled = enabled, content = content)
    }
}

/** Gives every page and dialog the look. Artist and album pages with their own colors keep them. */
internal fun homeLookEntries(base: (Route) -> NavEntry<Route>): (Route) -> NavEntry<Route> =
    { key ->
        val entry = base(key)
        NavEntry<Route>(key = key, contentKey = entry.contentKey, metadata = entry.metadata) {
            HomeEntry(key) { entry.Content() }
        }
    }

@Composable
private fun HomeEntry(
    key: Route,
    content: @Composable () -> Unit,
) {
    val prefs = koinInject<PreferencesManager>()
    val settingsFlow = remember(prefs) { ColorfulXStore(prefs).flow }
    val settings by settingsFlow.collectWarm("warm_colorfulx_settings", ColorfulXSettings())
    val own =
        (key is ArtistDetailRoute && settings.applyArtist) || (key is AlbumDetailRoute && settings.applyAlbum)
    when {
        // The home screen draws its own, inside the picture that the glass bars blur.
        key is HomeRoute -> content()
        key is ScreenRoute -> HomeBackdrop(enabled = !own, content = content)
        else -> HomeTheme(clearBackground = false, content = content)
    }
}

/**
 * While [dark] is set, isSystemInDarkTheme() below this answers with it, so the phone's setting
 * and the app's dark mode toggle are ignored. null changes nothing.
 */
@Composable
internal fun ForceDark(
    dark: Boolean?,
    content: @Composable () -> Unit,
) {
    val base = LocalConfiguration.current
    val config =
        remember(base, dark) {
            if (dark == null) {
                base
            } else {
                Configuration(base).apply {
                    val night = if (dark) Configuration.UI_MODE_NIGHT_YES else Configuration.UI_MODE_NIGHT_NO
                    uiMode = (uiMode and Configuration.UI_MODE_NIGHT_MASK.inv()) or night
                }
            }
        }
    CompositionLocalProvider(LocalConfiguration provides config, content = content)
}

/** Status and navigation bar icons follow the look, also after the dark mode toggle is used. */
@Composable
private fun StatusIcons(darkIcons: Boolean) {
    val view = LocalView.current
    // The app's own theme. It changes with the toggle, and the icons are then set again.
    val appBackground = MaterialTheme.colorScheme.background
    val appLight by rememberUpdatedState(appBackground.luminance() >= 0.5f)
    val controller =
        remember(view) { (view.context as? Activity)?.window?.let { WindowCompat.getInsetsController(it, view) } }
    LaunchedEffect(controller, darkIcons, appBackground) {
        controller?.isAppearanceLightStatusBars = darkIcons
        controller?.isAppearanceLightNavigationBars = darkIcons
    }
    DisposableEffect(controller) {
        onDispose {
            // An artist or album page that is open keeps its own status bar icons.
            if (lightIconPages == 0) controller?.isAppearanceLightStatusBars = appLight
            controller?.isAppearanceLightNavigationBars = appLight
        }
    }
}

/** Opens from Discover's left button. Picking a look also turns "Everything else" on. */
@Composable
internal fun HomeAppearanceMenu(
    expanded: Boolean,
    onDismiss: () -> Unit,
) {
    val prefs = koinInject<PreferencesManager>()
    val scope = rememberCoroutineScope()
    var editing by remember { mutableStateOf(false) }
    if (editing) HomeAppearanceEditor { editing = false }
    DropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
        listOf(
            DARK to R.string.homelook_dark,
            LIGHT to R.string.homelook_light,
            null to R.string.homelook_adaptive,
        ).forEach { (mode, label) ->
            DropdownMenuItem(
                text = { Text(stringResource(label)) },
                onClick = {
                    onDismiss()
                    scope.launch {
                        // Adaptive keeps the last Dark or Light choice for when nothing plays.
                        if (mode != null) prefs.setString(HomeModeKey, mode)
                        prefs.setBoolean(HomeAdaptiveKey, mode == null)
                        prefs.setBoolean(ApplyOtherKey, true)
                    }
                },
            )
        }
        DropdownMenuItem(
            text = { Text(stringResource(R.string.libmenu_customize_appearance)) },
            onClick = {
                onDismiss()
                scope.launch { prefs.setBoolean(ApplyOtherKey, true) }
                editing = true
            },
        )
    }
}
