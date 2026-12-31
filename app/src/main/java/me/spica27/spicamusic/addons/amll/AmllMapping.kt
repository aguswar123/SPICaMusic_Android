// SPDX-License-Identifier: AGPL-3.0-only
// Ported to Kotlin from applemusic-like-lyrics (AMLL), https://github.com/amll-dev/applemusic-like-lyrics
// Modified in 2026. License text: third_party/amll/LICENSE

package me.spica27.spicamusic.addons.amll

import me.spica27.spicamusic.common.entity.LyricItem
import me.spica27.spicamusic.common.entity.getSentenceContent
import me.spica27.spicamusic.common.entity.voiceAgents
import me.spica27.spicamusic.ui.widget.LyricsDisplayOptions
import me.spica27.spicamusic.ui.widget.LyricsVariantDisplayMode

/** Turns the app's parsed lyrics (sorted by time) into AMLL groups. */
internal fun toAmllGroups(
    lines: List<LyricItem>,
    options: LyricsDisplayOptions,
    settings: AmllSettings,
): List<AmllGroup> {
    val mask = settings.mask(options.obscureObscene)
    var lastPart: String? = null
    var lastSinger: String? = null
    val voices = lines.flatMap { it.voiceAgents() }.map { it.id }.distinct()
    val groups = mutableListOf<AmllGroup>()
    lines.forEachIndexed { index, item ->
        val voice = item.voiceAgents().firstOrNull()?.id?.let(voices::indexOf) ?: 0
        val alignEnd = voice % 2 == 1
        // Each label shows only where it changes.
        val part =
            when (item) {
                is LyricItem.NormalLyric -> item.songPart
                is LyricItem.WordsLyric -> item.songPart
            }?.takeIf { it.isNotBlank() }
        val agents = item.voiceAgents()
        val singer =
            agents
                .takeIf { it.size > 1 || it.any { agent -> !agent.name.isNullOrBlank() } }
                ?.map { it.label }
                ?.filter { it.isNotBlank() }
                ?.distinct()
                ?.joinToString(" / ")
                ?.takeIf { it.isNotBlank() }
        val label =
            listOfNotNull(
                part?.takeIf { (settings.songPartLabel || options.showSongPart) && it != lastPart },
                singer?.takeIf { (settings.singerLabel || options.showAgentLabel) && it != lastSinger },
            ).joinToString(" / ").ifEmpty { null }
        if (part != null) lastPart = part
        if (singer != null) lastSinger = singer
        when (item) {
            is LyricItem.NormalLyric -> {
                // A line without word times lasts until the next later line. Blank lines only end the one before.
                if (item.content.isBlank()) return@forEachIndexed
                var next = index + 1
                while (next < lines.size && lines[next].time <= item.time) next++
                val end = lines.getOrNull(next)?.time ?: (item.time + 8000)
                val translations =
                    item.translationVariants
                        .filterNot { it.isBackground }
                        .map { it.lang to it.content }
                        .ifEmpty { listOfNotNull(item.translation?.let { "unknown" to it }) }
                val line =
                    AmllLine(
                        words = listOf(AmllWord(item.content, item.time, end)),
                        text = item.content,
                        translations =
                            translations.pick(options.translationMode, options.preferredTranslationLanguage),
                        romanizations =
                            item.transliterations
                                .map { it.lang to it.content }
                                .ifEmpty { listOfNotNull(item.phonetic?.let { "unknown" to it }) }
                                .filterNot { sameWords(it.second, item.content) }
                                .pick(options.transliterationMode, options.preferredTransliterationLanguage),
                        start = item.time,
                        end = end,
                    )
                groups.add(AmllGroup(item.key, line, alignEnd = alignEnd, label = label))
            }

            is LyricItem.WordsLyric -> {
                val main =
                    amllLine(
                        words = item.words,
                        fullText = item.getSentenceContent(),
                        translations = item.translationVariants.ifEmpty { item.translation }.filterNot { it.isBackground },
                        transliterations = item.transliterations,
                        phonetic = item.phonetic,
                        start = item.startTime,
                        end = item.endTime,
                        options = options,
                        mask = mask,
                    )
                val backgrounds =
                    item.accompaniment.map { part ->
                        amllLine(
                            words = part.words,
                            fullText = part.content ?: part.words.joinToString("") { it.content },
                            translations = part.translationVariants.ifEmpty { part.translation },
                            transliterations = part.transliterations,
                            phonetic = part.phonetic,
                            start = part.startTime,
                            end = part.endTime,
                            options = options,
                        mask = mask,
                        )
                    }
                val first = backgrounds.firstOrNull()
                // Compared here, on the word times, before timing clean-up makes both start together.
                val bgFirst =
                    first != null &&
                        (first.words.firstOrNull()?.start ?: first.start) < (main.words.firstOrNull()?.start ?: main.start)
                groups.add(AmllGroup(item.key, main, first, alignEnd, bgFirst, label))
                // Like AMLL, only one background vocal per line. Further ones become normal lines.
                backgrounds.drop(1).forEachIndexed { extra, line ->
                    groups.add(AmllGroup("${item.key}_extra$extra", line, alignEnd = alignEnd))
                }
            }
        }
    }
    return groups
}

private fun amllLine(
    words: List<LyricItem.WordsLyric.WordWithTiming>,
    fullText: String,
    translations: List<LyricItem.WordsLyric.Translation>,
    transliterations: List<LyricItem.WordsLyric.Translation>,
    phonetic: String?,
    start: Long,
    end: Long,
    options: LyricsDisplayOptions,
    mask: AmllMask,
): AmllLine {
    var text = fullText
    if (mask.mode != 0) {
        var cursor = 0
        for (word in words) {
            val bare = word.content.trim()
            if (bare.isEmpty()) continue
            val at = text.indexOf(bare, cursor)
            if (at < 0) continue
            cursor = at + bare.length
            if (word.obscene) text = text.replaceRange(at, cursor, mask.apply(bare))
        }
    }
    return AmllLine(
        words =
            words.map { word ->
                val space = if (word.endsWithSpace && !word.content.endsWith(" ")) " " else ""
                val roman = word.phonetic?.trim()?.takeIf { it.isNotEmpty() }
                val hidden = mask.mode != 0 && word.obscene
                val ruby =
                    word.ruby
                        .filter { !hidden && it.text.isNotBlank() }
                        .map { AmllRuby(it.text.trim(), it.startTime, it.endTime) }
                AmllWord(
                    (if (hidden) mask.apply(word.content) else word.content) + space,
                    word.startTime,
                    word.endTime,
                    roman?.takeUnless { hidden || sameWords(it, word.content) },
                    ruby,
                )
            },
        text = text.trim(),
        timed = words.isNotEmpty(),
        translations =
            translations
                .map { it.lang to it.content }
                .pick(options.translationMode, options.preferredTranslationLanguage),
        romanizations =
            transliterations
                .map { it.lang to it.content }
                .ifEmpty { listOfNotNull(phonetic?.let { "unknown" to it }) }
                // Text already in Latin letters is often "romanized" as itself: don't show it twice.
                .filterNot { sameWords(it.second, fullText) }
                .pick(options.transliterationMode, options.preferredTransliterationLanguage),
        start = start,
        end = end,
    )
}

/** Language-tagged texts: preferred language first, then the first one or all of them. */
private fun List<Pair<String, String>>.pick(
    mode: LyricsVariantDisplayMode,
    preferred: String?,
): List<String> {
    val texts =
        sortedBy { if (preferred != null && it.first.equals(preferred, ignoreCase = true)) 0 else 1 }
            .map { it.second }
            .filter { it.isNotBlank() }
            .distinct()
    return if (mode == LyricsVariantDisplayMode.All) texts else texts.take(1)
}

/** Equal when only letters and numbers are compared, ignoring case. */
private fun sameWords(
    first: String,
    second: String,
): Boolean {
    fun bare(text: String) = text.filter { it.isLetterOrDigit() }.lowercase()
    return bare(first) == bare(second)
}
