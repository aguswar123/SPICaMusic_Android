package me.spica27.spicamusic.addons.player

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.media3.common.MediaItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import me.spica27.spicamusic.addons.artwork.LoopingVideo
import me.spica27.spicamusic.addons.artwork.artworkTarget
import me.spica27.spicamusic.addons.artwork.rememberArtistVideo
import me.spica27.spicamusic.addons.thumbnails.ThumbGroup
import me.spica27.spicamusic.common.entity.Album
import me.spica27.spicamusic.storage.api.IAlbumRepository
import me.spica27.spicamusic.storage.api.ISongRepository
import me.spica27.spicamusic.ui.widget.AudioCover
import me.spica27.spicamusic.artwork.MusicArtwork
import org.koin.compose.koinInject

/** The album of the song playing, null while unknown or for a song with no album. */
@Composable
internal fun rememberStemfyAlbum(item: MediaItem?): Album? {
    val songs = koinInject<ISongRepository>()
    val albums = koinInject<IAlbumRepository>()
    val album by produceState<Album?>(null, item?.mediaId) {
        value = null
        val mediaStoreId = item?.mediaId?.toLongOrNull() ?: return@produceState
        val albumId = withContext(Dispatchers.IO) { songs.getSongByMediaStoreId(mediaStoreId)?.albumId } ?: return@produceState
        albums.getAlbumFlow(albumId).collect { value = it }
    }
    return album
}

/**
 * The player's cover: the "Cover Album" thumbnail of the Thumbnails add-on, and over it the album's
 * animated cover when the Artwork add-on has one.
 */
@Composable
internal fun StemfyCover(
    artwork: MusicArtwork?,
    album: Album?,
    videoLoaded: Boolean,
    videoPlaying: Boolean,
    modifier: Modifier = Modifier,
) {
    Box(modifier) {
        AudioCover(artwork = artwork, modifier = Modifier.fillMaxSize(), thumb = ThumbGroup.CoverAlbum)
        if (album != null && videoLoaded) {
            rememberArtistVideo(album.artworkTarget())?.let { video ->
                LoopingVideo(uri = video.toString(), playing = videoPlaying, modifier = Modifier.matchParentSize())
            }
        }
    }
}
