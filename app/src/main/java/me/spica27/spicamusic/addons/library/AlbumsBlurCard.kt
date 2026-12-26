package me.spica27.spicamusic.addons.library

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import me.spica27.spicamusic.addons.debug.DebugCardProbe
import me.spica27.spicamusic.artwork.MusicArtwork
import me.spica27.spicamusic.ui.widget.AudioCover
import me.spica27.spicamusic.ui.widget.clickHighlight

/**
 * The card of the styled Album and Artist grids: cover, blur panel (inside or outside) and
 * outline. [text] is drawn centered on the panel.
 */
@Composable
internal fun AlbumsBlurCard(
    artwork: MusicArtwork?,
    style: AlbumsStyle,
    shape: Shape,
    corner: (() -> Float)?,
    onClick: () -> Unit,
    modifier: Modifier,
    text: @Composable () -> Unit,
) {
    // Inside: a square card. Outside: the square cover plus the panel, so the card is taller.
    val sized = if (style.outside) modifier else modifier.aspectRatio(1f)
    // With Thumbnails on, the cover and blur come from one saved picture.
    val bake = rememberAlbumsBake(artwork, style)
    val saved = bake.image
    // Read before the Box, so the placeholder of a loading card has the right height.
    val panelShare = albumsCardMetrics(style).panel
    // Debug recorder hook: saved picture, still loading, or live blur.
    val blurMode = if (saved != null) "saved" else if (bake.loading) "loading" else "live"
    DebugCardProbe((if (style.artist) "artist_" else "album_") + blurMode)
    Box(
        modifier = sized.cardClip(shape, corner).clickHighlight(onClick = onClick),
    ) {
        if (saved != null) {
            AlbumsBakedContent(style, saved, text)
        } else if (bake.loading) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .aspectRatio(if (style.outside) 1f / (1f + panelShare) else 1f)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh),
            )
        } else if (style.outside) {
            // The panel overlaps the cover by 1dp, so no thin line shows where they meet.
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy((-1).dp)) {
                val cover: @Composable () -> Unit = {
                    AudioCover(
                        artwork = artwork,
                        modifier = Modifier.fillMaxWidth().aspectRatio(1f),
                        thumb = style.thumbGroup,
                    )
                }
                val panel: @Composable () -> Unit = {
                    AlbumsBlurPanel(artwork, style, flipped = true, modifier = Modifier.fillMaxWidth(), content = text)
                }
                if (style.textTop) {
                    panel()
                    cover()
                } else {
                    cover()
                    panel()
                }
            }
        } else {
            AudioCover(
                artwork = artwork,
                modifier = Modifier.fillMaxSize(),
                thumb = style.thumbGroup,
            )
            AlbumsBlurPanel(
                artwork = artwork,
                style = style,
                flipped = false,
                modifier = Modifier.align(if (style.textTop) Alignment.TopStart else Alignment.BottomStart).fillMaxWidth(),
                content = text,
            )
        }
        // 0.dp would still draw a hairline, so skip the border completely.
        if (style.outline > 0.dp) {
            Box(Modifier.matchParentSize().border(style.outline, Color.White.copy(alpha = style.outlineAlpha), shape))
        }
    }
}
