package me.spica27.spicamusic.addons.albumpage

import android.graphics.BitmapFactory
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.skydoves.landscapist.components.rememberImageComponent
import com.skydoves.landscapist.core.ImageRequest
import com.skydoves.landscapist.core.model.CachePolicy
import com.skydoves.landscapist.crossfade.CrossfadePlugin
import com.skydoves.landscapist.image.LandscapistImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import me.spica27.spicamusic.addons.thumbnails.ThumbGroup
import me.spica27.spicamusic.addons.thumbnails.ThumbRuntime
import me.spica27.spicamusic.addons.thumbnails.ThumbStore
import me.spica27.spicamusic.artwork.MusicArtwork
import me.spica27.spicamusic.ui.widget.DefaultMusicCover
import java.io.File

// Same cache rule as AudioCover, so both share the loaded full picture.
private val FullCoverRequest: ImageRequest.Builder.() -> Unit = { diskCachePolicy(CachePolicy.DISABLED) }

private const val FADE_MS = 220

/**
 * The album page cover: the saved album thumbnail is on screen from the first frame, and the saved
 * "Cover Album" picture (or, when it is not built, the full original) fades in over it.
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
        // The saved "Cover Album" picture, when built, replaces reading the original cover.
        val coverPx = if (config.active) config.choice[ThumbGroup.CoverAlbum] else null
        val saved =
            remember(artwork, coverPx, config.version) {
                coverPx
                    ?.let { ThumbStore.file(ThumbGroup.CoverAlbum, it, artwork) }
                    ?.takeIf { it.length() > 0L }
            }
        var broken by remember(saved) { mutableStateOf(false) }
        if (saved != null && !broken) {
            SavedCover(saved, onBroken = { broken = true })
        } else {
            LandscapistImage(
                imageModel = { artwork },
                modifier = Modifier.fillMaxSize(),
                requestBuilder = FullCoverRequest,
                component = rememberImageComponent { +CrossfadePlugin(duration = FADE_MS) },
                failure = { if (thumbnail == null) DefaultMusicCover() },
            )
        }
    }
}

/** Decoded off the main thread and faded in. Not kept in the thumbnail cache: it is large. */
@Composable
private fun SavedCover(
    file: File,
    onBroken: () -> Unit,
) {
    var picture by remember(file) { mutableStateOf<ImageBitmap?>(null) }
    val alpha = remember(file) { Animatable(0f) }
    LaunchedEffect(file) {
        val decoded = withContext(Dispatchers.IO) { BitmapFactory.decodeFile(file.path) }
        if (decoded == null) {
            onBroken()
        } else {
            picture = decoded.asImageBitmap()
            alpha.animateTo(1f, tween(FADE_MS))
        }
    }
    picture?.let {
        Image(
            bitmap = it,
            contentDescription = null,
            modifier = Modifier.fillMaxSize().graphicsLayer { this.alpha = alpha.value },
            contentScale = ContentScale.Crop,
        )
    }
}
