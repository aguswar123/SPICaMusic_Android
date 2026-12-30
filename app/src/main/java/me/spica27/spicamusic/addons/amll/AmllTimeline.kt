// SPDX-License-Identifier: AGPL-3.0-only
// Ported to Kotlin from applemusic-like-lyrics (AMLL), https://github.com/amll-dev/applemusic-like-lyrics
// Modified in 2026. License text: third_party/amll/LICENSE

package me.spica27.spicamusic.addons.amll

internal data class AmllFrame(
    val highlighted: Set<Int> = emptySet(),
    val scrollTo: Int = 0,
    /** Counts seeks, so the list knows when to follow again. */
    val jumps: Int = 0,
)

private const val MIN_INTERLUDE_GAP = 7000L

/** AMLL's highlight rules: a line stays lit until the next one starts, except in long gaps. */
internal class AmllTimeline(
    private val groups: List<AmllGroup>,
) {
    private val maxEnd = groups.maxOfOrNull { it.main.end } ?: 0L
    private val interludes: List<LongRange> = findInterludes()
    private val playing = mutableSetOf<Int>()
    private val highlighted = mutableSetOf<Int>()
    private var scrollTo = 0
    private var jumps = 0
    private var last: Long? = null

    fun update(time: Long): AmllFrame {
        val before = last
        val jumped = before == null || time < before - 300 || time > before + 1000
        last = time
        val idle = interludes.any { time in it } || time >= maxEnd
        if (jumped) {
            if (before != null) jumps++
            seek(time, idle)
        } else {
            play(time)
        }
        if (idle && (playing.isEmpty() || time >= maxEnd)) highlighted.clear()
        return AmllFrame(highlighted.toSet(), scrollTo, jumps)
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

    private fun findInterludes(): List<LongRange> {
        val found = mutableListOf<LongRange>()
        var end = 0L
        for (group in groups) {
            if (group.main.start - end >= MIN_INTERLUDE_GAP) found.add(end until group.main.start)
            end = maxOf(end, group.main.end)
        }
        return found
    }
}
