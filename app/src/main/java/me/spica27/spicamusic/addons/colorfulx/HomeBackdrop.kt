package me.spica27.spicamusic.addons.colorfulx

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
import androidx.compose.ui.graphics.toArgb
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
private const val DARK = "dark"
private const val LIGHT = "light"

// Gradient colors of the default Dark and Light looks.
private val DarkColors = listOf(Color(0xFF1B1F4A), Color(0xFF3A1F52), Color(0xFF0F3350))
private val LightColors = listOf(Color(0xFFDCE6FF), Color(0xFFF3DDF5), Color(0xFFD8F1EA))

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
    return remember(mode, settings) { homeLook(mode != LIGHT, settings) }
}

private fun homeLook(dark: Boolean, s: ColorfulXSettings): HomeLook {
    val base = if (dark) DarkColors else LightColors
    // The same engine as the album page picks the text colors, from a 40 x 40 "cover".
    val pixels = IntArray(1600) { base[if (it < 1000) 0 else if (it < 1360) 1 else 2].toArgb() }
    val found = ColorfulXArtworkPalette.look(pixels, 6, s.saturationBoost, s.brightnessLimit, s.repeats)
    fun text(c: ColorfulXColor): Color {
        val color = Color(c.r, c.g, c.b)
        // The engine makes light text. On a light background the same hue is darkened.
        return if (dark) color else lerp(color, Color.Black, 0.7f)
    }
    val first = text(found.title)
    val second = text(found.body)
    val page = base.first()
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
        colors = base.map { ColorfulXColor(it.red, it.green, it.blue) },
        palette = PageTextPalette(first = first, second = second, third = first, featured = second, logo = null),
        scheme = scheme,
    )
}

/** One gradient behind the home pages. It stays while the tabs and library views change. */
@Composable
internal fun HomeBackdrop(content: @Composable () -> Unit) {
    val look = rememberHomeLook()
    if (look != null) StatusIcons(darkIcons = !look.dark)
    // The same structure when off, so the pages keep their state.
    Box(Modifier.fillMaxSize()) {
        if (look != null) {
            val s = look.settings
            val context = LocalContext.current
            ColorfulXBackground(
                colors = look.colors,
                modifier = Modifier.matchParentSize().background(look.scheme.background),
                speed = s.speed,
                bias = s.bias,
                noise = s.noise,
                power = s.power,
                transitionSpeed = s.transitionSpeed,
                frameLimit = s.effectiveFrameLimit(context),
                renderScale = s.renderScale,
                repeats = s.repeats,
            )
        }
        // Pages paint "background", so it is see-through here. It keeps its color value, so code
        // that asks how bright the background is still gets the right answer.
        val scheme =
            look?.scheme?.let { it.copy(background = it.background.copy(alpha = 0f)) }
                ?: MaterialTheme.colorScheme
        ForceDark(look?.dark) {
            MaterialTheme(colorScheme = scheme) {
                CompositionLocalProvider(
                    LocalContentColor provides (look?.palette?.first ?: LocalContentColor.current),
                    content = content,
                )
            }
        }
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
    DropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
        listOf(DARK to R.string.homelook_dark, LIGHT to R.string.homelook_light).forEach { (mode, label) ->
            DropdownMenuItem(
                text = { Text(stringResource(label)) },
                onClick = {
                    onDismiss()
                    scope.launch {
                        prefs.setString(HomeModeKey, mode)
                        prefs.setBoolean(ApplyOtherKey, true)
                    }
                },
            )
        }
    }
}
