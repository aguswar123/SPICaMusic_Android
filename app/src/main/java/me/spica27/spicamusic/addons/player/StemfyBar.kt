package me.spica27.spicamusic.addons.player

// The progress bar look of STEMFY's redesigned player (GPL-3.0). See NOTICE.md.

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.unit.dp

/** A flat bar, 7dp high at rest and 12dp while held. */
@Composable
internal fun StemfyBar(
    value: Float,
    description: String,
    onChange: (Float) -> Unit,
    onFinished: () -> Unit,
    modifier: Modifier = Modifier,
    /** Parts of the bar shown a little lighter, such as the choruses. */
    marks: List<ClosedFloatingPointRange<Float>> = emptyList(),
    /** Coda: the bar keeps its height and shows a dot while dragged. */
    coda: Boolean = false,
) {
    val change by rememberUpdatedState(onChange)
    val finish by rememberUpdatedState(onFinished)
    var held by remember { mutableStateOf(false) }
    val height by animateFloatAsState(if (held && !coda) 12f else 7f, label = "stemfyBar")
    Canvas(
        modifier
            .semantics {
                contentDescription = description
                progressBarRangeInfo = ProgressBarRangeInfo(value, 0f..1f)
                setProgress {
                    change(it.coerceIn(0f, 1f))
                    finish()
                    true
                }
            }.pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    // Taken at once, so a drag on the bar never pulls the player closed.
                    down.consume()
                    held = true

                    fun at(x: Float) = change((x / size.width).coerceIn(0f, 1f))
                    at(down.position.x)
                    try {
                        while (true) {
                            val event = awaitPointerEvent()
                            val pointer = event.changes.firstOrNull { it.id == down.id } ?: break
                            val pressed = pointer.pressed
                            if (pressed) at(pointer.position.x)
                            pointer.consume()
                            if (!pressed) break
                        }
                    } finally {
                        held = false
                        finish()
                    }
                }
            },
    ) {
        val bar = height.dp.toPx()
        val top = (size.height - bar) / 2f
        val radius = CornerRadius(bar / 2f)
        drawRoundRect(Color.White.copy(alpha = 0.24f), Offset(0f, top), Size(size.width, bar), radius)
        val track =
            Path().apply {
                addRoundRect(
                    androidx.compose.ui.geometry.RoundRect(0f, top, size.width, top + bar, radius),
                )
            }
        clipPath(track) {
            marks.forEach {
                drawRect(
                    Color.White.copy(alpha = 0.28f),
                    Offset(size.width * it.start, top),
                    Size(size.width * (it.endInclusive - it.start), bar),
                )
            }
            drawRect(
                Color.White.copy(alpha = if (held) 1f else 0.65f),
                Offset(0f, top),
                Size(size.width * value.coerceIn(0f, 1f), bar),
            )
        }
        if (coda && held) {
            drawCircle(Color.White, 6.5.dp.toPx(), Offset(size.width * value.coerceIn(0f, 1f), size.height / 2f))
        }
    }
}
