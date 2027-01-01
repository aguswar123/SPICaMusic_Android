// SPDX-License-Identifier: AGPL-3.0-only
// The word slide follows LineVariantTransition in accompanist-lyrics-ui (Apache-2.0),
// https://github.com/6xingyv/accompanist-lyrics-ui, rewritten for this renderer.

package me.spica27.spicamusic.addons.amll

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.style.ResolvedTextDirection
import androidx.compose.ui.text.style.TextDirection

/** One word of a laid out line, ready to be drawn on its own. */
private class MorphWord(
    val text: TextLayoutResult,
    val place: Offset,
    val line: Int,
)

/**
 * Slides every word from where it was to where it is after the line is laid out anew, and lets the
 * line's height follow. Words that move to another visual line fade in there instead.
 */
internal class AmllMorph {
    /** 0 is the old layout, 1 the new one. */
    var progress by mutableFloatStateOf(1f)

    /** Counts the changes, to start an animation for each. */
    var change by mutableIntStateOf(0)
        private set

    var fromHeight = 0
        private set

    private var from: List<MorphWord> = emptyList()
    private var to: List<MorphWord> = emptyList()
    private var current: List<MorphWord> = emptyList()
    private var shownText = ""
    private var source = ""

    val running: Boolean get() = progress < 1f

    /** Call with every new layout. Starts moving when the same words got new places. */
    fun onLayout(
        layout: TextLayoutResult,
        line: AmllLine,
        measurer: TextMeasurer,
        visible: Boolean,
    ) {
        val input = layout.layoutInput
        val text = input.text.text
        if (text == shownText && source == line.text) return
        val units = units(layout, line, measurer, input.style)
        val moved = source == line.text && shownText.isNotEmpty() && units.size == current.size
        if (moved && visible) {
            from = current
            to = units
            fromHeight = shownHeight
            progress = 0f
            change++
        } else {
            progress = 1f
        }
        current = units
        shownText = text
        source = line.text
        shownHeight = layout.size.height
    }

    private var shownHeight = 0

    private fun units(
        layout: TextLayoutResult,
        line: AmllLine,
        measurer: TextMeasurer,
        style: TextStyle,
    ): List<MorphWord> {
        val text = layout.layoutInput.text
        // The same words are found whether or not spaces were added for romanizations.
        val words = if (line.text.hasRightToLeft()) line.words.joinSyllables() else line.words
        val starts = mutableListOf<Int>()
        var cursor = 0
        for (word in words) {
            val bare = word.text.trim()
            if (bare.isEmpty()) continue
            val at = text.text.indexOf(bare, cursor)
            if (at < 0) continue
            starts.add(if (starts.isEmpty()) 0 else at)
            cursor = at + bare.length
        }
        if (starts.isEmpty()) starts.add(0)
        return starts.mapIndexed { index, start ->
            var begin = start
            val end = starts.getOrNull(index + 1) ?: text.length
            while (begin < end - 1 && text[begin].isRomanPad()) begin++
            val part = text.text.substring(begin, end).trimEnd().ifEmpty { " " }
            val rightToLeft = layout.getBidiRunDirection(begin) == ResolvedTextDirection.Rtl
            val measured =
                measurer.measure(
                    text.subSequence(begin, begin + part.length),
                    style.copy(textDirection = if (rightToLeft) TextDirection.Rtl else TextDirection.Ltr),
                    softWrap = false,
                    maxLines = 1,
                )
            val row = layout.getLineForOffset(begin)
            val left = (begin until begin + part.length).minOf { layout.getBoundingBox(it).left }
            MorphWord(measured, Offset(left, layout.getLineBaseline(row) - measured.firstBaseline), row)
        }
    }

    /** Draws the words on their way. */
    fun DrawScope.draw(color: Color) {
        val part = progress
        to.forEachIndexed { index, word ->
            val old = from.getOrNull(index) ?: return@forEachIndexed
            if (old.line == word.line) {
                drawText(word.text, color = color, topLeft = old.place + (word.place - old.place) * part)
            } else {
                drawText(word.text, color = color, topLeft = word.place, alpha = part)
            }
        }
    }
}
