package me.spica27.spicamusic.addons.colorfulx

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import me.spica27.spicamusic.addons.core.collectWarm
import me.spica27.spicamusic.addons.core.rememberAddonManager
import me.spica27.spicamusic.common.entity.Album
import me.spica27.spicamusic.core.preferences.PreferencesManager
import org.koin.compose.koinInject

/**
 * The player's gradient while "Apply to: Player" is on: the same colors as the album's page,
 * including that album's "Edit view". Draws nothing otherwise, or for a song with no album.
 */
@Composable
internal fun ColorfulXPlayerBackground(
    album: Album?,
    animate: Boolean,
    modifier: Modifier = Modifier,
) {
    val manager = rememberAddonManager()
    val prefs = koinInject<PreferencesManager>()
    val activeFlow = remember(manager) { manager.isActive(ColorfulXAddon) }
    val active by activeFlow.collectWarm("warm_colorfulx_active", false)
    val settingsFlow = remember(prefs) { ColorfulXStore(prefs).flow }
    val settings by settingsFlow.collectWarm("warm_colorfulx_settings", ColorfulXSettings())
    if (!active || !settings.applyPlayer || album == null) return

    val found = rememberAlbumColors(album, settings)
    // The last colors stay while the next album's are read; the engine then fades to them.
    var last by remember { mutableStateOf<AlbumColors?>(null) }
    SideEffect { if (found != null) last = found }
    val shown = found ?: last ?: return
    val s = shown.settings
    val context = LocalContext.current
    Box(modifier) {
        ColorfulXBackground(
            colors = shown.colors,
            speed = s.speed,
            bias = s.bias,
            noise = s.noise,
            power = s.power,
            transitionSpeed = s.transitionSpeed,
            frameLimit = s.effectiveFrameLimit(context),
            renderScale = s.renderScale,
            repeats = s.repeats,
            enabled = animate,
        )
        // Keeps the white text readable on light colors.
        Box(Modifier.matchParentSize().background(Color.Black.copy(alpha = 0.15f)))
    }
}
