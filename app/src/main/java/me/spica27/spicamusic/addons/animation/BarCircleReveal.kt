package me.spica27.spicamusic.addons.animation

import android.os.SystemClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import kotlin.math.hypot
import kotlin.math.max

/** A start this recent is joined, so the bar and the page move as one circle. */
private const val JOIN_MS = 100L

/** An older page change no longer starts a circle on the bar. */
private const val EXPIRE_MS = 2_500L

/** The circle of the latest page change, written by the circle open animation. */
internal object BarCircle {
    class Shot(
        val at: Offset,
        /** True: the old colors shrink into the spot. False: the new ones grow out of it. */
        val shrinking: Boolean,
        val durationMs: Float,
        val softDp: Float,
        val start: Long,
    ) {
        var used = false
    }

    var enabled = false
    var last: Shot? = null

    fun note(
        config: OldEngineConfig,
        active: Boolean,
        closing: Boolean,
        openedFrom: Offset,
        closeTouch: Offset,
    ) {
        enabled = active && config.circle
        if (!enabled) {
            last = null
            return
        }
        last =
            Shot(
                at = if (closing && config.circleCloseStyle != CircleCloseToSpot) closeTouch else openedFrom,
                shrinking = closing && config.circleCloseStyle != CircleCloseGrow,
                durationMs = if (closing) config.circleClose else config.circleOpen,
                softDp = config.circleSoft,
                start = SystemClock.uptimeMillis(),
            )
    }
}

internal class BarReveal<T>(
    /** The colors to draw now. They change only after the old look is captured. */
    val shown: T,
    /** Goes on the bars. */
    val modifier: Modifier,
)

/**
 * Holds back a change of [target] until a picture of the old bars is taken, then lays that picture
 * over the new bars and cuts it away with the page's circle. Without circle open, it changes at once.
 */
@Composable
internal fun <T> rememberBarReveal(target: T): BarReveal<T> {
    val layer = rememberGraphicsLayer()
    var shown by remember { mutableStateOf(target) }
    var old by remember { mutableStateOf<ImageBitmap?>(null) }
    var shot by remember { mutableStateOf<BarCircle.Shot?>(null) }
    var progress by remember { mutableFloatStateOf(1f) }
    // Where the bars are, and the screen size: the circle is measured on the whole screen.
    val place = remember { arrayOf(Offset.Zero, Offset.Zero) }

    LaunchedEffect(target) {
        if (target === shown) return@LaunchedEffect
        val next = BarCircle.last
        val now = SystemClock.uptimeMillis()
        if (next == null || next.used || now - next.start > EXPIRE_MS) {
            shown = target
            return@LaunchedEffect
        }
        next.used = true
        val picture = runCatching { layer.toImageBitmap() }.getOrNull()
        val start = if (now - next.start <= JOIN_MS) next.start else SystemClock.uptimeMillis()
        progress = 0f
        shot = next
        old = picture
        shown = target
        try {
            var t = 0f
            while (picture != null && t < 1f) {
                withFrameMillis { }
                t = ((SystemClock.uptimeMillis() - start) / next.durationMs).coerceIn(0f, 1f)
                progress = CircleEase.transform(t)
            }
        } finally {
            old = null
        }
    }

    val modifier =
        Modifier
            .onGloballyPositioned {
                place[0] = it.positionInRoot()
                val screen = it.findRootCoordinates().size.toSize()
                place[1] = Offset(screen.width, screen.height)
            }.drawWithContent {
                if (!BarCircle.enabled && old == null) {
                    drawContent()
                    return@drawWithContent
                }
                layer.record { this@drawWithContent.drawContent() }
                drawLayer(layer)
                val picture = old ?: return@drawWithContent
                val circle = shot ?: return@drawWithContent
                val screen = Size(place[1].x, place[1].y)
                val tap = if (circle.at == Offset.Unspecified) Offset(screen.width / 2f, screen.height / 2f) else circle.at
                val far = hypot(max(tap.x, screen.width - tap.x), max(tap.y, screen.height - tap.y))
                val soft = circle.softDp.dp.toPx()
                val grown = if (circle.shrinking) 1f - progress else progress
                val outer = grown * (far + soft)
                val radius = outer + 1f
                val solid = (max(0f, outer - soft) / radius).coerceIn(0f, 1f)
                drawIntoCanvas { canvas ->
                    canvas.saveLayer(Rect(Offset.Zero, size), Paint())
                    drawImage(picture)
                    drawRect(
                        brush =
                            Brush.radialGradient(
                                0f to Color.Black,
                                solid to Color.Black,
                                1f to Color.Transparent,
                                center = tap - place[0],
                                radius = radius,
                            ),
                        // Shrinking keeps the old look inside the circle, growing removes it there.
                        blendMode = if (circle.shrinking) BlendMode.DstIn else BlendMode.DstOut,
                    )
                    canvas.restore()
                }
            }
    return BarReveal(shown, modifier)
}
