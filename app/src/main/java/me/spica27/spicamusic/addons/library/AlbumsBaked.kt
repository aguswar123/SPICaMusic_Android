package me.spica27.spicamusic.addons.library

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import me.spica27.spicamusic.addons.debug.DebugLog
import me.spica27.spicamusic.addons.thumbnails.AlbumBlurBake
import me.spica27.spicamusic.addons.thumbnails.AlbumBlurSpec
import me.spica27.spicamusic.addons.thumbnails.ThumbRuntime
import me.spica27.spicamusic.artwork.MusicArtwork
import kotlin.math.roundToInt

/** [image] = the saved card. [loading] = it is on disk and being read. Both off = live blur. */
internal class AlbumsBake(
    val image: Bitmap?,
    val loading: Boolean,
)

/** null while Thumbnails is off. Also tells the thumbnail builder which settings to use. */
@Composable
internal fun rememberAlbumsBlurSpec(style: AlbumsStyle): AlbumBlurSpec? {
    val cfg by ThumbRuntime.config.collectAsStateWithLifecycle()
    val metrics = albumsCardMetrics(style)
    val group = style.thumbGroup
    val px = cfg.choice[group]
    DebugLog.state("thumbs_" + if (style.artist) "artist" else "album", "active=${cfg.active} size=$px")
    if (!cfg.active || px == null) return null
    val spec =
        AlbumBlurSpec(
            px = px,
            outside = style.outside,
            textTop = style.textTop,
            progressive = style.progressive,
            radius = (style.blur * px / metrics.twoWidth).roundToInt(),
            share = (metrics.panel * 1000).roundToInt(),
            group = group,
        )
    SideEffect { if (style.recordBlurSpec) AlbumBlurBake.current[group] = spec }
    return spec
}

@Composable
internal fun rememberAlbumsBake(
    artwork: MusicArtwork?,
    style: AlbumsStyle,
): AlbumsBake {
    val spec = rememberAlbumsBlurSpec(style)
    val cfg by ThumbRuntime.config.collectAsStateWithLifecycle()
    if (spec == null || artwork == null) return AlbumsBake(null, false)
    var image by remember(artwork, spec) { mutableStateOf(AlbumBlurBake.cached(spec, artwork)) }
    var loading by remember(artwork, spec) { mutableStateOf(image == null && AlbumBlurBake.file(spec, artwork).exists()) }
    LaunchedEffect(artwork, spec, cfg.version) {
        if (image == null) {
            image = AlbumBlurBake.loadOrBake(spec, artwork)
            loading = false
        }
    }
    return AlbumsBake(image, loading)
}

/** The saved picture, with tint, strip line and text drawn on top. No live blur. */
@Composable
internal fun BoxScope.AlbumsBakedContent(
    style: AlbumsStyle,
    image: Bitmap,
    text: @Composable () -> Unit,
) {
    val bitmap = remember(image) { image.asImageBitmap() }
    Image(
        bitmap = bitmap,
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = Modifier.fillMaxWidth().aspectRatio(image.width.toFloat() / image.height),
    )
    AlbumsPanelFrame(
        style = style,
        modifier = Modifier.align(if (style.textTop) Alignment.TopStart else Alignment.BottomStart).fillMaxWidth(),
        backdrop = {
            if (!style.progressive) Box(Modifier.matchParentSize().background(Color.Black.copy(alpha = style.tint)))
        },
        content = text,
    )
}
