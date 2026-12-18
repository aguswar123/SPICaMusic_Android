package me.spica27.spicamusic.addons.debug

import android.os.SystemClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

/**
 * The text buffer of the debug recorder. Every call is a quick no-op while nothing is being
 * recorded, so the small hooks in the app cost nothing when the recorder is off.
 */
object DebugLog {
    @Volatile
    var recording = false
        private set

    private const val MAX_CHARS = 2_000_000
    private val lock = Any()
    private val sb = StringBuilder()
    private var startMs = 0L
    private var full = false
    private val lastState = HashMap<String, String>()
    private val counters = ConcurrentHashMap<String, AtomicInteger>()

    /** One line in the log. */
    fun event(
        tag: String,
        message: String,
    ) {
        if (recording) append(tag, message)
    }

    /** Counts how often something happens (for example a page recomposing). Reported once a second. */
    fun count(name: String) {
        if (recording) counters.getOrPut(name) { AtomicInteger() }.incrementAndGet()
    }

    /** A value that is only written when it changes. */
    fun state(
        key: String,
        value: String,
    ) {
        if (!recording) return
        synchronized(lock) {
            if (lastState[key] == value) return
            lastState[key] = value
        }
        append("state", "$key = $value")
    }

    internal fun begin(header: String) {
        synchronized(lock) {
            sb.setLength(0)
            lastState.clear()
            counters.clear()
            full = false
            startMs = SystemClock.elapsedRealtime()
            sb.append(header).append('\n')
        }
        recording = true
    }

    /** Stops recording and returns the whole text, with [footer] added at the end. */
    internal fun finish(footer: String): String {
        recording = false
        synchronized(lock) {
            sb.append(footer)
            return sb.toString()
        }
    }

    /** "name=3 other=1" for everything counted since the last call, or empty. */
    internal fun drainCounts(): String {
        val out = StringBuilder()
        counters.forEach { (name, number) ->
            val n = number.getAndSet(0)
            if (n > 0) {
                if (out.isNotEmpty()) out.append(' ')
                out.append(name).append('=').append(n)
            }
        }
        return out.toString()
    }

    private fun append(
        tag: String,
        message: String,
    ) {
        val t = SystemClock.elapsedRealtime() - startMs
        synchronized(lock) {
            if (full) return
            if (sb.length > MAX_CHARS) {
                full = true
                sb.append("[log is full, later lines were dropped]\n")
                return
            }
            sb.append('+').append(t).append("ms [").append(tag).append("] ").append(message).append('\n')
        }
    }
}

/** Put next to a tab page: logs when it is built, removed, shown and hidden. */
@Composable
internal fun DebugPageProbe(
    name: String,
    visible: Boolean,
) {
    DisposableEffect(Unit) {
        DebugLog.event("page", "$name built")
        onDispose { DebugLog.event("page", "$name removed") }
    }
    LaunchedEffect(visible) { DebugLog.event("page", "$name visible=$visible") }
}
