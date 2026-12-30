package me.spica27.spicamusic.addons.player

import androidx.compose.foundation.layout.Box
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.drawBackdrop
import kotlin.math.PI
import kotlin.math.sin
import me.spica27.spicamusic.addons.liquidglass.utils.rememberGlassLook
import me.spica27.spicamusic.addons.mainscreen.continuousShape
import kotlin.math.roundToInt

/*
 * The card that grows from the mini player into the full player. It starts with the mini player's
 * own material, and the player's gradient fades in over it.
 */

/** The corner of the card when it is almost the whole screen, in dp. */
internal const val PLAYER_CARD_CORNER = 34f

/** From the mini player's corner towards the screen's, easing to square at the very end. */
internal fun playerCardCorner(
    pill: Float,
    pillHeight: Float,
    screen: Float,
    progress: Float,
): Float {
    val p = progress.coerceIn(0f, 1f)
    val start = pill.coerceAtMost(pillHeight / 2f).coerceAtLeast(0f)
    val round = start + (screen - start) * p
    val t = ((p - 0.8f) / 0.2f).coerceIn(0f, 1f)
    return round * (1f - t * t * (3f - 2f * t))
}

/**
 * The card inside the moving sheet: from the pill to the whole screen. In the first half its sides
 * draw in a little and let go, like a drop being pulled.
 */
internal fun playerCardRect(
    pill: Rect,
    width: Float,
    height: Float,
    progress: Float,
    density: Float,
): Rect {
    val p = progress.coerceIn(0f, 1f)
    // Nothing at both ends, with no kink where it starts or stops.
    val wave = if (p < 0.5f) sin(2f * PI.toFloat() * p) else 0f
    val pinch = 10f * density * wave * wave
    return Rect(
        left = pill.left * (1f - p) + pinch,
        top = 0f,
        right = pill.right + (width - pill.right) * p - pinch,
        bottom = pill.height + (height - pill.height) * p,
    )
}

/** The mini player's smooth corner, around [rect]. */
internal fun playerCardOutline(
    rect: Rect,
    corner: Float,
    layoutDirection: LayoutDirection,
    density: Density,
): Outline {
    if (corner <= 0.5f) return Outline.Rectangle(rect)
    val shape = continuousShape(with(density) { corner.toDp() })
    return when (val outline = shape.createOutline(rect.size, layoutDirection, density)) {
        is Outline.Rectangle -> Outline.Rectangle(outline.rect.translate(rect.topLeft))
        is Outline.Rounded ->
            Outline.Generic(Path().apply { addPath(Path().apply { addRoundRect(outline.roundRect) }, rect.topLeft) })
        is Outline.Generic -> Outline.Generic(Path().apply { addPath(outline.path, rect.topLeft) })
    }
}

/** How much of the gradient shows over the mini player's material: all of it by half way. */
internal fun playerGradientAlpha(progress: Float): Float {
    val t = ((progress - 0.05f) / 0.45f).coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

private fun Modifier.cardAt(rect: () -> Rect): Modifier =
    layout { measurable, _ ->
        val r = rect()
        val w = r.width.roundToInt().coerceAtLeast(0)
        val h = r.height.roundToInt().coerceAtLeast(0)
        val placeable = measurable.measure(Constraints.fixed(w, h))
        layout(w, h) { placeable.place(r.left.roundToInt(), r.top.roundToInt()) }
    }

/** The mini player's liquid glass, at the card's size. */
@Composable
internal fun PlayerCardGlass(
    backdrop: Backdrop,
    rect: () -> Rect,
    corner: () -> Float,
    visible: () -> Boolean,
    tint: Color,
) {
    val look = rememberGlassLook()
    val density = LocalDensity.current
    Box(
        Modifier
            // Taken off the screen once the gradient hides it, so it costs nothing.
            .placedWhen(visible)
            .cardAt(rect)
            .drawBackdrop(
                backdrop = backdrop,
                shape = { continuousShape(with(density) { corner().toDp() }) },
                effects = { look.applyEffects(this) },
                highlight = { look.highlight() },
                shadow = { look.shadow() },
                innerShadow = { look.innerShadow() },
                onDrawSurface = {
                    if (look.surfaceAlpha > 0f) drawRect(tint.copy(alpha = tint.alpha * look.surfaceAlpha))
                },
            ),
    )
}

/** The standard mini player's outline, growing with the card while the mini player's parts fade. */
@Composable
internal fun PlayerCardOutline(
    state: MochyPlayerState,
    rect: () -> Rect,
    corner: () -> Float,
) {
    if (state.outline <= 0f) return
    val color =
        state.barContent.takeOrElse { MaterialTheme.colorScheme.onSurface }.copy(alpha = state.outlineAlpha)
    Box(
        Modifier
            .cardAt(rect)
            .drawBehind {
                drawOutline(
                    playerCardOutline(Rect(Offset.Zero, size), corner(), layoutDirection, this),
                    color,
                    // Twice the width: the sheet's clip takes the outer half.
                    style = Stroke(state.outline.dp.toPx() * 2f),
                )
            },
    )
}
