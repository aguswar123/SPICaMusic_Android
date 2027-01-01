// SPDX-License-Identifier: AGPL-3.0-or-later
package me.spica27.spicamusic.addons.artworkflow

import android.graphics.Bitmap
import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import me.spica27.spicamusic.addons.core.collectWarm
import me.spica27.spicamusic.addons.core.rememberAddonManager
import me.spica27.spicamusic.addons.player.rememberStemfyAlbum
import me.spica27.spicamusic.addons.player.rememberStemfyArt
import me.spica27.spicamusic.core.preferences.PreferencesManager
import me.spica27.spicamusic.ui.player.PlayerViewModel
import org.koin.compose.koinInject

private class PlayerCover(
    val bitmap: Bitmap,
    val colors: ArtworkFlowColors,
)

/**
 * The player's background. Draws Artwork flow while "Apply to: Player" is on,
 * otherwise [original], the player's own background.
 */
@Composable
internal fun ArtworkFlowPlayerSlot(
    player: PlayerViewModel,
    visible: Boolean,
    darkByDefault: Boolean,
    modifier: Modifier,
    original: @Composable () -> Unit,
) {
    val manager = rememberAddonManager()
    val prefs = koinInject<PreferencesManager>()
    val activeFlow = remember(manager) { manager.isActive(ArtworkFlowAddon) }
    val active by activeFlow.collectWarm("warm_artworkflow_active", false)
    val settingsFlow = remember(prefs) { ArtworkFlowStore(prefs).flow }
    val settings by settingsFlow.collectWarm("warm_artworkflow_settings", ArtworkFlowSettings())

    // Android 12 and older cannot run the effect, so the player keeps its own background.
    if (!active || !settings.applyPlayer || Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
        original()
        return
    }

    val item by player.currentMediaItem.collectAsStateWithLifecycle()
    val playing by player.isPlaying.collectAsStateWithLifecycle()
    val art = rememberStemfyArt(item, rememberStemfyAlbum(item))
    // The last cover stays while the next one is prepared, so the change can fade.
    val cover by produceState<PlayerCover?>(null, art.bitmap, art.loading) {
        val image = art.bitmap
        if (image == null) {
            if (!art.loading) value = null
            return@produceState
        }
        val next =
            withContext(Dispatchers.Default) {
                runCatching {
                    val source = image.asAndroidBitmap()
                    // The pixels of a hardware bitmap can't be read, so read a copy.
                    val bitmap =
                        if (source.config == Bitmap.Config.HARDWARE) source.copy(Bitmap.Config.ARGB_8888, false) else source
                    PlayerCover(bitmap, ArtworkFlowColors.from(bitmap))
                }.getOrNull()
            }
        if (next != null) value = next
    }
    val dark =
        when (settings.theme) {
            ArtworkFlowSettings.ON -> true
            ArtworkFlowSettings.OFF -> false
            else -> darkByDefault
        }
    ArtworkFlowBackground(
        cover = cover?.bitmap,
        colors = cover?.colors ?: ArtworkFlowColors.Fallback,
        dark = dark,
        modifier = modifier,
        settings = settings,
        playing = playing,
        visible = visible,
        lyrics = rememberArtworkFlowLyrics(settings),
    )
}
