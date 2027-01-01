// SPDX-License-Identifier: AGPL-3.0-only
// Ported to Kotlin from applemusic-like-lyrics (AMLL), https://github.com/amll-dev/applemusic-like-lyrics
// Modified in 2026. License text: third_party/amll/LICENSE

package me.spica27.spicamusic.addons.amll

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextGeometricTransform
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.isSpecified
import androidx.compose.ui.unit.sp

/** Whether this line can show a romanization under each word. Right-to-left text keeps the line below. */
internal fun AmllLine.hasWordRoman(): Boolean = timed && words.any { it.roman != null }

internal fun AmllLine.hasRuby(): Boolean = timed && words.any { it.ruby.isNotEmpty() } && !hasRightToLeft()

private fun AmllLine.hasRightToLeft(): Boolean = text.hasRightToLeft()

/** Hebrew, Arabic and related scripts. */
internal fun String.hasRightToLeft(): Boolean = any { it.code in 0x0590..0x08FF || it.code in 0xFB1D..0xFDFF || it.code in 0xFE70..0xFEFC }

/** The size of the word romanizations relative to the line. AMLL uses half. */
internal fun romanStyle(
    main: TextStyle,
    scale: Float,
): TextStyle {
    val size = if (main.fontSize.isSpecified) main.fontSize * scale else 14.sp
    return main.copy(fontSize = size, lineHeight = size * 1.2f, lineHeightStyle = null)
}

/**
 * Adds [above] and [below] (in sp) to every line of text. Android can only centre the letters or push
 * them to one end, so when both sides need room, each gets the larger of the two.
 */
internal fun TextStyle.withRoom(
    above: Float,
    below: Float,
): TextStyle {
    if (above <= 0f && below <= 0f) return this
    val own = if (lineHeight.isSpecified) lineHeight else fontSize * 1.3f
    val extra = if (above > 0f && below > 0f) 2f * maxOf(above, below) else above + below
    val alignment =
        when {
            above > 0f && below > 0f -> LineHeightStyle.Alignment.Center
            above > 0f -> LineHeightStyle.Alignment.Bottom
            else -> LineHeightStyle.Alignment.Top
        }
    return copy(
        lineHeight = (own.value + extra).sp,
        lineHeightStyle = LineHeightStyle(alignment, LineHeightStyle.Trim.None),
    )
}

/** Room for a romanization wider than its word: a stretched no-break space on each side. */
private const val PAD = '\u00A0'

/** Lets a line of Japanese or Chinese still wrap between two padded words. */
private const val BREAK = '\u200B'

internal fun Char.isRomanPad(): Boolean = this == PAD

/**
 * AMLL makes each word's box as wide as the wider of the word and its romanization, with the word
 * centred in it. Here spaces of exactly the missing width do that. The letters themselves are not
 * touched, so a word drawn on its own looks just as it does in the line.
 */
internal fun romanSpacedText(
    line: AmllLine,
    main: TextStyle,
    roman: TextStyle?,
    ruby: TextStyle?,
    measurer: TextMeasurer,
    density: Density,
): AnnotatedString =
    buildAnnotatedString {
        fun width(
            text: String,
            style: TextStyle,
        ): Float = measurer.measure(text, style, softWrap = false, maxLines = 1).size.width.toFloat()

        val space = (width("x${PAD}x", main) - width("xx", main)).coerceAtLeast(1f)
        // AMLL also leaves 0.3 of the small size after each romanization.
        val gap = if (roman == null) 0f else with(density) { roman.fontSize.toPx() } * 0.3f
        var done = 0
        var cursor = 0
        // Arabic and Hebrew syllables written together share one box, or their letters would come apart.
        val words = if (line.text.hasRightToLeft()) line.words.joinSyllables() else line.words
        for (word in words) {
            val bare = word.text.trim()
            if (bare.isEmpty()) continue
            val at = line.text.indexOf(bare, cursor)
            if (at < 0) continue
            cursor = at + bare.length
            val under = word.roman?.takeIf { roman != null }
            val over = word.ruby.takeIf { ruby != null }.orEmpty()
            if (under == null && over.isEmpty()) continue
            val underWidth = if (under != null && roman != null) width(under, roman) + gap else 0f
            val overWidth = if (ruby != null) over.fold(0f) { sum, part -> sum + width(part.text, ruby) } else 0f
            val missing = maxOf(underWidth, overWidth) - width(bare, main)
            if (missing <= 0f) continue

            fun pad() {
                val stretch = TextGeometricTransform(scaleX = missing / 2f / space)
                withStyle(SpanStyle(textGeometricTransform = stretch)) { append(PAD) }
            }
            append(line.text.substring(done, at))
            pad()
            append(bare)
            pad()
            done = cursor
            if (bare.isCjk() && cursor < line.text.length && !line.text[cursor].isWhitespace()) append(BREAK)
        }
        append(line.text.substring(done))
    }

internal fun List<AmllWord>.joinSyllables(): List<AmllWord> {
    val joined = mutableListOf<AmllWord>()
    for (word in this) {
        val before = joined.lastOrNull()
        if (before != null && before.text.lastOrNull()?.isWhitespace() == false && word.text.firstOrNull()?.isWhitespace() == false) {
            val roman = listOfNotNull(before.roman, word.roman).joinToString("").ifEmpty { null }
            joined[joined.lastIndex] = before.copy(text = before.text + word.text, roman = roman, end = word.end)
        } else {
            joined.add(word)
        }
    }
    return joined
}
