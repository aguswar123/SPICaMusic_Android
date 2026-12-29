package me.spica27.spicamusic.addons.artwork

import android.graphics.Bitmap
import android.view.TextureView
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.exoplayer.ExoPlayer
import kotlinx.coroutines.delay

/**
 * A silent looping video that fills its space (centre crop). It never takes audio focus, so the
 * music keeps playing. Invisible until the first frame, so the picture under it shows till then.
 */
@Composable
internal fun LoopingVideo(
    uri: String,
    playing: Boolean,
    modifier: Modifier = Modifier,
    startMs: Long = 0L,
    /** Called with the picture and place where the video stopped. */
    onFreeze: ((Bitmap, Long) -> Unit)? = null,
) {
    val context = LocalContext.current.applicationContext
    var ratio by remember(uri) { mutableFloatStateOf(1f) }
    var ready by remember(uri) { mutableStateOf(false) }
    val player =
        remember(uri) {
            ExoPlayer.Builder(context).build().apply {
                volume = 0f
                trackSelectionParameters =
                    trackSelectionParameters.buildUpon().setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, true).build()
                repeatMode = Player.REPEAT_MODE_ONE
                setMediaItem(MediaItem.fromUri(uri), startMs)
                prepare()
            }
        }
    DisposableEffect(player) {
        val listener =
            object : Player.Listener {
                override fun onVideoSizeChanged(videoSize: VideoSize) {
                    if (videoSize.height > 0) ratio = videoSize.width * videoSize.pixelWidthHeightRatio / videoSize.height
                }

                override fun onRenderedFirstFrame() {
                    ready = true
                }
            }
        player.addListener(listener)
        onDispose {
            player.removeListener(listener)
            player.release()
        }
    }
    var texture by remember(player) { mutableStateOf<TextureView?>(null) }
    val freeze by rememberUpdatedState(onFreeze)
    LaunchedEffect(player, playing, ready) {
        player.playWhenReady = playing
        if (!playing && ready && freeze != null) {
            // The view shows a frame a moment after the player hands it over.
            delay(50)
            texture?.bitmap?.let { freeze?.invoke(it, player.currentPosition) }
        }
    }
    BoxWithConstraints(modifier.clipToBounds(), contentAlignment = Alignment.Center) {
        val wider = ratio > maxWidth.value / maxHeight.value
        val width = if (wider) maxHeight * ratio else maxWidth
        val height = if (wider) maxHeight else maxWidth / ratio
        androidx.compose.runtime.key(player) {
            AndroidView(
                factory = {
                    TextureView(it).apply {
                        isOpaque = false
                        player.setVideoTextureView(this)
                        texture = this
                    }
                },
                update = { it.alpha = if (ready) 1f else 0f },
                modifier = Modifier.requiredSize(width, height),
            )
        }
    }
}
