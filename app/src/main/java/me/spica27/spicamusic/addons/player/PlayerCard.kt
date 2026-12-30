package me.spica27.spicamusic.addons.player

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.drawBackdrop
import me.spica27.spicamusic.addons.liquidglass.utils.rememberGlassLook
import me.spica27.spicamusic.addons.mainscreen.continuousShape
import kotlin.math.roundToInt

/*
 * The card that grows from the mini player into the full player. It starts with the mini player's
 * own material, and the player's gradient fades in over it.
 */

/** The corner of the card when it is almost the whole screen, in dp. */
internal const val PLAYER_CARD_CORNER = 34f

/** From the mini player's corner to the screen's, square once the card fills the screen. */
internal fun playerCardCorner(
    pill: Float,
    pillHeight: Float,
    screen: Float,
    progress: Float,
): Float {
    if (progress >= 0.995f) return 0f
    val start = pill.coerceAtMost(pillHeight / 2f).coerceAtLeast(0f)
    return start + (screen - start) * progress
}

/** How much of the gradient shows over the mini player's material. */
internal fun playerGradientAlpha(progress: Float): Float {
    val t = ((progress - 0.2f) / 0.65f).coerceIn(0f, 1f)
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
) {
    if (state.outline <= 0f) return
    val corner = with(LocalDensity.current) { state.pillRadius.toDp() }
    Box(
        Modifier
            .cardAt(rect)
            .border(
                state.outline.dp,
                state.barContent.takeOrElse { MaterialTheme.colorScheme.onSurface }.copy(alpha = state.outlineAlpha),
                continuousShape(corner),
            ),
    )
}
