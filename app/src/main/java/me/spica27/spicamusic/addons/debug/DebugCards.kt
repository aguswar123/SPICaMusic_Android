package me.spica27.spicamusic.addons.debug

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

/** How many grid cards are built right now, by the way their blur is drawn. */
internal object DebugCards {
    private val counts = ConcurrentHashMap<String, AtomicInteger>()

    fun counter(name: String): AtomicInteger = counts.getOrPut(name) { AtomicInteger() }

    fun summary(): String =
        counts.entries
            .filter { it.value.get() > 0 }
            .sortedBy { it.key }
            .joinToString(" ") { "${it.key}=${it.value.get()}" }
}

/** Counts one card for as long as it is built. Also counts before a recording starts. */
@Composable
internal fun DebugCardProbe(name: String) {
    DisposableEffect(name) {
        val counter = DebugCards.counter(name)
        counter.incrementAndGet()
        onDispose { counter.decrementAndGet() }
    }
}
