package me.spica27.spicamusic.addons.albumpage

import me.spica27.spicamusic.addons.colorfulx.LocalPageTextPalette
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import me.spica27.spicamusic.addons.artwork.ArtistLogo
import me.spica27.spicamusic.addons.artwork.ArtistLogoImage
import me.spica27.spicamusic.addons.colordodge.CdBlend
import me.spica27.spicamusic.addons.colordodge.ColorDodgeSettings
import me.spica27.spicamusic.addons.colordodge.colorDodgeBlend
import kotlin.math.max
import kotlin.math.min

/** What the title and artist look like, the same in the page and in the top bar. */
@Immutable
internal data class AlbumTitleLook(
    val title: String,
    val artist: String?,
    val titleSize: Float,
    val artistSize: Float,
    val gap: Float,
    /** 0 = start, 1 = centre, 2 = end. */
    val place: Int,
    val style: TextStyle,
    /** The title's own font (Fonts add-on, "Album title"). The artist keeps [style]. */
    val titleStyle: TextStyle = style,
    val titleWeight: FontWeight = FontWeight.Bold,
    /** Color Dodge add-on: only its blend mode and opacity are used. Null = off. */
    val dodge: ColorDodgeSettings? = null,
    /** Artwork add-on: drawn in place of the title text (artist page only). */
    val logo: ArtistLogo? = null,
    /** Color Dodge on the logo. Null = off. */
    val logoDodge: ColorDodgeSettings? = null,
)

/** The bar's text settings, in pixels. [scale] is the wanted size in the bar against the page size. */
@Immutable
internal data class AlbumTitleBar(
    val width: Float,
    val statusBar: Float,
    val height: Float,
    val offset: Float,
    val left: Float,
    val right: Float,
    val scale: Float,
    val resizeFrom: Float,
    val margin: Float,
    val guide: Boolean,
)

/** Size of the title block and where its letters are, as measured by the bar. */
internal class AlbumTitleMeasure {
    var height by mutableIntStateOf(0)

    /** Middle of the title's first line, from the top of the block. */
    var firstLine by mutableFloatStateOf(0f)
    var title by mutableStateOf<Pair<Float, Float>?>(null)
    var artist by mutableStateOf<Pair<Float, Float>?>(null)
}

/** Where the block is drawn: top left corner, size factor. */
internal class AlbumTitlePlace(
    val x: Float,
    val y: Float,
    val scale: Float,
)

/**
 * The title and artist on their way into the top bar. The page draws them while they are clear of
 * the bar; from [inBar] on the bar draws them, above the blur. [restX], [restY] and [restWidth] are
 * the block's place in the page at rest. All state is read while drawing, so the title moves in
 * the same frame as the list.
 */
internal class AlbumTitleDock(
    val look: AlbumTitleLook,
    val bar: AlbumTitleBar,
    val measure: AlbumTitleMeasure,
    val restX: () -> Int,
    val restY: () -> Int,
    val restWidth: () -> Int,
    val scrolled: () -> Float,
) {
    private val pinCenter get() = bar.statusBar + bar.height / 2f + bar.offset

    /** How far the list scrolls until the title's first line reaches its place in the bar. */
    private val travel get() = max(1f, restY() + measure.firstLine - pinCenter)

    fun inBar(): Boolean {
        val s = scrolled()
        if (s <= 0f || restWidth() == 0) return false
        val nearBar = restY() - s <= bar.statusBar + bar.height + bar.margin
        return nearBar || s / travel >= bar.resizeFrom - 0.02f
    }

    fun place(): AlbumTitlePlace {
        val s = scrolled()
        val width = restWidth().toFloat()
        val height = measure.height.toFloat()
        val lines = listOfNotNull(measure.title, measure.artist.takeIf { look.artist != null })
        val left = lines.minOfOrNull { it.first } ?: 0f
        val right = lines.maxOfOrNull { it.second } ?: width
        val textWidth = max(1f, right - left)
        val middle = (left + right) / 2f
        val zone = max(1f, bar.width - bar.left - bar.right)
        // Never bigger than the safe zone or the bar.
        val fit =
            min(bar.scale, min(zone / textWidth, max(1f, bar.height - bar.margin / 4f) / max(1f, height)))
        val progress = (s / travel).coerceIn(0f, 1f)
        val t = ((progress - bar.resizeFrom) / max(0.01f, 1f - bar.resizeFrom)).coerceIn(0f, 1f)
        val k = t * t * (3f - 2f * t)
        val scale = 1f + (fit - 1f) * k
        val pinnedX =
            when (look.place) {
                0 -> bar.left + textWidth * fit / 2f
                2 -> bar.width - bar.right - textWidth * fit / 2f
                else -> bar.left + zone / 2f
            }
        val restCenter = restX() + middle
        val centerX = restCenter + (pinnedX - restCenter) * k
        // The first line leads, so one and two line titles stop at the same height. It moves exactly
        // with the list until it arrives, and the block shrinks around it.
        val lineY = max(pinCenter, restY() + measure.firstLine - s)
        return AlbumTitlePlace(centerX - middle * scale, lineY - measure.firstLine * scale, scale)
    }
}

/** Pure white on a dark theme, pure black on a light one. */
@Composable
internal fun albumPageTextColor(): Color =
    LocalPageTextPalette.current?.first ?: if (MaterialTheme.colorScheme.background.luminance() < 0.5f) Color.White else Color.Black

/** A logo is this many times as tall as the title's text size. */
private const val LOGO_HEIGHT = 2.2f

internal val LIGHTENING = listOf(CdBlend.ColorDodge, CdBlend.Screen, CdBlend.Plus)

/** The title and the artist. [onTitle] and [onArtist] get the left and right edge of the letters. */
@Composable
internal fun AlbumTitleBlock(
    look: AlbumTitleLook,
    modifier: Modifier = Modifier,
    onTitle: ((TextLayoutResult) -> Unit)? = null,
    onArtist: ((TextLayoutResult) -> Unit)? = null,
    /** Left edge, right edge and middle of the logo inside the block. */
    onLogo: ((Float, Float, Float) -> Unit)? = null,
) {
    val horizontal =
        when (look.place) {
            0 -> Alignment.Start
            2 -> Alignment.End
            else -> Alignment.CenterHorizontally
        }
    val textAlign =
        when (look.place) {
            0 -> TextAlign.Start
            2 -> TextAlign.End
            else -> TextAlign.Center
        }
    val dodge = look.dodge
    // These blends only lighten, so black text would disappear: they always get white text.
    val lightens = dodge != null && dodge.blend in LIGHTENING
    Column(modifier, horizontalAlignment = horizontal) {
        val logo = look.logo
        if (logo != null) {
            val logoDodge = look.logoDodge
            ArtistLogoImage(
                logo,
                look.title,
                height = look.titleSize * LOGO_HEIGHT,
                modifier =
                    Modifier
                        .onPlaced {
                            val at = it.positionInParent()
                            onLogo?.invoke(at.x, at.x + it.size.width, at.y + it.size.height / 2f)
                        }.then(
                            if (logoDodge != null) {
                                Modifier.colorDodgeBlend(logoDodge.blend.mode, logoDodge.opacity)
                            } else {
                                Modifier
                            },
                        ),
                // These blends only lighten, so a black logo would disappear.
                lightens = logoDodge != null && logoDodge.blend in LIGHTENING,
            )
        } else {
            Text(
                text = look.title,
                style = look.titleStyle,
                fontSize = look.titleSize.sp,
                fontWeight = look.titleWeight,
                textAlign = textAlign,
                color =
                    LocalPageTextPalette.current?.third
                        ?: if (lightens) Color.White else albumPageTextColor(),
                modifier = if (dodge != null) Modifier.colorDodgeBlend(dodge.blend.mode, dodge.opacity) else Modifier,
                onTextLayout = { onTitle?.invoke(it) },
            )
        }
        if (look.artist != null) {
            Text(
                text = look.artist,
                style = look.style,
                fontSize = look.artistSize.sp,
                fontWeight = FontWeight.Medium,
                textAlign = textAlign,
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f),
                modifier = Modifier.padding(top = look.gap.dp),
                onTextLayout = { onArtist?.invoke(it) },
            )
        }
    }
}

private fun TextLayoutResult.edges(
    blockWidth: Int,
    place: Int,
): Pair<Float, Float> {
    val start = (blockWidth - size.width) * place / 2f
    val left = (0 until lineCount).minOf { getLineLeft(it) }
    val right = (0 until lineCount).maxOf { getLineRight(it) }
    return (start + left) to (start + right)
}

/** The bar's copy of the title, drawn over the whole app above the blur. */
@Composable
internal fun AlbumTitleInBar(dock: AlbumTitleDock) {
    val density = LocalDensity.current

    fun Float.asDp(): Dp = with(density) { this@asDp.toDp() }
    Box(Modifier.fillMaxSize()) {
        val width = dock.restWidth()
        if (width > 0) {
            AlbumTitleBlock(
                dock.look,
                Modifier
                    .wrapContentSize(Alignment.TopStart, unbounded = true)
                    .graphicsLayer {
                        val place = dock.place()
                        translationX = place.x
                        translationY = place.y
                        scaleX = place.scale
                        scaleY = place.scale
                        transformOrigin = TransformOrigin(0f, 0f)
                        alpha = if (dock.inBar()) 1f else 0f
                    }.width(width.toFloat().asDp())
                    .onSizeChanged { dock.measure.height = it.height },
                onTitle = {
                    dock.measure.title = it.edges(width, dock.look.place)
                    dock.measure.firstLine = (it.getLineTop(0) + it.getLineBottom(0)) / 2f
                },
                onArtist = { dock.measure.artist = it.edges(width, dock.look.place) },
                onLogo = { left, right, middle ->
                    dock.measure.title = left to right
                    dock.measure.firstLine = middle
                },
            )
        }
        if (dock.bar.guide) {
            val bar = dock.bar
            Box(
                Modifier
                    .offset(x = bar.left.asDp(), y = bar.statusBar.asDp())
                    .width((bar.width - bar.left - bar.right).coerceAtLeast(0f).asDp())
                    .height(bar.height.asDp())
                    .border(1.dp, Color.Cyan),
            )
        }
    }
}
