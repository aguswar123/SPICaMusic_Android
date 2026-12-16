package me.spica27.spicamusic.addons.player

// Keeps the skip animation smooth: heavy work waits, and the neighbouring covers are loaded ahead.

import android.net.Uri
import android.os.SystemClock
import android.util.LruCache
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.delay
import me.spica27.spicamusic.utils.extractDominantColorFromUri

/** Longer than the skip button animation. */
private const val SETTLE_MILLIS = 450L

/** [value], once it has stopped changing for a moment. For heavy things. */
@Composable
internal fun <T> rememberSettled(value: T): T {
    var settled by remember { mutableStateOf(value) }
    LaunchedEffect(value) {
        if (settled != value) {
            delay(SETTLE_MILLIS)
            settled = value
        }
    }
    return settled
}

/** [value] at once for a single change; during fast repeated changes only the last one. */
@Composable
internal fun <T> rememberCalm(value: T): T {
    var shown by remember { mutableStateOf(value) }
    var lastChange by remember { mutableLongStateOf(0L) }
    LaunchedEffect(value) {
        if (shown != value) {
            val now = SystemClock.uptimeMillis()
            val rapid = now - lastChange < SETTLE_MILLIS
            lastChange = now
            if (rapid) delay(SETTLE_MILLIS)
            shown = value
        }
    }
    return shown
}

private val coverColors = LruCache<Uri, Color>(32)

private class CoverColor(
    var last: Color?,
)

/** Like rememberDominantColorFromUri, but cached and without flashing the fallback between songs. */
@Composable
internal fun rememberCoverColor(
    uri: Uri?,
    fallback: Color,
): Color {
    val context = LocalContext.current
    val holder = remember { CoverColor(null) }
    var loaded by remember { mutableStateOf<Pair<Uri, Color>?>(null) }
    LaunchedEffect(uri) {
        if (uri != null && coverColors.get(uri) == null) {
            val color = extractDominantColorFromUri(context, uri, fallback)
            coverColors.put(uri, color)
            loaded = uri to color
        }
    }
    val known = uri?.let { coverColors.get(it) ?: loaded?.takeIf { pair -> pair.first == it }?.second }
    val color = if (uri == null) fallback else known ?: holder.last ?: fallback
    SideEffect { holder.last = color }
    return color
}

/** Works out a neighbour's colour before it is needed. */
@Composable
internal fun PreloadCoverColor(
    uri: Uri?,
    fallback: Color,
) {
    val context = LocalContext.current
    LaunchedEffect(uri) {
        if (uri != null && coverColors.get(uri) == null) {
            coverColors.put(uri, extractDominantColorFromUri(context, uri, fallback))
        }
    }
}
