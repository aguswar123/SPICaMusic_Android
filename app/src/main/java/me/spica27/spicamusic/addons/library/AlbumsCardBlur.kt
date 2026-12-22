@file:OptIn(ExperimentalHazeApi::class)

package me.spica27.spicamusic.addons.library

import androidx.compose.animation.core.LinearEasing
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.ExperimentalHazeApi
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazePerformanceMode
import dev.chrisbanes.haze.HazeProgressive
import dev.chrisbanes.haze.blur.HazeBlurStyle
import dev.chrisbanes.haze.blur.HazeColorEffect
import dev.chrisbanes.haze.blur.hazeBlur
import me.spica27.spicamusic.addons.thumbnails.ThumbGroup
import me.spica27.spicamusic.artwork.MusicArtwork
import me.spica27.spicamusic.ui.widget.AudioCover

/** Part of the panel height (from the sharp edge) over which the progressive blur reaches full strength. */
private const val ProgressiveRamp = 0.6f

/** [panel] = panel height / card width. [textScale] = text size compared with 2 per row. */
internal class AlbumsCardMetrics(
    val panel: Float,
    val textScale: Float,
    /** Width in dp of the card the share comes from (Album 2 per row, Artist 3 per row). */
    val twoWidth: Float,
)

/**
 * The panel takes the same share of the card at 2 and 3 per row, so both views have the same
 * shape and can later share one saved picture. The share comes from the 2 per row card.
 */
@Composable
internal fun albumsCardMetrics(style: AlbumsStyle): AlbumsCardMetrics {
    // The Fonts add-on size is included, so the panel grows with bigger text.
    val titleScale = style.titleFont?.scale ?: 1f
    val artistScale = style.artistFont?.scale ?: 1f
    val title = MaterialTheme.typography.bodyMedium.scaledToSp(style.titleSize * titleScale).lineHeight
    val artist = MaterialTheme.typography.bodySmall.scaledToSp(style.artistSize * artistScale).lineHeight
    val textHeight = with(LocalDensity.current) { title.toDp() + artist.toDp() } + style.textGap
    val screen = LocalConfiguration.current.screenWidthDp.dp
    // Artist: one line at 85% of the text size; the share comes from the 3 per row card.
    val line = MaterialTheme.typography.bodyMedium.scaledToSp(style.titleSize * 0.85f * maxOf(titleScale, artistScale)).lineHeight
    if (style.artist) {
        val lineHeight = with(LocalDensity.current) { line.toDp() }
        val threeWidth = (screen - style.padding * 2 - style.gapX * 2) / 3
        val share = ((lineHeight + style.textPadV * 2) / threeWidth).coerceIn(0.1f, 0.9f)
        if (style.columns < 4) return AlbumsCardMetrics(share, 0.85f, threeWidth.value)
        val fourWidth = (screen - style.padding * 2 - style.gapX * 3) / 4
        return AlbumsCardMetrics(share, minOf(0.72f, 0.85f * (fourWidth * share / lineHeight)), threeWidth.value)
    }
    val twoWidth = (screen - style.padding * 2 - style.gapX) / 2
    val panel = ((textHeight + style.textPadV * 2) / twoWidth).coerceIn(0.1f, 0.9f)
    if (style.columns < 3) return AlbumsCardMetrics(panel, 1f, twoWidth.value)
    val threeWidth = (screen - style.padding * 2 - style.gapX * 2) / 3
    // At most 85%, and smaller only when the two lines would not fit the panel.
    return AlbumsCardMetrics(panel, minOf(0.85f, threeWidth * panel / textHeight), twoWidth.value)
}

/**
 * The blurred panel behind the name and artist of an album card. It draws its own copy of the
 * cover ([flipped] upside down for Outside album) and blurs that copy, with the blur clamped to
 * the panel's edges, so no side fades and no sharp picture shows through.
 * [content] is centered, so the space above and below is equal.
 */
@Composable
internal fun AlbumsBlurPanel(
    artwork: MusicArtwork?,
    style: AlbumsStyle,
    flipped: Boolean,
    modifier: Modifier,
    content: @Composable () -> Unit,
) {
    var height by remember { mutableIntStateOf(0) }
    val blurStyle =
        remember(style.blur, style.tint, style.progressive, style.textTop, height) {
            albumsBlurStyle(style, height.toFloat())
        }
    // Which edge of the cover copy stays on the panel's edge.
    val fromTop = if (flipped) !style.textTop else style.textTop
    AlbumsPanelFrame(
        style = style,
        modifier = modifier.onSizeChanged { height = it.height },
        backdrop = {
            Box(
                Modifier
                    .matchParentSize()
                    .clipToBounds()
                    .hazeBlur(
                        input = HazeInput.Content,
                        style = blurStyle,
                        // The lower modes can leave see-through edges.
                        performanceMode = HazePerformanceMode.Quality,
                        expandLayerBounds = false,
                    ),
            ) {
                AudioCover(
                    artwork = artwork,
                    modifier =
                        Modifier
                            .align(if (fromTop) Alignment.TopStart else Alignment.BottomStart)
                            .fillMaxWidth()
                            .wrapContentHeight(align = if (fromTop) Alignment.Top else Alignment.Bottom, unbounded = true)
                            .aspectRatio(1f)
                            .graphicsLayer { scaleY = if (flipped) -1f else 1f },
                    thumb = style.thumbGroup,
                )
            }
        },
        content = content,
    )
}

internal val AlbumsStyle.thumbGroup: ThumbGroup
    get() = if (artist) ThumbGroup.Artist else ThumbGroup.Album

/** Panel size, strip line and centered text, shared by the live and the saved card. */
@Composable
internal fun AlbumsPanelFrame(
    style: AlbumsStyle,
    modifier: Modifier,
    backdrop: @Composable BoxScope.() -> Unit,
    content: @Composable () -> Unit,
) {
    val share = albumsCardMetrics(style).panel
    Box(
        modifier = modifier.aspectRatio(1f / share),
        contentAlignment = Alignment.Center,
    ) {
        backdrop()
        // The strip line sits on the edge that faces the picture. Only for the flat blur.
        if (!style.progressive && style.line > 0.dp) {
            Box(
                Modifier
                    .align(if (style.textTop) Alignment.BottomStart else Alignment.TopStart)
                    .fillMaxWidth()
                    .height(style.line)
                    .background(Color.White.copy(alpha = style.lineAlpha)),
            )
        }
        content()
    }
}

private fun albumsBlurStyle(
    style: AlbumsStyle,
    height: Float,
): HazeBlurStyle {
    // Progressive: only the blur radius changes, no tint and no colour fade.
    val gradient =
        if (!style.progressive || height <= 0f) {
            null
        } else if (style.textTop) {
            // Panel on top: the sharp edge is the bottom one.
            HazeProgressive.verticalGradient(
                easing = LinearEasing,
                startY = height * (1f - ProgressiveRamp),
                startIntensity = 1f,
                endY = height,
                endIntensity = 0f,
            )
        } else {
            HazeProgressive.verticalGradient(
                easing = LinearEasing,
                startY = 0f,
                startIntensity = 0f,
                endY = height * ProgressiveRamp,
                endIntensity = 1f,
            )
        }
    return HazeBlurStyle {
        blurRadius(style.blur.coerceAtLeast(1f).dp)
        noiseFactor(0f)
        blurredEdgeTreatment(BlurredEdgeTreatment.Rectangle)
        backgroundColor(Color.Transparent)
        colorEffects(
            if (style.progressive) {
                emptyList()
            } else {
                listOf(HazeColorEffect.tint(Color.Black.copy(alpha = style.tint)))
            },
        )
        // Used when the device cannot blur: keeps the text readable.
        fallbackColorEffect(HazeColorEffect.tint(Color.Black.copy(alpha = 0.55f)))
        if (gradient != null) progressive(gradient)
    }
}
