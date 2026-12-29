package me.spica27.spicamusic.addons.player

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.media3.common.MediaItem
import me.spica27.spicamusic.addons.artwork.LoopingVideo
import me.spica27.spicamusic.addons.artwork.artworkTarget
import me.spica27.spicamusic.addons.artwork.rememberArtistVideo
import me.spica27.spicamusic.artwork.artwork
import me.spica27.spicamusic.ui.widget.AudioCover

/** Where an album's cover video stood when it last stopped. */
internal class StemfyFrame(
    val albumId: Long,
    val video: String,
    val bitmap: ImageBitmap,
    val positionMs: Long,
)

/** Only the last one is kept: it fills the mini player and is where the video goes on from. */
internal object StemfyFrames {
    var last by mutableStateOf<StemfyFrame?>(null)
}

/** The mini player's cover: the album's video, paused, else the song's picture. */
@Composable
internal fun StemfyMiniCover(
    item: MediaItem?,
    modifier: Modifier = Modifier,
) {
    val lookup = rememberStemfyAlbum(item)
    val album = lookup.album
    val video = album?.let { rememberArtistVideo(it.artworkTarget()) }?.toString()
    val frame = StemfyFrames.last?.takeIf { video != null && it.video == video && it.albumId == album?.id }
    Box(modifier) {
        AudioCover(artwork = item?.mediaMetadata?.artwork(), modifier = Modifier.fillMaxSize())
        if (frame != null) {
            Image(frame.bitmap, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        }
        // The video itself, held still where the player left it. Not while the player is up.
        if (video != null && LocalMochyPlayer.current?.visible != true) {
            LoopingVideo(
                uri = video,
                playing = false,
                modifier = Modifier.matchParentSize(),
                startMs = frame?.positionMs ?: 0L,
            )
        }
    }
}
