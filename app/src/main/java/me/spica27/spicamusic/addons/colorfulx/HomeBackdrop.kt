package me.spica27.spicamusic.addons.colorfulx

import android.app.Activity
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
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
        // Pages paint "background", so it is see-through here.
        val scheme = look?.scheme?.copy(background = Color.Transparent) ?: MaterialTheme.colorScheme
        MaterialTheme(colorScheme = scheme) {
            CompositionLocalProvider(
                LocalContentColor provides (look?.palette?.first ?: LocalContentColor.current),
                content = content,
            )
        }
    }
}

@Composable
private fun StatusIcons(darkIcons: Boolean) {
    val view = LocalView.current
    DisposableEffect(view, darkIcons) {
        val window = (view.context as? Activity)?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        val before = controller?.isAppearanceLightStatusBars
        controller?.isAppearanceLightStatusBars = darkIcons
        onDispose {
            if (controller != null && before != null && controller.isAppearanceLightStatusBars == darkIcons) {
                controller.isAppearanceLightStatusBars = before
            }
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
