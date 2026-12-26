package me.spica27.spicamusic.addons.materialglass

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** Press springs of the menu items, nearest the button first. */
internal class FabItemPress(val count: Int) {
    /** The item under the finger, or -1. */
    var active by mutableIntStateOf(-1)

    val press = List(count) { Animatable(0f) }

    // The same press on a softer spring: how far the neighbors have given way.
    val shove = List(count) { Animatable(0f) }

    /**
     * MaterialGlass's trade of space: a pressed item grows by [growth] and its neighbors give
     * it up, so the stack keeps its height. Returns each item's height change and the change
     * of the gap above it, in the unit of [growth].
     */
    fun deltas(growth: Float): Pair<FloatArray, FloatArray> {
        fun share(j: Int) = growth / if (j == 0 || j == count - 1) 1 else 2
        val grow = FloatArray(count) { press[it].value.coerceAtLeast(0f) }
        val give = FloatArray(count) { shove[it].value }
        val heights = FloatArray(count) { j ->
            var h = grow[j] * growth
            if (j > 0) h -= give[j - 1] * share(j - 1)
            if (j < count - 1) h -= give[j + 1] * share(j + 1)
            h
        }
        val gaps = FloatArray(count) { j ->
            if (j == count - 1) {
                0f
            } else {
                -(grow[j] - give[j]) * share(j) - (grow[j + 1] - give[j + 1]) * share(j + 1)
            }
        }
        return heights to gaps
    }
}

@Composable
internal fun rememberFabItemPress(count: Int): FabItemPress {
    val state = remember { FabItemPress(count) }
    repeat(count) { index ->
        LaunchedEffect(state, index) {
            var pressing: Job? = null
            snapshotFlow { state.active == index }.collect { down ->
                if (down) {
                    pressing = launch {
                        state.press[index].animateTo(1f, spring(dampingRatio = 0.7f, stiffness = 700f))
                    }
                    launch { state.shove[index].animateTo(1f, spring(dampingRatio = 0.45f, stiffness = 60f)) }
                } else {
                    val grow = pressing
                    launch {
                        grow?.join()
                        state.press[index].animateTo(0f, spring(dampingRatio = 0.45f, stiffness = 300f))
                    }
                    launch { state.shove[index].animateTo(0f, spring(dampingRatio = 0.45f, stiffness = 60f)) }
                }
            }
        }
    }
    return state
}
