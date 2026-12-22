package me.spica27.spicamusic.addons.albumpage

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.skydoves.landscapist.components.rememberImageComponent
import com.skydoves.landscapist.core.ImageRequest
import com.skydoves.landscapist.core.model.CachePolicy
import com.skydoves.landscapist.crossfade.CrossfadePlugin
import com.skydoves.landscapist.image.LandscapistImage
import me.spica27.spicamusic.addons.thumbnails.ThumbGroup
import me.spica27.spicamusic.addons.thumbnails.ThumbRuntime
import me.spica27.spicamusic.addons.thumbnails.ThumbStore
import me.spica27.spicamusic.artwork.MusicArtwork
import me.spica27.spicamusic.ui.widget.DefaultMusicCover

// Same cache rule as AudioCover, so both share the loaded full picture.
private val FullCoverRequest: ImageRequest.Builder.() -> Unit = { diskCachePolicy(CachePolicy.DISABLED) }

private const val FADE_MS = 220

/**
 * The album page cover: the saved album thumbnail is on screen from the first frame, and the full
 * picture fades in over it. Without a saved thumbnail only the full picture is loaded, as before.
 */
@Composable
internal fun AlbumPageInstantCover(artwork: MusicArtwork?) {
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceContainerHigh)) {
        if (artwork == null || artwork.isEmpty) {
            DefaultMusicCover()
            return@Box
        }
        val config by ThumbRuntime.config.collectAsStateWithLifecycle()
        val px = if (config.active) config.choice[ThumbGroup.Album] else null
        // Read in place on purpose: one small file, and it has to be there on the first frame.
        val thumbnail =
            remember(artwork, px, config.version) {
                if (px == null) {
                    null
                } else {
                    val saved =
                        ThumbStore.cached(ThumbGroup.Album, px, artwork)
                            ?: ThumbStore
                                .file(ThumbGroup.Album, px, artwork)
                                .takeIf { it.length() > 0L }
                                ?.let { BitmapFactory.decodeFile(it.path) }
                    saved?.asImageBitmap()
                }
            }
        if (thumbnail != null) {
            Image(
                bitmap = thumbnail,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
            )
        }
        LandscapistImage(
            imageModel = { artwork },
            modifier = Modifier.fillMaxSize(),
            requestBuilder = FullCoverRequest,
            component = rememberImageComponent { +CrossfadePlugin(duration = FADE_MS) },
            failure = { if (thumbnail == null) DefaultMusicCover() },
        )
    }
}
