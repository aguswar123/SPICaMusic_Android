// SPDX-License-Identifier: AGPL-3.0-only
// Ported to Kotlin from applemusic-like-lyrics (AMLL), https://github.com/amll-dev/applemusic-like-lyrics
// Modified in 2026. License text: third_party/amll/LICENSE

package me.spica27.spicamusic.addons.amll

internal data class AmllWord(
    val text: String,
    val start: Long,
    val end: Long,
    /** Romanization of just this word. */
    val roman: String? = null,
    /** Readings shown above the word, each with its own time. */
    val ruby: List<AmllRuby> = emptyList(),
)

internal data class AmllRuby(
    val text: String,
    val start: Long,
    val end: Long,
)

internal data class AmllLine(
    val words: List<AmllWord>,
    val text: String,
    /** The source has a time for every word. */
    val timed: Boolean = false,
    val translations: List<String> = emptyList(),
    val romanizations: List<String> = emptyList(),
    val start: Long,
    val end: Long,
)

/** One main line with its background vocal, if it has one. */
internal data class AmllGroup(
    val key: String,
    val main: AmllLine,
    val bg: AmllLine? = null,
    val alignEnd: Boolean = false,
    /** The background vocal starts before its main line, so it sits above. */
    val bgFirst: Boolean = false,
    /** Song part and singer, shown above the line. */
    val label: String? = null,
)

private val spaces = Regex("\\s+")

/** Same steps and numbers as AMLL's optimizeLyricLines. */
internal fun optimizeAmll(
    groups: List<AmllGroup>,
    options: AmllTimingOptions,
): List<AmllGroup> {
    val sorted =
        groups
            .map { group ->
                val main = group.main.cleaned(options)
                val bg = group.bg?.cleaned(options)
                if (bg == null || !options.syncBackground) {
                    group.copy(main = main, bg = bg)
                } else {
                    val words = (main.words + bg.words).filter { it.text.isNotBlank() }
                    val start = minOf(main.start, bg.start, words.minOfOrNull { it.start } ?: main.start)
                    val end = maxOf(main.end, bg.end, words.maxOfOrNull { it.end } ?: main.end)
                    group.copy(main = main.copy(start = start, end = end), bg = bg.copy(start = start, end = end))
                }
            }.sortedBy { it.main.start }
    val cut = if (options.cutOverlaps) cutSmallOverlaps(sorted, options.syncBackground) else sorted
    return if (options.advanceStart) advanceStarts(cut, options.syncBackground) else cut
}

/** Collapses repeated spaces and takes the line times from the word times. */
private fun AmllLine.cleaned(options: AmllTimingOptions): AmllLine {
    val clean = if (options.normalizeSpaces) words.map { it.copy(text = it.text.replace(spaces, " ")) } else words
    val first = clean.firstOrNull() ?: return this
    if (!options.resetLineTimes) return copy(words = clean)
    return if (clean.size == 1 && first.start == 0L && first.end == 0L && (start != 0L || end != 0L)) {
        copy(words = listOf(first.copy(start = start, end = end)))
    } else {
        copy(words = clean, start = first.start, end = clean.last().end)
    }
}

private fun AmllGroup.withTimes(
    start: Long = main.start,
    end: Long = main.end,
    syncBackground: Boolean,
): AmllGroup =
    copy(
        main = main.copy(start = start, end = end),
        bg = if (syncBackground) bg?.copy(start = start, end = end) else bg,
    )

/** Small overlaps are timing noise, big ones are two voices singing together. */
private fun cutSmallOverlaps(
    groups: List<AmllGroup>,
    syncBackground: Boolean,
): List<AmllGroup> {
    val result = groups.toMutableList()
    for (i in 0 until result.lastIndex) {
        for (j in i + 1 until result.size) {
            val next = result[j].main
            val overlap = result[i].main.end - next.start
            if (overlap <= 0) break
            val intended = overlap >= 500 || (overlap > 100 && overlap > (next.end - next.start) * 0.1)
            if (!intended) {
                result[i] = result[i].withTimes(end = next.start, syncBackground = syncBackground)
                break
            }
        }
    }
    return result
}

/** Lines light up a little early: up to 600 ms, less when they overlap the line before. */
private fun advanceStarts(
    groups: List<AmllGroup>,
    syncBackground: Boolean,
): List<AmllGroup> {
    var previousStart = 0L
    var previousEnd = 0L
    var clusterStart = 0L
    var clusterEnd = 0L
    var hasPrevious = false
    return groups.map { group ->
        val start = group.main.start
        val end = group.main.end
        var advance = 600L
        var limit = 0L
        if (hasPrevious) {
            if (start >= previousEnd) {
                limit = clusterEnd
            } else {
                val overlap = previousEnd - start
                advance = if (overlap < 400) (overlap * 0.7).toLong() else 400L
                limit = previousStart
            }
        }
        val newStart = minOf(start, maxOf(limit, start - advance))
        if (hasPrevious && start < clusterEnd && end > clusterStart) {
            clusterStart = minOf(clusterStart, start)
            clusterEnd = maxOf(clusterEnd, end)
        } else {
            clusterStart = start
            clusterEnd = end
        }
        previousStart = newStart
        previousEnd = end
        hasPrevious = true
        group.withTimes(start = newStart, syncBackground = syncBackground)
    }
}
