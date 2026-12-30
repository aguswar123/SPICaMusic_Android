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
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.style.ResolvedTextDirection
import java.text.BreakIterator
import kotlin.math.roundToInt

private const val TILT_DEGREES = 0.02f
// Room around the text for letters that reach outside their box.
private const val MARGIN = 48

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

private class Letter(
    val line: Int,
    val left: Float,
    val right: Float,
    /** Position within the held word. */
    val index: Int,
    val from: Float,
    val to: Float,
)

/** Where everything is at one moment: the height of each word, and the letters of held words. */
internal class AmllMotion(
    val lifts: FloatArray,
    val poses: Array<List<AmllHeld.Pose>?>,
)

private class SweptWord(
    val start: Long,
    val end: Long,
    val segments: List<Segment>,
) {
    val width = segments.sumOf { (it.right - it.left).toDouble() }.toFloat()

    // Set for the syllables of held words.
    var held: AmllHeld? = null
    var letters: List<Letter> = emptyList()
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
                val above = if (segment.line == 0) MARGIN.toFloat() else 0f
                val below = if (segment.line == layout.lineCount - 1) MARGIN.toFloat() else 0f
                drawRect(
                    brush = Brush.horizontalGradient(listOf(bright, dim), startX = end - fade, endX = end),
                    topLeft = Offset(segment.from, layout.getLineTop(segment.line) - rise - above),
                    size =
                        Size(
                            (segment.to - segment.from).coerceAtLeast(0f),
                            layout.getLineBottom(segment.line) - layout.getLineTop(segment.line) + above + below,
                        ),
                    blendMode = BlendMode.DstIn,
                )
                reach = (reach - length).coerceAtLeast(0f)
            }
        }
    }

    /**
     * Word heights and held letter positions. As in AMLL, a word eases up from its start over its own
     * length, but never faster than [AmllSettings.floatMs]. After the line ends each motion runs back.
     */
    fun motion(
        time: Long,
        sinceEndMs: Float,
        em: Float,
        background: Boolean,
        settings: AmllSettings,
    ): AmllMotion {
        // AMLL lifts background vocals twice as far.
        val rise = if (settings.wordFloat) settings.floatHeight * (if (background) 2f else 1f) else 0f
        val lifts = FloatArray(words.size)
        val poses = arrayOfNulls<List<AmllHeld.Pose>>(words.size)
        words.forEachIndexed { index, word ->
            val held = word.held
            if (held != null && settings.emphasis) {
                poses[index] =
                    word.letters.map {
                        held.pose(it.index, time, sinceEndMs, rise, settings.emphasisStrength, background)
                    }
            } else {
                val duration = maxOf(settings.floatMs, (word.end - word.start).toFloat(), 1f)
                val reached = (time - word.start).toFloat().coerceIn(0f, duration)
                val part = ((reached - sinceEndMs) / duration).coerceIn(0f, 1f)
                lifts[index] = em * rise * EaseOut.transform(part)
            }
        }
        return AmllMotion(lifts, poses)
    }

    // The first and last lines also reach past the text, for accents and tails.
    private fun top(line: Int): Float = layout.getLineTop(line) - if (line == 0) MARGIN else 0

    private fun bottom(line: Int): Float = layout.getLineBottom(line) + if (line == layout.lineCount - 1) MARGIN else 0

    /** Draws the text in pieces, each clipped to its word or letter and moved. */
    fun DrawScope.floating(
        motion: AmllMotion,
        em: Float,
        text: DrawScope.() -> Unit,
    ) {
        // Pieces that only moved up share one draw per height, in eighth pixel steps.
        val areas = HashMap<Int, Path>()

        fun add(
            lift: Float,
            line: Int,
            from: Float,
            to: Float,
        ) {
            areas
                .getOrPut((lift * 8f).roundToInt()) { Path() }
                .addRect(Rect(from, top(line), to, bottom(line)))
        }

        val used = BooleanArray(layout.lineCount)
        words.forEachIndexed { index, word ->
            word.segments.forEach { used[it.line] = true }
            val poses = motion.poses[index]
            if (poses == null) {
                word.segments.forEach { add(motion.lifts[index], it.line, it.from, it.to) }
            } else {
                word.letters.forEachIndexed { at, letter ->
                    val pose = poses[at]
                    if (pose.scale - 1f < 0.0005f) {
                        add(pose.y * em, letter.line, letter.from, letter.to)
                    } else {
                        val top = top(letter.line)
                        val bottom = bottom(letter.line)
                        withTransform({
                            translate(left = pose.x * em, top = -pose.y * em)
                            scale(pose.scale, pose.scale, Offset((letter.left + letter.right) / 2f, (top + bottom) / 2f))
                            rotate(TILT_DEGREES, Offset.Zero)
                        }) {
                            clipRect(letter.from, top, letter.to, bottom) { text() }
                        }
                    }
                }
            }
        }
        for (line in used.indices) if (!used[line]) add(0f, line, -MARGIN.toFloat(), (layout.size.width + MARGIN).toFloat())

        areas.forEach { (height, area) ->
            // The tilt is too small to see. It keeps Android from rounding the position.
            withTransform({
                translate(top = -height / 8f)
                rotate(TILT_DEGREES, Offset.Zero)
            }) {
                clipPath(area) { text() }
            }
        }
    }

    /** The picture drawn where the text itself would be. */
    fun DrawScope.drawPicture(
        picture: AmllPicture,
        color: Color,
    ) {
        drawImage(picture.of(this, layout, color), topLeft = Offset(-MARGIN.toFloat(), -MARGIN.toFloat()))
    }

    companion object {
        /** Returns null when the words can't be found in the text, or the text runs right to left. */
        fun of(
            layout: TextLayoutResult,
            words: List<AmllWord>,
            heldMs: Float,
            heldLetters: Int,
            /** Held words finish swelling by this time, or null to let them run as long as AMLL does. */
            finishBy: Long?,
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
                    // Outer pieces reach past the text, so edge letters can grow without being cut.
                    segment.from = if (index == 0) -MARGIN.toFloat() else segment.left
                    segment.to = row.getOrNull(index + 1)?.left ?: (layout.size.width + MARGIN).toFloat()
                }
            }
            markHeld(layout, words.filter { it.text.isNotBlank() }, swept, heldMs, heldLetters, finishBy)
            return AmllSweep(layout, swept)
        }

        /** AMLL's rule: joined syllables count as one word. Held long enough and short enough, it grows. */
        private fun markHeld(
            layout: TextLayoutResult,
            source: List<AmllWord>,
            swept: List<SweptWord>,
            heldMs: Float,
            heldLetters: Int,
            finishBy: Long?,
        ) {
            val text = layout.layoutInput.text.text
            val graphemes = BreakIterator.getCharacterInstance()
            graphemes.setText(text)
            var first = 0
            var cursor = 0
            while (first < source.size) {
                var last = first
                while (
                    last + 1 < source.size &&
                    !source[last].text.last().isWhitespace() &&
                    !source[last].text.trim().isCjk() &&
                    !source[last + 1].text.first().isWhitespace() &&
                    !source[last + 1].text.trim().isCjk()
                ) {
                    last++
                }
                val part = source.subList(first, last + 1)
                val joined = part.joinToString("") { it.text }.trim()
                val start = part.minOf { it.start }
                val duration = part.maxOf { it.end } - start
                val shortEnough = joined.isCjk() || joined.length in 2..heldLetters

                // The letters of each syllable, in text offsets.
                val pieces =
                    part.map { word ->
                        val bare = word.text.trim()
                        val at = text.indexOf(bare, cursor)
                        cursor = at + bare.length
                        val bounds = mutableListOf<IntRange>()
                        var from = at
                        while (from < cursor) {
                            val next = graphemes.following(from).let { if (it == BreakIterator.DONE) cursor else minOf(it, cursor) }
                            bounds.add(from until next)
                            from = next
                        }
                        bounds
                    }

                if (duration >= heldMs && shortEnough) {
                    val held = AmllHeld(start, duration, pieces.sumOf { it.size }, last == source.lastIndex, finishBy)
                    var index = 0
                    pieces.forEachIndexed { piece, bounds ->
                        val word = swept[first + piece]
                        val boxes =
                            bounds.map { range ->
                                Triple(
                                    layout.getLineForOffset(range.first),
                                    layout.getBoundingBox(range.first).left,
                                    layout.getBoundingBox(range.last).right,
                                )
                            }
                        word.held = held
                        word.letters =
                            boxes.mapIndexed { at, (line, left, right) ->
                                val segment = word.segments.firstOrNull { it.line == line }
                                val before = boxes.getOrNull(at - 1)
                                val after = boxes.getOrNull(at + 1)
                                Letter(
                                    line = line,
                                    left = left,
                                    right = right,
                                    index = index++,
                                    from = if (before == null || before.first != line) segment?.from ?: left else left,
                                    to = if (after == null || after.first != line) segment?.to ?: right else after.second,
                                )
                            }
                    }
                }
                first = last + 1
            }
        }
    }
}
