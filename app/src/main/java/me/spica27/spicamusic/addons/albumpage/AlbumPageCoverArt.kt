package me.spica27.spicamusic.addons.albumpage

import android.os.Build
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layoutId
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import me.spica27.spicamusic.addons.artwork.LiveCoverBlur
import me.spica27.spicamusic.artwork.MusicArtwork
import kotlin.math.min
import kotlin.math.roundToInt

/** The "Scroll animation" settings: extra [zoom] and [parallax] as shares, [blurPx] in raw pixels, [fade] as a share of the cover height. */
@Immutable
internal data class AlbumCoverMotion(
    val zoom: Float,
    val parallax: Float,
    val blurPx: Float,
    val fade: Float,
)

/** null = the scroll animation is switched off. */
@Composable
internal fun rememberAlbumCoverMotion(values: Map<AlbumPageOpt, Float>): AlbumCoverMotion? {
    if (values.getValue(AlbumPageOpt.ScrollAnimOn) < 0.5f) return null
    return AlbumCoverMotion(
        zoom = values.getValue(AlbumPageOpt.ScrollZoom) / 100f,
        parallax = values.getValue(AlbumPageOpt.ScrollParallax) / 100f,
        blurPx = values.getValue(AlbumPageOpt.ScrollBlur),
        fade = values.getValue(AlbumPageOpt.ScrollFade) / 100f,
    )
}

// The scroll blur grows from the first to the second share of the cover height, then holds.
internal const val BLUR_FROM = 0.02f
internal const val BLUR_FULL = 0.55f
private const val ZOOM_ORIGIN_Y = 0.35f

// The bottom fade comes in over this first share of the cover height, so the page at rest is unchanged.
private const val FADE_IN_BY = 0.1f

// In pixels, at the bottom edge of the fade.
private const val EDGE_SOLID = 3f
private const val EDGE_OVER = 2f

/** Cover height divided by its width: the cover is 7/6 as tall as it is wide. */
internal const val COVER_RATIO = 7f / 6f

// With a clear fade, the cover starts to disappear at this share of its height.
private const val CLEAR_FROM = 0.5f

// Eased, so neither the start nor the end of the fade can be seen as a line.
private val ClearStops =
    arrayOf(
        0f to Color.Black,
        0.25f to Color.Black.copy(alpha = 0.84f),
        0.5f to Color.Black.copy(alpha = 0.5f),
        0.75f to Color.Black.copy(alpha = 0.16f),
        1f to Color.Transparent,
    )

/**
 * Fades the cover to fully transparent at its bottom edge. The part of the blur below the cover
 * is hidden, as it is mixed with the page color. Needs an offscreen layer.
 */
private fun DrawScope.drawClearFade() {
    val coverHeight = (size.width * COVER_RATIO).roundToInt().toFloat()
    drawRect(
        brush =
            Brush.verticalGradient(
                colorStops = *ClearStops,
                startY = coverHeight * CLEAR_FROM,
                endY = coverHeight,
            ),
        blendMode = BlendMode.DstIn,
    )
}

/** Height of the cover together with its bottom blur, which may end below the cover. */
internal fun albumCoverArtHeight(
    coverHeight: Int,
    blurDown: Int,
): Int = maxOf(coverHeight, blurDown)

/**
 * The cover and its still bottom blur as one picture, drawn behind the song list. It is not a list
 * item, so it moves itself with the scroll. With [motion], scrolling also zooms it, moves it slower
 * than the list and blurs it live (Android 12 and up). [scrolled] is how far the page has scrolled,
 * in pixels; it is only read while drawing, so scrolling does not recompose.
 * Once the picture is off screen it stays set up but is not drawn, so it costs no blur work.
 */
@Composable
internal fun AlbumCoverArt(
    artwork: MusicArtwork?,
    blur: AlbumCoverBlur?,
    motion: AlbumCoverMotion?,
    scrolled: () -> Float,
    /** Artwork add-on: set for a moving cover, which is then blurred live. */
    live: HazeState? = null,
    /** ColorfulX add-on: fade to transparent instead of into the page color. */
    clearFade: Boolean = false,
    cover: @Composable () -> Unit,
) {
    val background = MaterialTheme.colorScheme.background
    // A clear fade shows the gradient, so the blur must not tint the cover with the page color.
    val bandBlur = if (clearFade) blur?.copy(tint = 0f) else blur
    // Outer layer: parallax, the bottom fade, and the clip that keeps the zoom inside the picture's own area.
    val moving =
        if (motion == null) {
            Modifier
                .graphicsLayer {
                    translationY = -scrolled()
                    if (clearFade) compositingStrategy = CompositingStrategy.Offscreen
                }.drawWithContent {
                    if (size.height - scrolled() > 0f) {
                        drawContent()
                        if (clearFade) drawClearFade()
                    }
                }
        } else {
            Modifier
                .graphicsLayer {
                    val coverHeight = size.width * COVER_RATIO
                    val y = scrolled()
                    // Whole pixels, so the bottom edge never lands between two screen pixels.
                    translationY = (min(y, coverHeight) * motion.parallax).roundToInt() - y
                    if (clearFade) compositingStrategy = CompositingStrategy.Offscreen
                }.drawWithContent {
                    val y = scrolled()
                    val coverHeight = size.width * COVER_RATIO
                    if (size.height + min(y, coverHeight) * motion.parallax - y > 0f) {
                        drawContent()
                        if (clearFade) {
                            drawClearFade()
                            return@drawWithContent
                        }
                        // Drawn over the zoomed and blurred picture, so its cut edge always ends
                        // in the page background.
                        val fadeHeight = min(coverHeight * motion.fade, size.height)
                        val strength = (y / (coverHeight * FADE_IN_BY)).coerceIn(0f, 1f)
                        if (fadeHeight > 0f && strength > 0f) {
                            val top = size.height - fadeHeight
                            // Solid a few pixels before the edge and a little past it, so no cover
                            // colour can show as a thin line.
                            val solidFrom = size.height - EDGE_SOLID
                            drawRect(
                                brush =
                                    Brush.verticalGradient(
                                        0f to Color.Transparent,
                                        1f to background,
                                        startY = top,
                                        endY = solidFrom,
                                    ),
                                topLeft = Offset(0f, top),
                                size = Size(size.width, size.height + EDGE_OVER - top),
                                alpha = strength,
                            )
                        }
                    }
                }
                // Middle layer: the live blur, over the cover and the bottom blur together.
                .graphicsLayer {
                    val progress = (scrolled() / (size.width * COVER_RATIO)).coerceIn(0f, 1f)
                    val t = ((progress - BLUR_FROM) / (BLUR_FULL - BLUR_FROM)).coerceIn(0f, 1f)
                    val radius = motion.blurPx * t * t * (3f - 2f * t)
                    renderEffect =
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && radius > 0.5f) {
                            BlurEffect(radius, radius, TileMode.Clamp)
                        } else {
                            null
                        }
                    clip = true
                }
                // Inner layer: the zoom.
                .graphicsLayer {
                    val coverHeight = size.width * COVER_RATIO
                    val progress = (scrolled() / coverHeight).coerceIn(0f, 1f)
                    val scale = 1f + motion.zoom * progress
                    scaleX = scale
                    scaleY = scale
                    transformOrigin = TransformOrigin(0.5f, ZOOM_ORIGIN_Y * coverHeight / size.height)
                }
        }
    Layout(
        modifier = moving,
        content = {
            Box(Modifier.layoutId("cover").then(if (live != null) Modifier.hazeSource(live) else Modifier)) { cover() }
            if (bandBlur != null) {
                Box(Modifier.layoutId("blur")) {
                    if (live != null) LiveCoverBlur(live, bandBlur) else AlbumCoverBlurBand(artwork, bandBlur)
                }
            }
        },
    ) { measurables, constraints ->
        val width = constraints.maxWidth
        val coverHeight = (width * COVER_RATIO).roundToInt()
        val coverPlaceable =
            measurables.first { it.layoutId == "cover" }
                .measure(Constraints.fixed(width, coverHeight))
        val blurTop = blur?.top?.dp?.roundToPx() ?: 0
        val blurDown = blur?.down?.dp?.roundToPx() ?: 0
        val blurPlaceable =
            measurables.firstOrNull { it.layoutId == "blur" }
                ?.measure(Constraints.fixed(width, (blurDown - blurTop).coerceAtLeast(0)))
        layout(width, albumCoverArtHeight(coverHeight, blurDown)) {
            coverPlaceable.place(0, 0)
            blurPlaceable?.place(0, blurTop)
        }
    }
}
