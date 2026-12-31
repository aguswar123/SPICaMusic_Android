// SPDX-License-Identifier: AGPL-3.0-or-later
// The lyrics page follows Coda (NowPlayingView.swift), written in Compose.
package me.spica27.spicamusic.addons.player

import me.spica27.spicamusic.common.entity.LyricItem

internal fun LyricItem.hasTranslation(): Boolean =
    when (this) {
        is LyricItem.NormalLyric -> !translation.isNullOrBlank() || translationVariants.isNotEmpty()
        is LyricItem.WordsLyric -> translation.isNotEmpty() || translationVariants.isNotEmpty()
    }

internal fun LyricItem.hasRomanization(): Boolean =
    when (this) {
        is LyricItem.NormalLyric -> !phonetic.isNullOrBlank() || transliterations.isNotEmpty()
        is LyricItem.WordsLyric ->
            !phonetic.isNullOrBlank() || transliterations.isNotEmpty() || words.any { !it.phonetic.isNullOrBlank() }
    }

/** The lines without what is switched off, so every lyrics renderer leaves it out. */
internal fun List<LyricItem>.codaVariants(
    translated: Boolean,
    romanized: Boolean,
): List<LyricItem> =
    if (translated && romanized) {
        this
    } else {
        map { line ->
            when (line) {
                is LyricItem.NormalLyric ->
                    line.copy(
                        translation = line.translation.takeIf { translated },
                        translationVariants = if (translated) line.translationVariants else emptyList(),
                        phonetic = line.phonetic.takeIf { romanized },
                        transliterations = if (romanized) line.transliterations else emptyList(),
                    )
                is LyricItem.WordsLyric ->
                    line.copy(
                        words = if (romanized) line.words else line.words.map { it.copy(phonetic = null) },
                        translation = if (translated) line.translation else emptyList(),
                        translationVariants = if (translated) line.translationVariants else emptyList(),
                        phonetic = line.phonetic.takeIf { romanized },
                        transliterations = if (romanized) line.transliterations else emptyList(),
                        accompaniment =
                            line.accompaniment.map { part ->
                                part.copy(
                                    words = if (romanized) part.words else part.words.map { it.copy(phonetic = null) },
                                    translation = if (translated) part.translation else emptyList(),
                                    translationVariants = if (translated) part.translationVariants else emptyList(),
                                    phonetic = part.phonetic.takeIf { romanized },
                                    transliterations = if (romanized) part.transliterations else emptyList(),
                                )
                            },
                    )
            }
        }
    }
