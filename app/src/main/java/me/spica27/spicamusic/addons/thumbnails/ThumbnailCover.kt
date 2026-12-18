package me.spica27.spicamusic.addons.thumbnails

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import me.spica27.spicamusic.artwork.MusicArtwork

/**
 * Hook target of AudioCover. Add-on off, or thumbnail not saved yet = [original]
 * (the normal loading). Saved thumbnail = the small file, no big decode.
 */
@Composable
fun ThumbnailCover(
    artwork: MusicArtwork,
    group: ThumbGroup,
    original: @Composable () -> Unit,
) {
    val cfg by ThumbRuntime.config.collectAsStateWithLifecycle()
    val px = cfg.choice[group]
    if (!cfg.active || px == null) {
        original()
        return
    }
    var bmp by remember(artwork, px) { mutableStateOf(ThumbStore.cached(group, px, artwork)) }
    var missing by remember(artwork, px, cfg.version) { mutableStateOf(false) }
    LaunchedEffect(artwork, px, cfg.version) {
        if (bmp == null) {
            val loaded = ThumbStore.load(group, px, artwork)
            if (loaded != null) bmp = loaded else missing = true
        }
    }
    val current = bmp
    if (current != null) {
        val image = remember(current) { current.asImageBitmap() }
        Image(bitmap = image, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
    } else if (missing) {
        original()
    }
}
