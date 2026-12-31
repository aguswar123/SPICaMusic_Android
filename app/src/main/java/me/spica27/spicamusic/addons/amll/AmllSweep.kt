// SPDX-License-Identifier: AGPL-3.0-only
// Ported to Kotlin from applemusic-like-lyrics (AMLL), https://github.com/amll-dev/applemusic-like-lyrics
// Modified in 2026. License text: third_party/amll/LICENSE

package me.spica27.spicamusic.addons.amll

import android.graphics.BlurMaskFilter
import android.graphics.Paint
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.style.ResolvedTextDirection
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import java.text.BreakIterator

private const val TILT_DEGREES = 0.02f
// Room around the text for letters that reach outside their box.
private const val MARGIN = 48

/** A word or letter drawn on its own, so no neighbour's edge can cut it. */
private class Piece(
    val text: TextLayoutResult,
    /** Where it sits in the line. */
    val x: Float,
    val y: Float,
    /** The word it moves with, or -1 for text that has none. */
    val word: Int,
    /** Its letter within a held word, or -1. */
    val letter: Int,
) {
    // Room around the piece for tails, accents and italic overhang.
    val margin = text.size.height / 2
}

/**
 * Pieces rendered once as pictures. Moving pixels of a picture is smooth at any position,
 * while Android may round moving text to whole pixels.
 */
internal class AmllPicture {
    private val images = HashMap<Any, ImageBitmap>()
    private val glows = HashMap<Any, Pair<ImageBitmap, Offset>>()
    private var source: Any? = null
    private var tint = Color.Unspecified

    fun of(
        scope: DrawScope,
        owner: Any,
        text: TextLayoutResult,
        margin: Int,
        color: Color,
    ): ImageBitmap {
        if (source !== owner || tint != color) {
            images.clear()
            glows.clear()
            source = owner
            tint = color
        }
        return images.getOrPut(text) {
            val created = ImageBitmap(text.size.width + margin * 2, text.size.height + margin * 2)
            val size = Size(created.width.toFloat(), created.height.toFloat())
            CanvasDrawScope().draw(scope, scope.layoutDirection, Canvas(created), size) {
                drawText(text, color = color, topLeft = Offset(margin.toFloat(), margin.toFloat()))
            }
            created
        }
    }

    /**
     * The piece's shape, blurred, and where it starts relative to the piece's own picture. It is made
     * once; only its opacity changes per frame.
     */
    fun glow(
        image: ImageBitmap,
        key: Any,
        radius: Float,
    ): Pair<ImageBitmap, Offset> =
        glows.getOrPut(key) {
            // 0.87 turns a CSS blur length into Android's blur radius.
            val paint = Paint().apply { maskFilter = BlurMaskFilter((radius * 0.87f).coerceAtLeast(0.5f), BlurMaskFilter.Blur.NORMAL) }
            val shift = IntArray(2)
            val alpha = image.asAndroidBitmap().extractAlpha(paint, shift)
            alpha.asImageBitmap() to Offset(shift[0].toFloat(), shift[1].toFloat())
        }

    /** Frees the memory once the line no longer floats. */
    fun clear() {
        images.clear()
        glows.clear()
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
    val at: Int,
    val from: Float,
    val to: Float,
)

/** Where everything is at one moment: the height of each word, and the letters of held words. */
internal class AmllMotion(
    val lifts: FloatArray,
    val poses: Array<List<AmllHeld.Pose>?>,
)

/** The ruby of one word: where its row starts, how wide it is, and its parts with their widths. */
private class Band(
    val line: Int,
    val x: Float,
    val parts: List<Pair<AmllRuby, Float>>,
) {
    val width = parts.fold(0f) { sum, part -> sum + part.second }
}

private class SweptWord(
    val roman: String?,
    val at: Int,
    val start: Long,
    val end: Long,
    val segments: List<Segment>,
) {
    val width = segments.sumOf { (it.right - it.left).toDouble() }.toFloat().coerceAtLeast(0f)

    // Set for the syllables of held words.
    var held: AmllHeld? = null
    var letters: List<Letter> = emptyList()

    /** Text offset just after the word. */
    var textEnd = 0

    /** Reads right to left. */
    var rtl = false

    /** The word whose movement this one shares: itself, unless its letters are joined to the one before. */
    var leader = 0
    var ruby: List<AmllRuby> = emptyList()
}

/**
 * AMLL's word highlight: one soft edge travels through the words of a line in time with them.
 * It is drawn as a mask over the finished text, so wrapping and letter spacing stay as they are.
 */
internal class AmllSweep private constructor(
    private val layout: TextLayoutResult,
    private val words: List<SweptWord>,
    /** Style of the word romanizations, or null when they are not shown. */
    private val roman: TextStyle?,
    private val romanTop: Boolean,
    /** 0 is the word's left edge, 0.5 its middle, 1 its right edge. */
    private val romanAlign: Float,
    /** Style of the ruby, or null when it is not shown. */
    private val ruby: TextStyle?,
) {
    private fun heightOf(style: TextStyle?): Float =
        if (style == null) 0f else with(layout.layoutInput.density) { style.lineHeight.toPx() }

    private val romanHeight = heightOf(roman)
    private val rubyHeight = heightOf(ruby)

    /** Room above the letters of every line, as TextStyle.withRoom lays it out. */
    private val headroom: Float =
        run {
            val above = rubyHeight + if (romanTop) romanHeight else 0f
            val below = if (romanTop) 0f else romanHeight
            if (above > 0f && below > 0f) maxOf(above, below) else above
        }

    private fun rubyTop(line: Int): Float = layout.getLineTop(line) + headroom - rubyHeight

    /** The width a word has on a line, the room for its ruby or romanization included. */
    private fun room(
        word: SweptWord,
        line: Int,
        end: Int = word.textEnd,
    ): Pair<Float, Float> {
        val text = layout.layoutInput.text.text
        var first = word.at
        while (first > layout.getLineStart(line) && text[first - 1].isRomanPad()) first--
        var after = minOf(end, layout.getLineEnd(line, visibleEnd = true))
        while (after < text.length && text[after].isRomanPad()) after++
        // Right-to-left letters are not in left to right order, so look at all of them.
        val boxes = (first until maxOf(first + 1, after)).map { layout.getBoundingBox(it) }
        return boxes.minOf { it.left } to boxes.maxOf { it.right }
    }

    // The first and last lines also reach past the text, for accents and tails.
    private fun top(line: Int): Float = layout.getLineTop(line) - if (line == 0) MARGIN else 0

    private fun bottom(line: Int): Float = layout.getLineBottom(line) + if (line == layout.lineCount - 1) MARGIN else 0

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
                val end = if (word.rtl) segment.right - here else segment.left + here
                val top = top(segment.line) - rise
                val bottom = bottom(segment.line) - rise

                fun fill(
                    edgeAt: Float,
                    from: Float,
                    to: Float,
                ) {
                    if (to <= from) return
                    val brush =
                        if (word.rtl) {
                            Brush.horizontalGradient(listOf(dim, bright), startX = edgeAt, endX = edgeAt + fade)
                        } else {
                            Brush.horizontalGradient(listOf(bright, dim), startX = edgeAt - fade, endX = edgeAt)
                        }
                    drawRect(
                        brush = brush,
                        topLeft = Offset(segment.from, from),
                        size = Size((segment.to - segment.from).coerceAtLeast(0f), to - from),
                        blendMode = BlendMode.DstIn,
                    )
                }

                val band = bands[wordIndex]?.takeIf { it.line == segment.line }
                if (band == null) {
                    fill(end, top, bottom)
                } else {
                    // The ruby row is swept by the ruby's own times.
                    val rowTop = rubyTop(segment.line) - rise
                    val rowBottom = rowTop + rubyHeight
                    fill(end, top, rowTop)
                    fill(end, rowBottom, bottom)
                    var sung = 0f
                    band.parts.forEach { (part, width) ->
                        val from = if (part.end > part.start) part.start else word.start
                        val until = if (part.end > part.start) part.end else word.end
                        val progress = (time - from).toFloat() / (until - from).coerceAtLeast(1L)
                        sung += width * progress.coerceIn(0f, 1f)
                    }
                    val share = if (band.width > 0f) sung / band.width else 1f
                    fill(band.x + (band.width + fade) * share, rowTop, rowBottom)
                }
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
        for (i in words.indices) lifts[i] = lifts[words[i].leader]
        return AmllMotion(lifts, poses)
    }

    // Built on first use: the whole line cut into the parts that can move on their own.
    private val pieces: List<Piece> by lazy {
        val input = layout.layoutInput
        val measurer = TextMeasurer(input.fontFamilyResolver, input.density, input.layoutDirection)
        val style = input.style.copy(textAlign = TextAlign.Unspecified)
        val text = input.text.text
        // Pieces keep the spacing the line was laid out with.
        (0 until layout.lineCount).flatMap { line ->
            val lineStart = layout.getLineStart(line)
            val lineEnd = layout.getLineEnd(line, visibleEnd = true)
            // (text offset, word, letter) of everything that starts on this line.
            val starts = mutableListOf<Triple<Int, Int, Int>>()
            words.forEachIndexed { index, word ->
                if (word.held != null) {
                    word.letters.forEachIndexed { letter, it ->
                        if (it.line == line) starts.add(Triple(it.at, index, letter))
                    }
                } else if (word.leader == index && word.segments.any { it.line == line }) {
                    starts.add(Triple(maxOf(word.at, lineStart), index, -1))
                }
            }
            if (starts.isEmpty()) starts.add(Triple(lineStart, -1, -1))
            starts.mapIndexedNotNull { at, (offset, word, letter) ->
                // Each piece runs up to the next one, so punctuation in between is kept.
                var from = if (at == 0) lineStart else offset
                // The room left for a romanization is not part of any piece.
                while (from < lineEnd && text[from].isRomanPad()) from++
                val to = starts.getOrNull(at + 1)?.first ?: lineEnd
                val part = if (to > from) text.substring(from, to).trimEnd() else ""
                if (part.isEmpty()) {
                    null
                } else {
                    val styled = input.text.subSequence(from, from + part.length)
                    val rightToLeft = words.getOrNull(word)?.rtl == true
                    val direction = if (rightToLeft) TextDirection.Rtl else TextDirection.Ltr
                    val measured =
                        measurer.measure(styled, style.copy(textDirection = direction), softWrap = false, maxLines = 1)
                    Piece(
                        text = measured,
                        x =
                            if (text.hasRightToLeft()) {
                                (from until from + part.length).minOf { layout.getBoundingBox(it).left }
                            } else {
                                layout.getBoundingBox(from).left
                            },
                        y = layout.getLineBaseline(line) - measured.firstBaseline,
                        word = word,
                        letter = letter,
                    )
                }
            }
        }
    }

    // The small romanization under each word, moving with it.
    private val romanPieces: List<Piece> by lazy {
        val style = roman ?: return@lazy emptyList()
        val input = layout.layoutInput
        val measurer = TextMeasurer(input.fontFamilyResolver, input.density, input.layoutDirection)
        words.mapIndexedNotNull { index, word ->
            // One romanization for all syllables drawn together.
            if (word.leader != index) return@mapIndexedNotNull null
            val syllables = words.filter { it.leader == index }
            val under = syllables.mapNotNull { it.roman }.joinToString("").ifEmpty { return@mapIndexedNotNull null }
            val line = word.segments.firstOrNull()?.line ?: return@mapIndexedNotNull null
            val measured = measurer.measure(under, style, softWrap = false, maxLines = 1)
            val (left, right) = room(word, line, syllables.maxOf { it.textEnd })
            Piece(
                text = measured,
                x = (left + (right - left - measured.size.width) * romanAlign).coerceAtLeast(0f),
                y = if (romanTop) rubyTop(line) - romanHeight else layout.getLineBottom(line) - measured.size.height,
                word = index,
                letter = -1,
            )
        }
    }

    // Where each word's ruby sits: centred over the word.
    private val bands: Map<Int, Band> by lazy {
        val style = ruby ?: return@lazy emptyMap()
        val input = layout.layoutInput
        val measurer = TextMeasurer(input.fontFamilyResolver, input.density, input.layoutDirection)
        buildMap {
            words.forEachIndexed { index, word ->
                val line = word.segments.firstOrNull()?.line
                if (word.ruby.isNotEmpty() && line != null) {
                    val parts =
                        word.ruby.map {
                            it to measurer.measure(it.text, style, softWrap = false, maxLines = 1).size.width.toFloat()
                        }
                    val (left, right) = room(word, line)
                    val width = parts.fold(0f) { sum, part -> sum + part.second }
                    put(index, Band(line, (left + (right - left - width) / 2f).coerceAtLeast(0f), parts))
                }
            }
        }
    }

    private val rubyPieces: List<Piece> by lazy {
        val style = ruby ?: return@lazy emptyList()
        val input = layout.layoutInput
        val measurer = TextMeasurer(input.fontFamilyResolver, input.density, input.layoutDirection)
        bands.flatMap { (index, band) ->
            var x = band.x
            band.parts.map { (part, width) ->
                val measured = measurer.measure(part.text, style, softWrap = false, maxLines = 1)
                Piece(text = measured, x = x, y = rubyTop(band.line), word = index, letter = -1).also { x += width }
            }
        }
    }

    /** Romanizations and ruby where they rest, for when nothing is moving. */
    fun DrawScope.restingExtras(color: Color) {
        (romanPieces + rubyPieces).forEach { drawText(it.text, color = color, topLeft = Offset(it.x, it.y)) }
    }

    /** Draws the line piece by piece, each moved on its own. With no [picture], as live text. */
    fun DrawScope.floating(
        motion: AmllMotion,
        em: Float,
        picture: AmllPicture,
        smooth: Boolean,
        color: Color,
        /** Multiplies AMLL's glow of held letters; 0 turns it off. */
        glow: Float,
        glowSize: Float,
    ) {
        (pieces + romanPieces + rubyPieces).forEach { piece ->
            val poses = if (piece.word >= 0) motion.poses[piece.word] else null
            val pose = if (piece.letter >= 0) poses?.getOrNull(piece.letter) else null
            val lift =
                when {
                    pose != null -> pose.y * em
                    // Under a held word: stays level with its last letter.
                    poses != null -> (poses.lastOrNull()?.y ?: 0f) * em
                    piece.word >= 0 -> motion.lifts[piece.word]
                    else -> 0f
                }
            withTransform({
                translate(left = (pose?.x ?: 0f) * em, top = -lift)
                if (pose != null) {
                    val centre = Offset(piece.x + piece.text.size.width / 2f, piece.y + piece.text.size.height / 2f)
                    scale(pose.scale, pose.scale, centre)
                }
                // Too small to see. It keeps Android from rounding the position.
                rotate(TILT_DEGREES, Offset.Zero)
            }) {
                val corner = Offset(piece.x - piece.margin, piece.y - piece.margin)
                val shine = ((pose?.glow ?: 0f) * glow).coerceIn(0f, 1f)
                val held = words.getOrNull(piece.word)?.held
                var image: ImageBitmap? = null
                // The glow goes behind its letter.
                if (held != null && shine > 0.005f) {
                    image = picture.of(this, this@AmllSweep, piece.text, piece.margin, color)
                    val radius = held.glowRadius * em * glowSize
                    val (halo, shift) = picture.glow(image, piece to radius, radius)
                    drawImage(halo, topLeft = corner + shift, alpha = shine, colorFilter = ColorFilter.tint(color))
                }
                if (smooth) {
                    image = image ?: picture.of(this, this@AmllSweep, piece.text, piece.margin, color)
                    drawImage(image, topLeft = corner)
                } else {
                    drawText(piece.text, color = color, topLeft = Offset(piece.x, piece.y))
                }
            }
        }
    }

    /**
     * The app's own glow, drawn as LyricUI draws it: one swell for the whole held word, syllables
     * included, with a shadow whose size and opacity rise and fall together.
     */
    fun DrawScope.appGlow(
        motion: AmllMotion,
        time: Long,
        sinceEndMs: Float,
        em: Float,
        color: Color,
        strength: Float,
        size: Float,
    ) {
        val ending = (1f - sinceEndMs / 250f).coerceIn(0f, 1f)
        pieces.forEach { piece ->
            val word = words.getOrNull(piece.word) ?: return@forEach
            val held = word.held ?: return@forEach
            val part = ((time - held.start).toFloat() / held.duration.coerceAtLeast(1L)).coerceIn(0f, 1f)
            val swell = 4f * part * (1f - part) * ending
            if (swell <= 0f) return@forEach
            // 0.3 and 16 px are the app's WORD_GLOW_ALPHA and WORD_GLOW_BLUR_RADIUS.
            val glow = color.copy(alpha = (0.3f * strength * swell).coerceIn(0f, 1f))
            val shadow = Shadow(color = glow, blurRadius = (16f * size * swell).coerceAtLeast(0.1f))
            val pose = motion.poses[piece.word]?.getOrNull(piece.letter)
            val lift = if (pose != null) pose.y * em else motion.lifts[piece.word]
            withTransform({
                translate(left = (pose?.x ?: 0f) * em, top = -lift)
                if (pose != null) {
                    val centre = Offset(piece.x + piece.text.size.width / 2f, piece.y + piece.text.size.height / 2f)
                    scale(pose.scale, pose.scale, centre)
                }
                rotate(TILT_DEGREES, Offset.Zero)
            }) {
                drawText(piece.text, color = glow, topLeft = Offset(piece.x, piece.y), shadow = shadow)
            }
        }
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
            roman: TextStyle?,
            romanTop: Boolean,
            romanAlign: Float,
            ruby: TextStyle?,
        ): AmllSweep? {
            val text = layout.layoutInput.text.text
            if (text.isEmpty()) return null
            val rightToLeft = text.hasRightToLeft()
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
                            if (rightToLeft) {
                                // Letters are not in left to right order, so look at all of them.
                                val boxes = (first until after).map { layout.getBoundingBox(it) }
                                Segment(line, boxes.minOf { it.left }, boxes.maxOf { it.right })
                            } else {
                                Segment(line, layout.getBoundingBox(first).left, layout.getBoundingBox(after - 1).right)
                            }
                        }
                    }
                val added = SweptWord(word.roman, at, word.start, word.end, segments)
                added.textEnd = cursor
                added.ruby = word.ruby
                added.rtl = rightToLeft && layout.getBidiRunDirection(at) == ResolvedTextDirection.Rtl
                // Syllables of one Arabic or Hebrew word must be drawn together to stay joined.
                val joined = rightToLeft && at > 0 && !text[at - 1].isWhitespace() && swept.isNotEmpty()
                added.leader = if (joined) swept.last().leader else swept.size
                swept.add(added)
            }
            if (swept.isEmpty()) return null
            swept.flatMap { it.segments }.groupBy { it.line }.values.forEach { unordered ->
                // Strips are laid out as seen, which differs from reading order in right-to-left text.
                val row = unordered.sortedBy { it.left }
                row.forEachIndexed { index, segment ->
                    // Outer pieces reach past the text, so edge letters can grow without being cut.
                    segment.from = if (index == 0) -MARGIN.toFloat() else segment.left
                    segment.to = row.getOrNull(index + 1)?.left ?: (layout.size.width + MARGIN).toFloat()
                }
            }
            if (!rightToLeft) markHeld(layout, words.filter { it.text.isNotBlank() }, swept, heldMs, heldLetters, finishBy)
            return AmllSweep(layout, swept, roman, romanTop, romanAlign, ruby)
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
                                    at = bounds[at].first,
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
