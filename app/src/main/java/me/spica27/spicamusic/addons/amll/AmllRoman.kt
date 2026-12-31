// SPDX-License-Identifier: AGPL-3.0-only
// Ported to Kotlin from applemusic-like-lyrics (AMLL), https://github.com/amll-dev/applemusic-like-lyrics
// Modified in 2026. License text: third_party/amll/LICENSE

package me.spica27.spicamusic.addons.amll

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.isSpecified
import androidx.compose.ui.unit.sp
import java.text.BreakIterator

/** Whether this line can show a romanization under each word. Right-to-left text keeps the line below. */
internal fun AmllLine.hasWordRoman(): Boolean =
    timed && words.any { it.roman != null } && text.none { it.code in 0x0590..0x08FF || it.code in 0xFB1D..0xFEFC }

/** The size of the word romanizations relative to the line. AMLL uses half. */
internal fun romanStyle(
    main: TextStyle,
    scale: Float,
): TextStyle {
    val size = if (main.fontSize.isSpecified) main.fontSize * scale else 14.sp
    return main.copy(fontSize = size, lineHeight = size * 1.2f, lineHeightStyle = null)
}

/** Adds room over or under every line of text for the romanizations. */
internal fun TextStyle.withRomanRoom(
    roman: TextStyle,
    top: Boolean,
): TextStyle {
    val own = if (lineHeight.isSpecified) lineHeight else fontSize * 1.3f
    return copy(
        lineHeight = (own.value + roman.lineHeight.value).sp,
        // All the added height goes to one side: letters at the bottom leaves room above, and the reverse.
        lineHeightStyle =
            LineHeightStyle(
                if (top) LineHeightStyle.Alignment.Bottom else LineHeightStyle.Alignment.Top,
                LineHeightStyle.Trim.None,
            ),
    )
}

/**
 * AMLL makes each word's box as wide as the wider of the word and its romanization. Here the
 * narrower word gets a little more space between its letters, so wrapping still works as usual.
 */
internal fun romanSpacedText(
    line: AmllLine,
    main: TextStyle,
    roman: TextStyle,
    measurer: TextMeasurer,
    density: Density,
): AnnotatedString =
    buildAnnotatedString {
        append(line.text)
        val graphemes = BreakIterator.getCharacterInstance()
        var cursor = 0
        for (word in line.words) {
            val bare = word.text.trim()
            if (bare.isEmpty()) continue
            val at = line.text.indexOf(bare, cursor)
            if (at < 0) continue
            cursor = at + bare.length
            val under = word.roman ?: continue
            val romanWidth = measurer.measure(under, roman, softWrap = false, maxLines = 1).size.width
            val wordWidth = measurer.measure(bare, main, softWrap = false, maxLines = 1).size.width
            // AMLL also leaves 0.3 of the small size after each romanization.
            val missing = romanWidth + with(density) { roman.fontSize.toPx() } * 0.3f - wordWidth
            if (missing <= 0f) continue
            graphemes.setText(bare)
            var letters = 0
            while (graphemes.next() != BreakIterator.DONE) letters++
            val extra = with(density) { (missing / maxOf(1, letters)).toSp() }
            val base = if (main.letterSpacing.isSpecified && main.letterSpacing.isSp) main.letterSpacing.value else 0f
            addStyle(SpanStyle(letterSpacing = (base + extra.value).sp), at, cursor)
        }
    }
