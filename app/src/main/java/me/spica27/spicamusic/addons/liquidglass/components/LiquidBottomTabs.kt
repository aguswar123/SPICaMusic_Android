package me.spica27.spicamusic.addons.liquidglass.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseOut
import androidx.compose.animation.core.spring
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.toRect
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.fastCoerceIn
import androidx.compose.ui.util.fastRoundToInt
import androidx.compose.ui.util.lerp
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.BackdropEffectScope
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberBackdrop
import com.kyant.backdrop.backdrops.rememberCombinedBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import me.spica27.spicamusic.addons.liquidglass.utils.DampedDragAnimation
import me.spica27.spicamusic.addons.liquidglass.utils.InteractiveHighlight
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import com.kyant.backdrop.highlight.Highlight
import com.kyant.backdrop.shadow.InnerShadow
import com.kyant.backdrop.shadow.Shadow
import com.kyant.shapes.Capsule
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.sign

/** Look of the tabs. The defaults are the original look of the library demo. */
class LiquidTabsLook(
    // Bar (the shared Glass look values)
    val blur: Dp = 8f.dp,
    val vibrancy: Boolean = true,
    val lensHeight: Dp = 24f.dp,
    val lensAmount: Dp = 24f.dp,
    val chromatic: Boolean = false,
    val highlightAlpha: Float = 1f,
    // Full Glass look highlight (width, blur, angle, falloff, style). Used when [useBarHighlight] is true.
    val barHighlight: Highlight? = null,
    val useBarHighlight: Boolean = false,
    val shadowAlpha: Float = 1f,
    val innerShadowRadius: Dp = 24f.dp,
    val innerShadowAlpha: Float = 0f,
    val surfaceAlpha: Float = 0.4f,
    // App surface color (same as the liquid button). Unspecified keeps the old fixed white / black.
    val surfaceColor: Color = Color.Unspecified,
    // Bubble (own look)
    val bubbleLensHeight: Dp = 10f.dp,
    val bubbleLensAmount: Dp = 14f.dp,
    val bubbleTint: Float = 0.1f,
    val shine: Float = 1f,
    // Glow that follows the finger
    val glowStrength: Float = 1f,
    val glowSize: Float = 1.5f,
    // Render quality of the bar glass (1 = full size) and the two-step smooth shrink below 0.5.
    val renderScale: Float = 1f,
    val smoothDownscale: Boolean = false,
    // Shared V2 Glass look for the bar. When set, these replace the bar values above.
    // The Float scales the lens (the hidden layer under the bubble grows it while pressed).
    val barEffects: (BackdropEffectScope.(Float) -> Unit)? = null,
    val barShadow: (() -> Shadow?)? = null,
    val barInnerShadow: (() -> InnerShadow?)? = null,
)

@Composable
fun LiquidBottomTabs(
    selectedTabIndex: () -> Int,
    onTabSelected: (index: Int) -> Unit,
    backdrop: Backdrop,
    tabsCount: Int,
    modifier: Modifier = Modifier,
    // Optional look values (defaults = the original look). Null accent = iOS blue.
    accentColor: Color? = null,
    barHeight: Dp = 64f.dp,
    indicatorHeight: Dp = 56f.dp,
    innerPadding: Dp = 4f.dp,
    pressScale: Float = 78f / 56f,
    barShape: Shape? = null,
    indicatorShape: Shape? = null,
    look: LiquidTabsLook = LiquidTabsLook(),
    // Called when the selected tab (the glass bubble) is tapped, not dragged.
    onSelectedTabTap: ((Int) -> Unit)? = null,
    content: @Composable RowScope.() -> Unit
) {
    val isLightTheme = !isSystemInDarkTheme()
    val accent =
        accentColor ?: if (isLightTheme) Color(0xFF0088FF)
        else Color(0xFF0091FF)
    val containerColor =
        if (look.surfaceColor.isSpecified) look.surfaceColor.copy(alpha = look.surfaceColor.alpha * look.surfaceAlpha)
        else if (isLightTheme) Color(0xFFFAFAFA).copy(look.surfaceAlpha)
        else Color(0xFF121212).copy(look.surfaceAlpha)

    val tabsBackdrop = rememberLayerBackdrop()

    BoxWithConstraints(
        modifier,
        contentAlignment = Alignment.CenterStart
    ) {
        val density = LocalDensity.current
        val tabWidth = with(density) {
            (constraints.maxWidth.toFloat() - innerPadding.toPx() * 2f) / tabsCount
        }

        val offsetAnimation = remember { Animatable(0f) }
        val panelOffset by remember(density) {
            derivedStateOf {
                val fraction = (offsetAnimation.value / constraints.maxWidth).fastCoerceIn(-1f, 1f)
                with(density) {
                    4f.dp.toPx() * fraction.sign * EaseOut.transform(abs(fraction))
                }
            }
        }

        val isLtr = LocalLayoutDirection.current == LayoutDirection.Ltr
        val animationScope = rememberCoroutineScope()
        val tapCallback by rememberUpdatedState(onSelectedTabTap)
        val dragDistance = remember { floatArrayOf(0f) }
        val tapSlop = with(density) { 8f.dp.toPx() }
        var currentIndex by remember(selectedTabIndex) {
            mutableIntStateOf(selectedTabIndex())
        }
        val dampedDragAnimation = remember(animationScope, pressScale) {
            DampedDragAnimation(
                animationScope = animationScope,
                initialValue = selectedTabIndex().toFloat(),
                valueRange = 0f..(tabsCount - 1).toFloat(),
                visibilityThreshold = 0.001f,
                initialScale = 1f,
                pressedScale = pressScale,
                onDragStarted = { dragDistance[0] = 0f },
                onDragStopped = {
                    val targetIndex = targetValue.fastRoundToInt().fastCoerceIn(0, tabsCount - 1)
                    if (dragDistance[0] < tapSlop) tapCallback?.invoke(targetIndex)
                    currentIndex = targetIndex
                    animateToValue(targetIndex.toFloat())
                    animationScope.launch {
                        offsetAnimation.animateTo(
                            0f,
                            spring(1f, 300f, 0.5f)
                        )
                    }
                },
                onDrag = { _, dragAmount ->
                    dragDistance[0] += abs(dragAmount.x) + abs(dragAmount.y)
                    updateValue(
                        (targetValue + dragAmount.x / tabWidth * if (isLtr) 1f else -1f)
                            .fastCoerceIn(0f, (tabsCount - 1).toFloat())
                    )
                    animationScope.launch {
                        offsetAnimation.snapTo(offsetAnimation.value + dragAmount.x)
                    }
                }
            )
        }
        LaunchedEffect(selectedTabIndex) {
            snapshotFlow { selectedTabIndex() }
                .collectLatest { index ->
                    currentIndex = index
                }
        }
        LaunchedEffect(dampedDragAnimation) {
            snapshotFlow { currentIndex }
                .drop(1)
                .collectLatest { index ->
                    dampedDragAnimation.animateToValue(index.toFloat())
                    onTabSelected(index)
                }
        }

        val glowStrength by rememberUpdatedState(look.glowStrength)
        val glowSize by rememberUpdatedState(look.glowSize)
        val interactiveHighlight = remember(animationScope) {
            InteractiveHighlight(
                animationScope = animationScope,
                glowStrength = { glowStrength },
                glowSize = { glowSize },
                position = { size, offset ->
                    Offset(
                        if (isLtr) (dampedDragAnimation.value + 0.5f) * tabWidth + panelOffset
                        else size.width - (dampedDragAnimation.value + 0.5f) * tabWidth + panelOffset,
                        size.height / 2f
                    )
                }
            )
        }

        Row(
            Modifier
                .graphicsLayer {
                    translationX = panelOffset
                }
                .drawBackdrop(
                    backdrop = backdrop,
                    shape = { barShape ?: Capsule() },
                    effects = {
                        val shared = look.barEffects
                        if (shared != null) {
                            shared(1f)
                        } else {
                            // First: it scales the blur and lens sizes below.
                            renderScale = look.renderScale
                            smoothDownscale = look.smoothDownscale
                            if (look.vibrancy) vibrancy()
                            blur(look.blur.toPx())
                            lens(
                                look.lensHeight.toPx(),
                                look.lensAmount.toPx(),
                                chromaticAberration = look.chromatic
                            )
                        }
                    },
                    highlight = {
                        if (look.useBarHighlight) look.barHighlight else Highlight.Default.copy(alpha = look.highlightAlpha)
                    },
                    shadow = {
                        val shared = look.barShadow
                        if (shared != null) shared() else Shadow(alpha = look.shadowAlpha)
                    },
                    innerShadow = {
                        val shared = look.barInnerShadow
                        if (shared != null) {
                            shared()
                        } else {
                            InnerShadow(
                                radius = look.innerShadowRadius,
                                alpha = look.innerShadowAlpha
                            )
                        }
                    },
                    layerBlock = {
                        val progress = dampedDragAnimation.pressProgress
                        val scale = lerp(1f, 1f + 16f.dp.toPx() / size.width, progress)
                        scaleX = scale
                        scaleY = scale
                    },
                    onDrawSurface = { drawRect(containerColor) }
                )
                .then(interactiveHighlight.modifier)
                .height(barHeight)
                .fillMaxWidth()
                .padding(innerPadding)
                // The pill draws the accent icon itself, so leave out the plain icon under it.
                .drawWithContent {
                    val width = size.width / tabsCount
                    val start = dampedDragAnimation.value * width
                    val left = if (isLtr) start else size.width - start - width
                    clipRect(left, 0f, left + width, size.height, ClipOp.Difference) {
                        this@drawWithContent.drawContent()
                    }
                },
            verticalAlignment = Alignment.CenterVertically,
            content = content
        )

        // The page behind the pill only shows while it is held: at rest the pill is a flat colour.
        val fadeByPress: DrawScope.(DrawScope.() -> Unit) -> Unit = remember(dampedDragAnimation) {
            { draw -> drawWithAlpha(dampedDragAnimation.pressProgress, draw) }
        }
        val pageWhileHeld = rememberBackdrop(backdrop, fadeByPress)

        CompositionLocalProvider(
            LocalLiquidBottomTabScale provides {
                lerp(1f, 1.2f, dampedDragAnimation.pressProgress)
            }
        ) {
            Row(
                Modifier
                    .clearAndSetSemantics {}
                    .alpha(0f)
                    .layerBackdrop(tabsBackdrop)
                    .graphicsLayer {
                        translationX = panelOffset
                    }
                    .drawBackdrop(
                        backdrop = pageWhileHeld,
                        shape = { indicatorShape ?: barShape ?: Capsule() },
                        effects = {
                            val progress = dampedDragAnimation.pressProgress
                            val shared = look.barEffects
                            if (shared != null) {
                                shared(progress)
                            } else {
                                renderScale = look.renderScale
                                smoothDownscale = look.smoothDownscale
                                if (look.vibrancy) vibrancy()
                                blur(look.blur.toPx())
                                lens(
                                    look.lensHeight.toPx() * progress,
                                    look.lensAmount.toPx() * progress
                                )
                            }
                        },
                        highlight = {
                            val progress = dampedDragAnimation.pressProgress
                            Highlight.Default.copy(alpha = progress)
                        },
                        shadow = { Shadow(alpha = dampedDragAnimation.pressProgress) },
                        onDrawSurface = { drawRect(containerColor, alpha = dampedDragAnimation.pressProgress) }
                    )
                    .then(interactiveHighlight.modifier)
                    .height(indicatorHeight)
                    .fillMaxWidth()
                    .padding(horizontal = innerPadding)
                    .graphicsLayer(colorFilter = ColorFilter.tint(accent)),
                verticalAlignment = Alignment.CenterVertically,
                content = content
            )
        }

        Box(
            Modifier
                .padding(horizontal = innerPadding)
                .graphicsLayer {
                    translationX =
                        if (isLtr) dampedDragAnimation.value * tabWidth + panelOffset
                        else size.width - (dampedDragAnimation.value + 1f) * tabWidth + panelOffset
                }
                .then(interactiveHighlight.gestureModifier)
                .then(dampedDragAnimation.modifier)
                .drawBackdrop(
                    backdrop = rememberCombinedBackdrop(pageWhileHeld, tabsBackdrop),
                    shape = { indicatorShape ?: Capsule() },
                    effects = {
                        val progress = dampedDragAnimation.pressProgress
                        lens(
                            look.bubbleLensHeight.toPx() * progress,
                            look.bubbleLensAmount.toPx() * progress,
                            chromaticAberration = true
                        )
                    },
                    highlight = {
                        val progress = dampedDragAnimation.pressProgress
                        Highlight.Default.copy(alpha = progress * look.shine)
                    },
                    shadow = {
                        val progress = dampedDragAnimation.pressProgress
                        Shadow(alpha = progress)
                    },
                    innerShadow = {
                        val progress = dampedDragAnimation.pressProgress
                        InnerShadow(
                            radius = 8f.dp * progress,
                            alpha = progress
                        )
                    },
                    layerBlock = {
                        scaleX = dampedDragAnimation.scaleX
                        scaleY = dampedDragAnimation.scaleY
                        val velocity = dampedDragAnimation.velocity / 10f
                        scaleX /= 1f - (velocity * 0.75f).fastCoerceIn(-0.2f, 0.2f)
                        scaleY *= 1f - (velocity * 0.25f).fastCoerceIn(-0.2f, 0.2f)
                    },
                    onDrawSurface = {
                        val progress = dampedDragAnimation.pressProgress
                        drawRect(
                            if (isLightTheme) Color.Black.copy(look.bubbleTint)
                            else Color.White.copy(look.bubbleTint),
                            alpha = 1f - progress
                        )
                        drawRect(Color.Black.copy(alpha = 0.03f * progress))
                    }
                )
                .height(indicatorHeight)
                .fillMaxWidth(1f / tabsCount)
        )
    }
}

private fun DrawScope.drawWithAlpha(alpha: Float, draw: DrawScope.() -> Unit) {
    if (alpha <= 0f) return
    if (alpha >= 1f) {
        draw()
        return
    }
    drawIntoCanvas { canvas ->
        // Wider than the layer, so blur and lens padding are included.
        val bounds: Rect = size.toRect().inflate(size.maxDimension)
        canvas.saveLayer(bounds, Paint().apply { this.alpha = alpha })
        draw()
        canvas.restore()
    }
}
