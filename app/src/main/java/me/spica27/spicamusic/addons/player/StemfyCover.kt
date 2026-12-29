package me.spica27.spicamusic.addons.player

import android.graphics.Bitmap
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.media3.common.MediaItem
import com.skydoves.landscapist.core.ImageRequest
import com.skydoves.landscapist.core.Landscapist
import com.skydoves.landscapist.core.model.CachePolicy
import com.skydoves.landscapist.core.model.ImageResult
import kotlin.coroutines.resume
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import me.spica27.spicamusic.addons.artwork.LoopingVideo
import me.spica27.spicamusic.addons.artwork.artworkTarget
import me.spica27.spicamusic.addons.artwork.rememberArtistVideo
import me.spica27.spicamusic.addons.thumbnails.ThumbGroup
import me.spica27.spicamusic.addons.thumbnails.ThumbRuntime
import me.spica27.spicamusic.addons.thumbnails.ThumbStore
import me.spica27.spicamusic.artwork.MusicArtwork
import me.spica27.spicamusic.artwork.artwork
import me.spica27.spicamusic.common.entity.Album
import me.spica27.spicamusic.storage.api.IAlbumRepository
import me.spica27.spicamusic.storage.api.ISongRepository
import me.spica27.spicamusic.ui.widget.DefaultMusicCover
import org.koin.compose.koinInject

/** [album] belongs to [mediaId]; while the next song's is looked up, both stay the last song's. */
internal data class StemfyAlbum(
    val mediaId: String?,
    val album: Album?,
)

@Composable
internal fun rememberStemfyAlbum(item: MediaItem?): StemfyAlbum {
    val songs = koinInject<ISongRepository>()
    val albums = koinInject<IAlbumRepository>()
    val found by produceState(StemfyAlbum(null, null), item?.mediaId) {
        val mediaId = item?.mediaId ?: return@produceState
        val albumId = mediaId.toLongOrNull()?.let { withContext(Dispatchers.IO) { songs.getSongByMediaStoreId(it)?.albumId } }
        if (albumId == null) {
            value = StemfyAlbum(mediaId, null)
        } else {
            albums.getAlbumFlow(albumId).collect { value = StemfyAlbum(mediaId, it) }
        }
    }
    return found
}

/** What the cover shows. [loading] is true only before the first picture. */
internal data class StemfyArt(
    val bitmap: ImageBitmap?,
    val loading: Boolean,
)

// The last picture shown, so that opening the player again does not start empty.
private var lastArt: ImageBitmap? = null
private var lastArtwork: MusicArtwork? = null

/** The last picture stays until the next one is decoded, so a change of album never blanks. */
@Composable
internal fun rememberStemfyArt(
    item: MediaItem?,
    lookup: StemfyAlbum,
): StemfyArt {
    var art by remember { mutableStateOf(StemfyArt(lastArt, lastArt == null)) }
    val ready = lookup.mediaId == item?.mediaId
    val artwork = if (ready) lookup.album?.artwork() ?: item?.mediaMetadata?.artwork() else null
    LaunchedEffect(ready, artwork) {
        if (!ready) return@LaunchedEffect
        // Another song of the same album: nothing is reloaded, so the video is left alone.
        if (artwork != null && artwork == lastArtwork && lastArt != null) {
            art = StemfyArt(lastArt, false)
            return@LaunchedEffect
        }
        val bitmap = artwork?.let { loadCover(it) }?.asImageBitmap()
        lastArtwork = artwork
        lastArt = bitmap
        art = StemfyArt(bitmap, false)
    }
    return art
}

/** The saved "Cover Album" thumbnail, else the picture itself. */
private suspend fun loadCover(artwork: MusicArtwork): Bitmap? {
    val config = ThumbRuntime.config.value
    val px = config.choice[ThumbGroup.CoverAlbum]
    if (config.active && px != null) {
        ThumbStore.load(ThumbGroup.CoverAlbum, px, artwork)?.let { return it }
    }
    return suspendCancellableCoroutine { waiting ->
        val request =
            ImageRequest
                .builder()
                .model(artwork)
                .size(COVER_EDGE, COVER_EDGE)
                .diskCachePolicy(CachePolicy.DISABLED)
                .build()
        val load =
            Landscapist.getInstance().enqueue(request) { result ->
                when (result) {
                    is ImageResult.Success ->
                        if (result.isFinal && waiting.isActive) waiting.resume(result.data as? Bitmap)
                    is ImageResult.Failure -> if (waiting.isActive) waiting.resume(null)
                    ImageResult.Loading -> Unit
                }
            }
        waiting.invokeOnCancellation { load.dispose() }
    }
}

private const val COVER_EDGE = 1080

/** The picture, crossfading into the next; dark while the first one comes. */
@Composable
internal fun StemfyArtImage(
    art: StemfyArt,
    modifier: Modifier = Modifier,
) {
    Crossfade(art, modifier.background(Color(0xFF1C1C1E)), tween(220), label = "stemfyArt") { shown ->
        val bitmap = shown.bitmap
        if (bitmap != null) {
            Image(bitmap, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        } else if (!shown.loading) {
            DefaultMusicCover()
        }
    }
}

/**
 * The player's cover: the "Cover Album" thumbnail of the Thumbnails add-on, and over it the album's
 * animated cover when the Artwork add-on has one.
 */
@Composable
internal fun StemfyCover(
    art: StemfyArt,
    album: Album?,
    videoPlaying: Boolean,
    modifier: Modifier = Modifier,
) {
    val video = album?.let { rememberArtistVideo(it.artworkTarget()) }?.toString()
    val frame = StemfyFrames.last?.takeIf { video != null && it.video == video && it.albumId == album?.id }
    Box(modifier) {
        StemfyArtImage(art, Modifier.fillMaxSize())
        // Shows until the video is ready again.
        if (frame != null) {
            Image(frame.bitmap, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        }
        if (album != null && video != null) {
            LoopingVideo(
                uri = video,
                playing = videoPlaying,
                modifier = Modifier.matchParentSize(),
                startMs = frame?.positionMs ?: 0L,
                onFreeze = { bitmap, ms -> StemfyFrames.last = StemfyFrame(album.id, video, bitmap.asImageBitmap(), ms) },
            )
        }
    }
}
