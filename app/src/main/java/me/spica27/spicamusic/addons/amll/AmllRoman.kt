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
    roman: TextStyle,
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
        val gap = with(density) { roman.fontSize.toPx() } * 0.3f
        var done = 0
        var cursor = 0
        for (word in line.words) {
            val bare = word.text.trim()
            if (bare.isEmpty()) continue
            val at = line.text.indexOf(bare, cursor)
            if (at < 0) continue
            cursor = at + bare.length
            val under = word.roman ?: continue
            val missing = width(under, roman) + gap - width(bare, main)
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
