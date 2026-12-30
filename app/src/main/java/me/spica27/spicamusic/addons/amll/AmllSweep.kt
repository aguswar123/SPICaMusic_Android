// SPDX-License-Identifier: AGPL-3.0-only
// Ported to Kotlin from applemusic-like-lyrics (AMLL), https://github.com/amll-dev/applemusic-like-lyrics
// Modified in 2026. License text: third_party/amll/LICENSE

package me.spica27.spicamusic.addons.amll

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.style.ResolvedTextDirection
import kotlin.math.roundToInt

private const val TILT_DEGREES = 0.02f
// Room around the text for letters that reach outside their box.
private const val MARGIN = 16

/**
 * The line rendered once as a picture. Moving pixels of a picture is smooth at any position,
 * while Android may round moving text to whole pixels.
 */
internal class AmllPicture {
    private var image: ImageBitmap? = null
    private var source: TextLayoutResult? = null
    private var tint = Color.Unspecified

    fun of(
        scope: DrawScope,
        layout: TextLayoutResult,
        color: Color,
    ): ImageBitmap {
        image?.let { if (source === layout && tint == color) return it }
        val created = ImageBitmap(layout.size.width + MARGIN * 2, layout.size.height + MARGIN * 2)
        CanvasDrawScope().draw(scope, scope.layoutDirection, Canvas(created), Size(created.width.toFloat(), created.height.toFloat())) {
            drawText(layout, color = color, topLeft = Offset(MARGIN.toFloat(), MARGIN.toFloat()))
        }
        image = created
        source = layout
        tint = color
        return created
    }

    /** Frees the memory once the line no longer floats. */
    fun clear() {
        image = null
        source = null
    }
}

private val EaseOut = CubicBezierEasing(0f, 0f, 0.58f, 1f)

/** The part of one word on one visual line. */
private class Segment(
    val line: Int,
    val left: Float,
    val right: Float,
) {
    // The strip this segment masks. Strips of a visual line meet, so no letter edge is missed.
    var from = 0f
    var to = 0f
}

private class SweptWord(
    val start: Long,
    val end: Long,
    val segments: List<Segment>,
) {
    val width = segments.sumOf { (it.right - it.left).toDouble() }.toFloat()
}

/**
 * AMLL's word highlight: one soft edge travels through the words of a line in time with them.
 * It is drawn as a mask over the finished text, so wrapping and letter spacing stay as they are.
 */
internal class AmllSweep private constructor(
    private val layout: TextLayoutResult,
    private val words: List<SweptWord>,
) {
    /** [unsung] is the alpha of the part not reached yet. [edge] is the soft edge, relative to the line height. */
    fun DrawScope.mask(
        time: Long,
        unsung: Float,
        edge: Float,
        lifts: FloatArray?,
    ) {
        val lineHeight = layout.getLineBottom(0) - layout.getLineTop(0)
        val fade = (lineHeight * edge).coerceAtLeast(1f)

        // Distance travelled so far. The first and last words get extra room for the soft edge.
        var travelled = 0f
        words.forEachIndexed { index, word ->
            var distance = word.width
            if (index == 0) distance += fade * 1.5f
            if (index == words.lastIndex) distance += fade * 0.5f
            val part =
                if (word.end > word.start) {
                    ((time - word.start).toFloat() / (word.end - word.start)).coerceIn(0f, 1f)
                } else if (time >= word.start) {
                    1f
                } else {
                    0f
                }
            travelled += distance * part
        }

        val bright = Color.Black
        val dim = Color.Black.copy(alpha = unsung)
        var before = 0f
        for ((wordIndex, word) in words.withIndex()) {
            // The mask rises with its word.
            val rise = lifts?.get(wordIndex) ?: 0f
            // Right end of the soft edge, measured from the start of this word.
            var reach = (travelled - before - fade).coerceIn(0f, word.width + fade)
            before += word.width
            word.segments.forEachIndexed { index, segment ->
                val length = segment.right - segment.left
                val last = index == word.segments.lastIndex
                val here = if (last) reach else reach.coerceAtMost(length + fade)
                val end = segment.left + here
                drawRect(
                    brush = Brush.horizontalGradient(listOf(bright, dim), startX = end - fade, endX = end),
                    topLeft = Offset(segment.from, layout.getLineTop(segment.line) - rise),
                    size =
                        Size(
                            (segment.to - segment.from).coerceAtLeast(0f),
                            layout.getLineBottom(segment.line) - layout.getLineTop(segment.line),
                        ),
                    blendMode = BlendMode.DstIn,
                )
                reach = (reach - length).coerceAtLeast(0f)
            }
        }
    }

    /**
     * How far each word has risen, in pixels. As in AMLL, a word eases up from its start over its
     * own length, but never faster than [shortestMs]. After the line ends ([sinceEndMs] > 0) each word
     * plays the same motion backwards from where it was.
     */
    fun lifts(
        time: Long,
        height: Float,
        shortestMs: Float,
        sinceEndMs: Float,
    ): FloatArray =
        FloatArray(words.size) { index ->
            val word = words[index]
            val duration = maxOf(shortestMs, (word.end - word.start).toFloat(), 1f)
            val reached = (time - word.start).toFloat().coerceIn(0f, duration)
            val part = ((reached - sinceEndMs) / duration).coerceIn(0f, 1f)
            height * EaseOut.transform(part)
        }

    /** Draws the picture once for every distinct height, each time clipped to the words at that height. */
    fun DrawScope.floating(
        lifts: FloatArray,
        picture: AmllPicture,
        color: Color,
    ) {
        val image = picture.of(this, layout, color)
        // Eighth pixel steps let words that rose equally share one draw.
        val heights = IntArray(lifts.size) { (lifts[it] * 8f).roundToInt() }
        val areas = HashMap<Int, Path>()

        fun add(
            height: Int,
            line: Int,
            from: Float,
            to: Float,
        ) {
            areas.getOrPut(height) { Path() }.addRect(Rect(from, layout.getLineTop(line), to, layout.getLineBottom(line)))
        }

        val used = BooleanArray(layout.lineCount)
        words.forEachIndexed { index, word ->
            word.segments.forEach {
                used[it.line] = true
                add(heights[index], it.line, it.from, it.to)
            }
        }
        for (line in used.indices) if (!used[line]) add(0, line, 0f, layout.size.width.toFloat())

        areas.forEach { (height, area) ->
            // The tilt is too small to see. It keeps Android from rounding the position.
            withTransform({
                translate(top = -height / 8f)
                rotate(TILT_DEGREES, Offset.Zero)
            }) {
                clipPath(area) { drawImage(image, topLeft = Offset(-MARGIN.toFloat(), -MARGIN.toFloat())) }
            }
        }
    }

    companion object {
        /** Returns null when the words can't be found in the text, or the text runs right to left. */
        fun of(
            layout: TextLayoutResult,
            words: List<AmllWord>,
        ): AmllSweep? {
            val text = layout.layoutInput.text.text
            if (text.isEmpty() || layout.getParagraphDirection(0) == ResolvedTextDirection.Rtl) return null
            var cursor = 0
            val swept = mutableListOf<SweptWord>()
            for (word in words) {
                val bare = word.text.trim()
                if (bare.isEmpty()) continue
                val at = text.indexOf(bare, cursor)
                if (at < 0) return null
                cursor = at + bare.length
                val segments =
                    (layout.getLineForOffset(at)..layout.getLineForOffset(cursor - 1)).mapNotNull { line ->
                        val first = maxOf(at, layout.getLineStart(line))
                        val after = minOf(cursor, layout.getLineEnd(line, visibleEnd = true))
                        if (after <= first) {
                            null
                        } else {
                            Segment(line, layout.getBoundingBox(first).left, layout.getBoundingBox(after - 1).right)
                        }
                    }
                swept.add(SweptWord(word.start, word.end, segments))
            }
            if (swept.isEmpty()) return null
            swept.flatMap { it.segments }.groupBy { it.line }.values.forEach { row ->
                row.forEachIndexed { index, segment ->
                    segment.from = if (index == 0) 0f else segment.left
                    segment.to = row.getOrNull(index + 1)?.left ?: layout.size.width.toFloat()
                }
            }
            return AmllSweep(layout, swept)
        }
    }
}
