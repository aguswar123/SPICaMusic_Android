package me.spica27.spicamusic.addons.player

// Press, tap and button code from Mochy Music (FlagshipTransport.kt, ButtonStyles.kt), GPL-3.0. See NOTICE.md.

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
private fun pressScale(source: MutableInteractionSource): () -> Float {
    val pressed by source.collectIsPressedAsState()
    val scale = animateFloatAsState(
        targetValue = if (pressed) 0.86f else 1f,
        animationSpec = spring(dampingRatio = 0.54f, stiffness = 720f),
        label = "flagshipPress",
    )
    return { scale.value }
}

@Composable
private fun Modifier.tapOrHold(
    enabled: Boolean,
    onTap: () -> Unit,
    onHoldStart: (() -> Unit)? = null,
    onHoldEnd: (() -> Unit)? = null,
    interactionSource: MutableInteractionSource? = null,
): Modifier {
    val tap by rememberUpdatedState(onTap)
    val holdStart by rememberUpdatedState(onHoldStart)
    val holdEnd by rememberUpdatedState(onHoldEnd)
    val haptic = LocalHapticFeedback.current
    val holdable = onHoldStart != null
    return this
        .semantics {
            role = Role.Button
            if (enabled) {
                onClick { tap(); true }
                if (holdable) onLongClick { true }
            } else {
                disabled()
            }
        }
        .pointerInput(enabled, holdable, interactionSource) {
            if (!enabled) return@pointerInput
            var holding = false
            detectTapGestures(
                onPress = { offset ->
                    val press = PressInteraction.Press(offset)
                    interactionSource?.emit(press)
                    val released = tryAwaitRelease()
                    interactionSource?.emit(
                        if (released) PressInteraction.Release(press) else PressInteraction.Cancel(press)
                    )
                    if (holding) {
                        holding = false
                        haptic.performHapticFeedback(HapticFeedbackType.GestureEnd)
                        holdEnd?.invoke()
                    }
                },
                onLongPress = if (holdable) {
                    {
                        holding = true
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        holdStart?.invoke()
                    }
                } else {
                    null
                },
                onTap = { tap() },
            )
        }
}

/**
 * The app reports play state 250 ms late. Mochy's reacts to the press itself,
 * so flip at once and follow the player afterwards.
 */
@Composable
private fun rememberPressedState(playing: Boolean): Pair<Boolean, () -> Unit> {
    var shown by remember { mutableStateOf(playing) }
    LaunchedEffect(playing) { shown = playing }
    // If the player never followed, go back to what it says.
    val actual by rememberUpdatedState(playing)
    LaunchedEffect(shown) {
        delay(1200)
        shown = actual
    }
    return shown to { shown = !shown }
}

/** Play / pause. [unit] is the pixel size of one design unit, read while drawing. */
@Composable
internal fun MochyPlayButton(
    playing: Boolean,
    color: Color,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    unit: () -> Float,
) {
    val shapes = rememberTransportShapes()
    val (shown, flip) = rememberPressedState(playing)
    val source = remember { MutableInteractionSource() }
    val press = pressScale(source)
    val glyph = rememberPlayGlyph(shown)
    Box(
        contentAlignment = Alignment.Center,
        modifier =
            modifier
                .graphicsLayer {
                    val s = press()
                    scaleX = s
                    scaleY = s
                }.clickable(interactionSource = source, indication = null) {
                    flip()
                    onClick()
                }.semantics {
                    contentDescription = description
                    role = Role.Button
                },
    ) {
        Spacer(Modifier.fillMaxSize().drawBehind { drawPlayGlyph(shapes, glyph, unit(), color) })
    }
}

/** Next (or previous with [backwards]): the two triangles run one step on each tap. */
@Composable
internal fun MochySkipButton(
    backwards: Boolean,
    color: Color,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    unit: () -> Float,
) {
    val shapes = rememberTransportShapes()
    val scope = rememberCoroutineScope()
    val cycle = remember { SkipCycleState() }
    val source = remember { MutableInteractionSource() }
    val press = pressScale(source)
    Box(
        contentAlignment = Alignment.Center,
        modifier =
            modifier
                .graphicsLayer {
                    val s = press()
                    scaleX = s
                    scaleY = s
                }.tapOrHold(
                    enabled = true,
                    onTap = {
                        scope.launch { cycle.step() }
                        onClick()
                    },
                    interactionSource = source,
                ).semantics {
                    contentDescription = description
                    role = Role.Button
                },
    ) {
        Spacer(Modifier.fillMaxSize().drawBehind { drawSkipGlyph(shapes, cycle.phase(), unit(), color, backwards) })
    }
}
