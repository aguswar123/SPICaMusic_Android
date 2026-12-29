/*
 * The "Sleeve" album card. Board, lit edge and press give are ported from AETHER
 * (https://github.com/GHOSTxASR/AETHER, GPL-3.0), Board.kt and Cards.kt, modified in 2026.
 */
package me.spica27.spicamusic.addons.library

import android.graphics.Bitmap
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import me.spica27.spicamusic.artwork.MusicArtwork
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.collectLatest
import me.spica27.spicamusic.ui.widget.AudioCover
import me.spica27.spicamusic.ui.widget.clickHighlight
import java.nio.ByteBuffer
import kotlin.math.min
import kotlin.math.sqrt
import kotlin.random.Random

/** AETHER: Corners.SleeveInset, Ink.Grey and the press give. */
private val SleeveInset = 8.dp
private const val Give = 0.028f

@Composable
internal fun AlbumsSleeveCard(
    artwork: MusicArtwork?,
    /** Album title and artist, to find the ColorfulX colors. An artist card has no title. */
    title: String,
    artist: String,
    /** The second text line. */
    detail: String,
    /** The first text line. */
    name: String,
    style: AlbumsStyle,
    radius: Dp,
    corner: (() -> Float)?,
    onClick: () -> Unit,
    modifier: Modifier,
) {
    // Both follow the "Normal corners" add-on.
    val shape = listCornerShape(radius)
    val artRadius = (radius - SleeveInset).coerceAtLeast(0.dp)
    val artShape = listCornerShape(artRadius)
    val touch = remember { MutableInteractionSource() }
    val give = touch.give()
    val colors = rememberSleeveColors(title, artist, artwork, style.sleeveSource)
    val light = colors.board != null && colors.board.luminance() > 0.5f
    val coverLight = rememberCoverLight(artwork)
    val glow = coverLight?.glow
    val glasmio = style.sleeveSource.glasmio
    val inner = style.sleeveSource.inner
    val outerTint = rememberEdgeTint(title, artist, artwork, style.sleeveSource, glasmio, coverLight?.color)
    val innerTint = rememberEdgeTint(title, artist, artwork, style.sleeveSource, inner, coverLight?.color)
    // Exactly one edge: Glasmio, or the Outline setting, or AETHER's own.
    val ownEdge = glasmio == null && style.outline <= 0.dp
    val words: @Composable () -> Unit = {
        Box(Modifier.fillMaxWidth().padding(vertical = style.textPadV)) {
            AlbumsCardText(name, detail, style, detailColor = colors.detail, titleColor = colors.title)
        }
    }
    Box(
        modifier
            .graphicsLayer {
                val s = 1f - Give * give.value
                scaleX = s
                scaleY = s
            }.drawWithContent {
                drawContent()
                // The dark outline sits outside the card, so it is drawn before the clip applies.
                if (glasmio != null) {
                    SleeveGlasmioEdge.outline(this, radius.toPx(), glasmio)
                }
            }.cardClip(shape, corner)
            .drawWithCache {
                val inset = SleeveInset.toPx()
                val wide = size.width - inset * 2f
                val top = if (style.textTop) size.height - inset - wide else inset
                val place = Rect(inset, top, inset + wide, top + wide)
                val board = SleeveBoards.of(this, layoutDirection, size, place, shape, artShape, radius.toPx(), ownEdge, lip = inner == null)
                // AETHER's cover light: 46% of the width each way from the cover's foot, strength 0.17.
                val reach = (wide * 0.46f).toInt()
                val glowAt = IntOffset(0, place.bottom.toInt() - reach)
                val glowSize = IntSize(size.width.toInt(), reach * 2)
                onDrawWithContent {
                    drawSleeveFace(board, colors, style.sleeveAlpha)
                    if (glow != null && !light) {
                        drawImage(
                            glow, IntOffset.Zero, IntSize(glow.width, glow.height), glowAt, glowSize,
                            alpha = 0.17f, blendMode = BlendMode.Plus, filterQuality = FilterQuality.Low,
                        )
                    }
                    drawContent()
                    if (glasmio != null) {
                        SleeveGlasmioEdge.draw(this, radius.toPx(), glasmio, outerTint)
                    }
                }
            }.clickHighlight(interactionSource = touch, onClick = onClick),
    ) {
        Column(
            Modifier.fillMaxWidth().padding(
                top = if (style.textTop) 0.dp else SleeveInset,
                bottom = if (style.textTop) SleeveInset else 0.dp,
            ),
        ) {
            if (style.textTop) words()
            AudioCover(
                artwork = artwork,
                modifier =
                    Modifier
                        .padding(horizontal = SleeveInset)
                        .fillMaxWidth()
                        .aspectRatio(1f)
                        // Drawn by the cover itself, so it has the cover's exact pixels.
                        .drawWithContent {
                            drawContent()
                            if (inner != null) {
                                SleeveGlasmioEdge.outline(this, artRadius.toPx(), inner)
                                SleeveGlasmioEdge.draw(this, artRadius.toPx(), inner, innerTint)
                            }
                        }.clip(artShape),
                thumb = style.thumbGroup,
            )
            if (!style.textTop) words()
        }
        // A white lit edge does not show on a light card.
        if (light && ownEdge) Box(Modifier.matchParentSize().border(1.dp, Color.Black.copy(alpha = 0.08f), shape))
        if (style.outline > 0.dp && glasmio == null) {
            Box(Modifier.matchParentSize().border(style.outline, Color.White.copy(alpha = style.outlineAlpha), shape))
        }
    }
}

private val WhiteLight = ColorFilter.tint(Color.White)

/** The card's color and light. Album cards, artist cards and song rows all use this. */
internal fun DrawScope.drawSleeveFace(
    board: ImageBitmap,
    colors: SleeveColors,
    alpha: Float,
) {
    drawRect(colors.board ?: Color.Black, size = Size(board.width.toFloat(), board.height.toFloat()), alpha = alpha)
    // A colored board already has its tone, so it takes only half of the light.
    drawImage(board, colorFilter = WhiteLight, alpha = alpha * if (colors.board == null) 1f else 0.5f)
}

/** AETHER's matte board: light from above, fine grain, a lip under the cover and a lit edge. */
internal object SleeveBoards {
    private data class Cut(val width: Int, val height: Int, val top: Int, val radius: Int, val plain: Boolean, val density: Float, val edge: Boolean, val lip: Boolean)

    private const val Kept = 12
    private val cut =
        object : LinkedHashMap<Cut, ImageBitmap>(Kept, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Cut, ImageBitmap>): Boolean = size > Kept
        }

    fun of(
        scope: Density,
        direction: LayoutDirection,
        size: Size,
        opening: Rect,
        shape: Shape,
        artShape: Shape,
        radius: Float,
        edge: Boolean,
        lip: Boolean,
    ): ImageBitmap {
        val w = size.width.toInt().coerceAtLeast(1)
        val h = size.height.toInt().coerceAtLeast(1)
        val key = Cut(w, h, opening.top.toInt(), radius.toInt(), shape is RoundedCornerShape, scope.density, edge, lip)
        return cut.getOrPut(key) { make(scope, direction, w, h, opening, shape, artShape, edge, lip) }
    }

    private fun make(
        scope: Density,
        direction: LayoutDirection,
        w: Int,
        h: Int,
        opening: Rect,
        shape: Shape,
        artShape: Shape,
        edge: Boolean,
        lip: Boolean,
    ): ImageBitmap {
        val board = Bitmap.createBitmap(w, h, Bitmap.Config.ALPHA_8)
        val line = board.rowBytes
        val bytes = ByteArray(line * h)
        val across = FloatArray(w) { x -> ((x + 0.5f - w * LightX) / (w * LightWide)).let { it * it } }
        for (y in 0 until h) {
            val down = ((y + 0.5f - h * LightY) / (h * LightTall)).let { it * it }
            val base = Top + (Foot - Top) * min(1f, y / (h * 0.86f))
            val tooth = (y and Tile - 1) * Tile
            for (x in 0 until w) {
                val far = across[x] + down
                val lit = if (far < 1f) falloff[(far * falloff.lastIndex).toInt()] else 0f
                bytes[y * line + x] = (base + Light * lit + grain[tooth + (x and Tile - 1)] + 0.5f).toInt().toByte()
            }
        }
        board.copyPixelsFromBuffer(ByteBuffer.wrap(bytes))

        with(scope) {
            val canvas = android.graphics.Canvas(board)
            val pen =
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    color = android.graphics.Color.WHITE
                }
            // The lip under the cover, where the board's cut edge faces the light.
            pen.strokeWidth = 1.dp.toPx()
            pen.alpha = 28
            canvas.save()
            canvas.translate(0f, 0.7f * density)
            // Not with the Glasmio cover edge, which takes its place.
            if (lip) canvas.drawPath(outline(artShape, opening, direction).asAndroidPath(), pen)
            canvas.restore()
            // The lit edge of the card.
            val half = 0.5.dp.toPx()
            pen.alpha = 255
            pen.shader =
                LinearGradient(
                    0f, 0f, 0f, h.toFloat(),
                    intArrayOf(0x38FFFFFF, 0x13FFFFFF, 0x0AFFFFFF), floatArrayOf(0f, 0.3f, 1f), Shader.TileMode.CLAMP,
                )
            if (edge) canvas.drawPath(outline(shape, Rect(half, half, w - half, h - half), direction).asAndroidPath(), pen)
        }
        return board.asImageBitmap()
    }

    private fun Density.outline(
        shape: Shape,
        place: Rect,
        direction: LayoutDirection,
    ): Path =
        Path().apply {
            addOutline(shape.createOutline(place.size, direction, this@outline))
            translate(Offset(place.left, place.top))
        }

    // Greys, of 255: the board at its head and foot, and what the light adds where it is nearest.
    private const val Top = 28f
    private const val Foot = 18f
    private const val Light = 21f
    private const val LightX = 0.32f
    private const val LightY = -0.08f
    private const val LightWide = 0.95f
    private const val LightTall = 0.48f

    private val falloff =
        FloatArray(512) { i ->
            val r = sqrt(i / 511f)
            1f - r * r * (3f - 2f * r)
        }

    private const val Tile = 128
    private val grain = Random(7).let { r -> FloatArray(Tile * Tile) { (r.nextFloat() + r.nextFloat() - 1f) * 2.3f } }
}

/** AETHER's Motion.fluid. */
private fun fluid(
    response: Float,
    damping: Float,
) = spring<Float>(dampingRatio = damping, stiffness = (2f * Math.PI.toFloat() / response).let { it * it })

/** How far the card has given under a finger, 0 to 1. */
@Composable
private fun InteractionSource.give(): State<Float> {
    val given = remember(this) { Animatable(0f) }
    LaunchedEffect(this) {
        interactions.collectLatest { touch ->
            when (touch) {
                is PressInteraction.Press -> given.animateTo(1f, fluid(0.26f, 1f))
                is PressInteraction.Release -> {
                    if (given.value < 0.7f) given.animateTo(0.7f, fluid(0.16f, 1f))
                    given.animateTo(0f, fluid(0.42f, 0.7f))
                }
                is PressInteraction.Cancel -> given.animateTo(0f, fluid(0.42f, 1f))
            }
        }
    }
    return given.asState()
}
