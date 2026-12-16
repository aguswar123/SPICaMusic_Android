package me.spica27.spicamusic.addons.player

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import kotlinx.coroutines.launch

/** Mochy's press: shrinks under the finger and springs back. */
@Composable
private fun Modifier.mochyPress(
    description: String,
    onClick: () -> Unit,
): Modifier {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale =
        animateFloatAsState(
            targetValue = if (pressed) 0.86f else 1f,
            animationSpec = spring(dampingRatio = 0.54f, stiffness = 720f),
            label = "mochyPress",
        )
    return this
        .graphicsLayer {
            scaleX = scale.value
            scaleY = scale.value
        }.clickable(interactionSource = source, indication = null, role = Role.Button, onClick = onClick)
        .semantics { contentDescription = description }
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
    val glyph = rememberPlayGlyph(playing)
    Box(
        modifier
            .mochyPress(description, onClick)
            .drawBehind { drawPlayGlyph(shapes, glyph, unit(), color) },
    )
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
    val cycle = remember { SkipCycleState() }
    val scope = rememberCoroutineScope()
    Box(
        modifier
            .mochyPress(description) {
                scope.launch { cycle.step() }
                onClick()
            }.drawBehind { drawSkipGlyph(shapes, cycle.phase(), unit(), color, backwards) },
    )
}
