// SPDX-License-Identifier: AGPL-3.0-only
// Ported to Kotlin from applemusic-like-lyrics (AMLL), https://github.com/amll-dev/applemusic-like-lyrics
// Modified in 2026. License text: third_party/amll/LICENSE

package me.spica27.spicamusic.addons.amll

internal data class AmllFrame(
    val highlighted: Set<Int> = emptySet(),
    val scrollTo: Int = 0,
    /** Counts seeks, so the list knows when to follow again. */
    val jumps: Int = 0,
    /** Set during a long gap: the line that comes after it. */
    val interludeNext: Int? = null,
    /** The gap itself, from the end of the last line to the start of the next. */
    val interlude: LongRange? = null,
    val ended: Boolean = false,
    /** Start time of every line, for the spring speed. */
    val starts: List<Long> = emptyList(),
) {
    private val latest = highlighted.maxOrNull() ?: scrollTo

    /** Lit, or between the scroll target and the newest lit line. */
    fun isActive(index: Int): Boolean = index in highlighted || (index >= scrollTo && index < latest)
}

/** AMLL's highlight rules: a line stays lit until the next one starts, except in long gaps. */
internal class AmllTimeline(
    private val groups: List<AmllGroup>,
    /** AMLL uses 7 seconds. */
    private val minGap: Long = 7000L,
) {
    private val maxEnd = groups.maxOfOrNull { it.main.end } ?: 0L
    private val interludes: List<Pair<LongRange, Int>> = findInterludes()
    private val starts = groups.map { it.main.start }
    private val playing = mutableSetOf<Int>()
    private val highlighted = mutableSetOf<Int>()
    private var scrollTo = 0
    private var jumps = 0
    private var last: Long? = null

    fun update(time: Long): AmllFrame {
        val before = last
        val jumped = before == null || time < before - 300 || time > before + 1000
        last = time
        val interlude = interludes.firstOrNull { time in it.first }
        val ended = groups.isNotEmpty() && time >= maxEnd
        val idle = interlude != null || ended
        if (jumped) {
            if (before != null) jumps++
            seek(time, idle)
        } else {
            play(time)
        }
        if (idle && (playing.isEmpty() || time >= maxEnd)) highlighted.clear()
        return AmllFrame(highlighted.toSet(), scrollTo, jumps, interlude?.second, interlude?.first, ended, starts)
    }

    private fun play(time: Long) {
        playing.removeAll { time < groups[it].main.start || time >= groups[it].main.end }
        var added = false
        for (i in groups.indices) {
            val line = groups[i].main
            if (line.start > time) break
            if (time < line.end && playing.add(i)) {
                highlighted.add(i)
                added = true
            }
        }
        if (added) {
            highlighted.retainAll(playing)
            scrollTo = highlighted.minOrNull() ?: scrollTo
        }
    }

    private fun seek(
        time: Long,
        idle: Boolean,
    ) {
        playing.clear()
        highlighted.clear()
        val anchor = groups.indexOfLast { it.main.start <= time && it.main.end > it.main.start }
        if (anchor < 0) {
            scrollTo = 0
            return
        }
        val anchorStart = groups[anchor].main.start
        var first = anchor
        for (i in anchor downTo 0) {
            val line = groups[i].main
            if (line.end <= anchorStart) continue
            if (time >= line.start && time < line.end) playing.add(i)
            highlighted.add(i)
            first = i
        }
        if (idle && playing.isEmpty()) highlighted.clear()
        scrollTo = first
    }

    private fun findInterludes(): List<Pair<LongRange, Int>> {
        val found = mutableListOf<Pair<LongRange, Int>>()
        var end = 0L
        for ((index, group) in groups.withIndex()) {
            if (group.main.start - end >= minGap) found.add((end until group.main.start) to index)
            end = maxOf(end, group.main.end)
        }
        return found
    }
}
