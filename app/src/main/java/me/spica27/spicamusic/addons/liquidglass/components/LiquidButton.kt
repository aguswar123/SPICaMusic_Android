package me.spica27.spicamusic.addons.liquidglass.components

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.fastCoerceAtMost
import androidx.compose.ui.util.lerp
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.shapes.Capsule
import me.spica27.spicamusic.addons.liquidglass.utils.InteractiveHighlight
import me.spica27.spicamusic.addons.liquidglass.utils.rememberGlassLook
import me.spica27.spicamusic.addons.mainscreen.GlassGroup
import me.spica27.spicamusic.addons.mainscreen.GlassOpt
import me.spica27.spicamusic.addons.mainscreen.rememberGlassValues
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.tanh

private val ButtonOpts: List<GlassOpt> = GlassOpt.entries.filter { it.group == GlassGroup.ButtonGroup }

/**
 * A glass button. The glass comes from Liquid glass v2 -> Glass look. The button has only its own
 * options (press and drag effect, press grow, tint strength). The size comes from [modifier].
 *
 * @param isInteractive null follows the setting.
 * @param surfaceColor null (Unspecified) uses the theme surface color; Transparent draws no surface.
 */
@Composable
fun LiquidButton(
    onClick: () -> Unit,
    backdrop: Backdrop,
    modifier: Modifier = Modifier,
    shape: () -> Shape = { Capsule() },
    isInteractive: Boolean? = null,
    tint: Color = Color.Unspecified,
    surfaceColor: Color = Color.Unspecified,
    content: @Composable RowScope.() -> Unit
) {
    val animationScope = rememberCoroutineScope()
    val look = rememberGlassLook()
    val options = rememberGlassValues(ButtonOpts)
    val interactive = isInteractive
        ?: ((options[GlassOpt.ButtonInteractive] ?: GlassOpt.ButtonInteractive.default) >= 0.5f)
    val pressGrow = options[GlassOpt.ButtonPressGrow] ?: GlassOpt.ButtonPressGrow.default
    val tintStrength = (options[GlassOpt.ButtonTint] ?: GlassOpt.ButtonTint.default) / 100f
    val surface = if (surfaceColor.isSpecified) surfaceColor else MaterialTheme.colorScheme.surface

    val interactiveHighlight = remember(animationScope) {
        InteractiveHighlight(
            animationScope = animationScope
        )
    }

    Row(
        modifier
            .drawBackdrop(
                backdrop = backdrop,
                shape = shape,
                effects = { look.applyEffects(this) },
                highlight = { look.highlight() },
                shadow = { look.shadow() },
                innerShadow = { look.innerShadow() },
                layerBlock = if (interactive) {
                    {
                        val width = size.width
                        val height = size.height

                        val progress = interactiveHighlight.pressProgress
                        val scale = lerp(1f, 1f + pressGrow.dp.toPx() / size.height, progress)

                        val maxOffset = size.minDimension
                        val initialDerivative = 0.05f
                        val offset = interactiveHighlight.offset
                        translationX = maxOffset * tanh(initialDerivative * offset.x / maxOffset)
                        translationY = maxOffset * tanh(initialDerivative * offset.y / maxOffset)

                        val maxDragScale = pressGrow.dp.toPx() / size.height
                        val offsetAngle = atan2(offset.y, offset.x)
                        scaleX =
                            scale +
                                    maxDragScale * abs(cos(offsetAngle) * offset.x / size.maxDimension) *
                                    (width / height).fastCoerceAtMost(1f)
                        scaleY =
                            scale +
                                    maxDragScale * abs(sin(offsetAngle) * offset.y / size.maxDimension) *
                                    (height / width).fastCoerceAtMost(1f)
                    }
                } else {
                    null
                },
                onDrawSurface = {
                    if (tint.isSpecified) {
                        drawRect(tint, blendMode = BlendMode.Hue)
                        drawRect(tint.copy(alpha = tintStrength))
                    }
                    if (look.surfaceAlpha > 0f) {
                        drawRect(surface.copy(alpha = surface.alpha * look.surfaceAlpha))
                    }
                }
            )
            .clickable(
                interactionSource = null,
                indication = if (interactive) null else LocalIndication.current,
                role = Role.Button,
                onClick = onClick
            )
            .then(
                if (interactive) {
                    Modifier
                        .then(interactiveHighlight.modifier)
                        .then(interactiveHighlight.gestureModifier)
                } else {
                    Modifier
                }
            ),
        horizontalArrangement = Arrangement.spacedBy(8f.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
        content = content
    )
}
