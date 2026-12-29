package me.spica27.spicamusic.addons.player

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Modifier
import androidx.media3.common.MediaItem
import me.spica27.spicamusic.artwork.artwork
import me.spica27.spicamusic.ui.widget.AudioCover

/**
 * The mini player's cover: the song's picture. An album's video is not made here: the one in
 * [StemfyVideoCover] lies over this place, told by this that the mini player is there.
 */
@Composable
internal fun StemfyMiniCover(
    item: MediaItem?,
    modifier: Modifier = Modifier,
) {
    val state = LocalMochyPlayer.current
    DisposableEffect(state) {
        state?.let { it.minis++ }
        onDispose { state?.let { it.minis-- } }
    }
    AudioCover(artwork = item?.mediaMetadata?.artwork(), modifier = modifier)
}
