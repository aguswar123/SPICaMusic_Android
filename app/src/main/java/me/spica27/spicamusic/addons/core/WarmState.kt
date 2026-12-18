package me.spica27.spicamusic.addons.core

import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.Flow

// Last value of each setting for as long as the app process lives.
private val warm = HashMap<String, Any>()

/** Stores a value read ahead of time, so the first frame already uses it. */
internal fun putWarm(
    key: String,
    value: Any,
) {
    warm[key] = value
}

/** True once [key] has a remembered value. */
internal fun hasWarm(key: String): Boolean = warm.containsKey(key)

/**
 * Like collectAsStateWithLifecycle, but a screen that is built again (for example when closing
 * an artist or album page) starts with the last known value instead of the default. So the bars
 * are complete on the first frame and are not rebuilt again while the settings load.
 * [key] must be unique per setting. The flow is kept for that key, so it is not restarted on
 * every recomposition.
 */
@Composable
internal fun <T> Flow<T>.collectWarm(
    key: String,
    initial: T,
): State<T> {
    @Suppress("UNCHECKED_CAST")
    val start = warm[key] as T? ?: initial
    val flow = remember(key) { this }
    val state = flow.collectAsStateWithLifecycle(initialValue = start)
    state.value?.let { warm[key] = it }
    return state
}
