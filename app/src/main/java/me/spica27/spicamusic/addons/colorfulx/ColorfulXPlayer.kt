package me.spica27.spicamusic.addons.colorfulx

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import me.spica27.spicamusic.addons.core.collectWarm
import me.spica27.spicamusic.addons.core.rememberAddonManager
import me.spica27.spicamusic.addons.player.MochyPlayerState
import me.spica27.spicamusic.addons.player.rememberStemfyAlbum
import me.spica27.spicamusic.core.preferences.PreferencesManager
import me.spica27.spicamusic.ui.player.LocalPlayerViewModel
import me.spica27.spicamusic.ui.player.PlayerViewModel
import org.koin.compose.koinInject

/** The player's text and icon color: ColorfulX's "First color" while it has the player, else white. */
internal val LocalPlayerInk = compositionLocalOf { Color.White }

/** True while the player fills the screen, so the gradients of the pages under it stop moving. */
private var pagesCovered by mutableStateOf(false)

internal fun colorfulXPagesCovered(): Boolean = pagesCovered

/** Watches the player and tells the pages under it when they are fully hidden. */
@Composable
internal fun ColorfulXCoverPages(state: MochyPlayerState) {
    val covered by remember(state) { derivedStateOf { state.progress.value >= 0.999f } }
    DisposableEffect(covered) {
        pagesCovered = covered
        onDispose { pagesCovered = false }
    }
}

/** The colors for the current song's album, or null while ColorfulX does not have the player. */
@Composable
private fun rememberPlayerColors(player: PlayerViewModel): AlbumColors? {
    val manager = rememberAddonManager()
    val prefs = koinInject<PreferencesManager>()
    val activeFlow = remember(manager) { manager.isActive(ColorfulXAddon) }
    val active by activeFlow.collectWarm("warm_colorfulx_active", false)
    val settingsFlow = remember(prefs) { ColorfulXStore(prefs).flow }
    val settings by settingsFlow.collectWarm("warm_colorfulx_settings", ColorfulXSettings())
    if (!active || !settings.applyPlayer) return null

    val item by player.currentMediaItem.collectAsStateWithLifecycle()
    val lookup = rememberStemfyAlbum(item)
    val album = lookup.album
    val found = if (album != null) rememberAlbumColors(album, settings) else null
    // The last colors stay while the next album's are read; the engine then fades to them.
    var last by remember { mutableStateOf<AlbumColors?>(null) }
    SideEffect {
        if (found != null) {
            last = found
        } else if (album == null && lookup.mediaId != null) {
            last = null // A song with no album keeps the player's normal look.
        }
    }
    return found ?: last
}

/** Gives the player inside [content] its ink color. */
@Composable
internal fun ColorfulXPlayerInk(content: @Composable () -> Unit) {
    val ink = rememberPlayerColors(LocalPlayerViewModel.current)?.first ?: Color.White
    CompositionLocalProvider(LocalPlayerInk provides ink, content = content)
}

/**
 * The player's background: the gradient while "Apply to: Player" is on, otherwise [original].
 * It moves only while the player is on screen and music plays. A color change still finishes
 * while paused.
 */
@Composable
internal fun ColorfulXPlayerSlot(
    player: PlayerViewModel,
    onScreen: Boolean,
    modifier: Modifier = Modifier,
    original: @Composable () -> Unit,
) {
    val shown = rememberPlayerColors(player)
    if (shown == null) {
        original()
        return
    }
    val playing by player.isPlaying.collectAsStateWithLifecycle()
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
            enabled = onScreen && playing,
            finishFade = onScreen,
        )
        // Keeps the text readable on light colors.
        Box(Modifier.matchParentSize().background(Color.Black.copy(alpha = 0.15f)))
    }
}
