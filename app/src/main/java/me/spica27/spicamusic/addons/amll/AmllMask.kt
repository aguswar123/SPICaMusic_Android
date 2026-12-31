// SPDX-License-Identifier: AGPL-3.0-only
// Ported to Kotlin from applemusic-like-lyrics (AMLL), https://github.com/amll-dev/applemusic-like-lyrics
// Modified in 2026. License text: third_party/amll/LICENSE

package me.spica27.spicamusic.addons.amll

internal val AmllMaskChars = listOf('*', '\u2022', '_', '#')

/** AMLL's word masking: all of an explicit word, or all but its first and last letter. */
internal data class AmllMask(
    /** 0 is off, 1 masks everything, 2 keeps the first and last letter. */
    val mode: Int,
    val char: Char,
) {
    fun apply(text: String): String {
        if (mode == 0) return text
        val from = text.indexOfFirst { !it.isWhitespace() }
        val to = text.indexOfLast { !it.isWhitespace() }
        val keepEnds = mode == 2 && to - from + 1 > 2
        return text
            .mapIndexed { index, letter ->
                if (letter.isWhitespace() || (keepEnds && (index == from || index == to))) letter else char
            }.joinToString("")
    }
}

internal fun AmllSettings.mask(appObscures: Boolean): AmllMask =
    AmllMask(
        // The app's own switch still counts: it means a full mask.
        mode = maskMode.toInt().takeIf { it != 0 } ?: if (appObscures) 1 else 0,
        char = AmllMaskChars.getOrElse(maskChar.toInt()) { '*' },
    )
