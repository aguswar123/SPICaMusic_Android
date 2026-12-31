package me.spica27.spicamusic.addons.player

import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.toSize
import kotlinx.coroutines.launch
import kotlin.math.abs

/** Stores where a part of the mini player is. */
internal fun Modifier.reportBounds(onBounds: (Rect) -> Unit): Modifier =
    onGloballyPositioned { onBounds(Rect(it.positionInRoot(), it.size.toSize())) }

/** Tap or pull up opens the player, a sideways swipe skips. */
@Composable
internal fun Modifier.mochyMiniGestures(
    state: MochyPlayerState?,
    enabled: Boolean,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
): Modifier {
    if (state == null) return this
    val scope = rememberCoroutineScope()
    val next by rememberUpdatedState(onNext)
    val previous by rememberUpdatedState(onPrevious)
    var pressed by remember { mutableStateOf(false) }
    var offsetX by remember { mutableFloatStateOf(0f) }
    val scale = animateFloatAsState(if (pressed) 0.97f else 1f, spring(stiffness = 420f), label = "pillPress")
    return this
        .reportBounds { state.pill = it }
        .graphicsLayer {
            translationX = offsetX
            translationY = state.bounce.value * density
            scaleX = scale.value
            scaleY = scale.value
            // Gone as soon as the card is there, so there is never a second bar.
            alpha = if (state.visible) 0f else 1f
        }.pointerInput(state, enabled) {
            if (!enabled) return@pointerInput
            detectTapGestures(
                onPress = {
                    pressed = true
                    tryAwaitRelease()
                    pressed = false
                },
                onTap = { state.open() },
            )
        }.pointerInput(state, enabled) {
            if (!enabled) return@pointerInput
            val tracker = VelocityTracker()
            var total = Offset.Zero
            var vertical: Boolean? = null

            fun end(cancelled: Boolean) {
                if (vertical == true) {
                    val velocity = if (cancelled) 0f else tracker.calculateVelocity().y
                    state.release(velocity, total.y, wasOpen = false, density = density)
                } else if (vertical == false) {
                    if (!cancelled && abs(offsetX) > 60f * density) {
                        if (offsetX > 0f) previous() else next()
                    }
                    scope.launch { animate(offsetX, 0f) { value, _ -> offsetX = value } }
                }
            }
            detectDragGestures(
                onDragStart = {
                    tracker.resetTracking()
                    total = Offset.Zero
                    vertical = null
                },
                onDragEnd = { end(cancelled = false) },
                onDragCancel = { end(cancelled = true) },
            ) { change, amount ->
                change.consume()
                tracker.addPosition(change.uptimeMillis, change.position)
                total += amount
                if (vertical == null) {
                    vertical = abs(total.y) > abs(total.x)
                    if (vertical == true) state.grab()
                }
                if (vertical == true) state.drag(amount.y) else offsetX = total.x * 0.7f
            }
        }
}
