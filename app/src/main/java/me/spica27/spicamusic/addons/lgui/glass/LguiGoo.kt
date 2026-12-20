package me.spica27.spicamusic.addons.lgui.glass

import android.graphics.Path as AndroidPath
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.fastCoerceAtMost
import androidx.compose.ui.util.lerp
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.drawPlainBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.colorControls
import com.kyant.backdrop.effects.opacity
import com.kyant.backdrop.effects.vibrancy
import com.kyant.shapes.Capsule
import me.spica27.spicamusic.addons.liquidglass.utils.InteractiveHighlight
import me.spica27.spicamusic.addons.liquidglass.utils.rememberGlassLook
import me.spica27.spicamusic.addons.mainscreen.GlassCard
import me.spica27.spicamusic.addons.mainscreen.GlassGroup
import me.spica27.spicamusic.addons.mainscreen.GlassOpt
import me.spica27.spicamusic.addons.mainscreen.rememberGlassValues
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.tanh

/*
 * Goo group: glass buttons that stick to each other when they get close.
 * Each button is a normal Liquid glass v2 pill (with refraction). When two neighbours come close
 * (or one is pressed or dragged towards the other) a neck is painted between them. The neck is
 * a lens-free Liquid glass v2 patch clipped to the goo shape, so it blurs and tints like the pills.
 */

private val ButtonOpts: List<GlassOpt> = GlassOpt.entries.filter { it.group == GlassGroup.ButtonGroup }
private val GlassLookOpts: List<GlassOpt> = GlassOpt.entries.filter { it.group.card == GlassCard.Glass }

/** Live layout and press state of one goo button. Positions are in the group's pixels. */
@Stable
internal class LguiGooPill {
    var coordinates: LayoutCoordinates? = null
    var bounds by mutableStateOf(Rect.Zero)
    private var scaleX by mutableFloatStateOf(1f)
    private var scaleY by mutableFloatStateOf(1f)
    private var shiftX by mutableFloatStateOf(0f)
    private var shiftY by mutableFloatStateOf(0f)
    var press by mutableFloatStateOf(0f)

    fun report(
        sx: Float,
        sy: Float,
        tx: Float,
        ty: Float,
        progress: Float,
    ) {
        if (abs(sx - scaleX) > 0.0005f) scaleX = sx
        if (abs(sy - scaleY) > 0.0005f) scaleY = sy
        if (abs(tx - shiftX) > 0.05f) shiftX = tx
        if (abs(ty - shiftY) > 0.05f) shiftY = ty
        if (abs(progress - press) > 0.002f) press = progress
    }

    /** The pill as painted: layout bounds with the press scale and drag shift applied. */
    fun painted(): Rect {
        val b = bounds
        val w = b.width * scaleX
        val h = b.height * scaleY
        val cx = b.center.x + shiftX
        val cy = b.center.y + shiftY
        return Rect(cx - w / 2f, cy - h / 2f, cx + w / 2f, cy + h / 2f)
    }
}

@Stable
internal class LguiGooRegistry {
    val pills = mutableStateListOf<LguiGooPill>()
    var coordinates: LayoutCoordinates? = null

    fun locate(pill: LguiGooPill) {
        val parent = coordinates?.takeIf { it.isAttached } ?: return
        val child = pill.coordinates?.takeIf { it.isAttached } ?: return
        pill.bounds = parent.localBoundingBoxOf(child, clipBounds = false)
    }

    fun locateAll() {
        pills.forEach { locate(it) }
    }
}

/** Buttons of a goo group are made with [GooButton]. */
@Stable
internal class LguiGooScope(
    private val registry: LguiGooRegistry,
    private val backdrop: Backdrop,
    private val supported: Boolean,
) {
    /**
     * A glass button that joins its neighbours. [contentPadding] is the side padding of the
     * content (use 0.dp with a fixed size for round icon buttons).
     */
    @Composable
    fun GooButton(
        onClick: () -> Unit,
        modifier: Modifier = Modifier,
        contentPadding: androidx.compose.ui.unit.Dp = 16.dp,
        content: @Composable RowScope.() -> Unit,
    ) {
        if (!supported) {
            Row(
                modifier
                    .heightIn(min = 48.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .clickable(onClick = onClick)
                    .padding(horizontal = contentPadding),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically,
                content = content,
            )
            return
        }
        val pill = remember(registry) { LguiGooPill() }
        DisposableEffect(registry, pill) {
            registry.pills.add(pill)
            onDispose { registry.pills.remove(pill) }
        }
        val animationScope = rememberCoroutineScope()
        val look = rememberGlassLook()
        val options = rememberGlassValues(ButtonOpts)
        val interactive = (options[GlassOpt.ButtonInteractive] ?: GlassOpt.ButtonInteractive.default) >= 0.5f
        val pressGrow = options[GlassOpt.ButtonPressGrow] ?: GlassOpt.ButtonPressGrow.default
        val surface = MaterialTheme.colorScheme.surface
        val interactiveHighlight = remember(animationScope) { InteractiveHighlight(animationScope = animationScope) }

        // Same drawing as the Liquid glass v2 button; it also reports its live scale and shift.
        Row(
            modifier
                .heightIn(min = 48.dp)
                .onGloballyPositioned {
                    pill.coordinates = it
                    registry.locate(pill)
                }.drawBackdrop(
                    backdrop = backdrop,
                    shape = { Capsule() },
                    effects = { look.applyEffects(this) },
                    highlight = { look.highlight() },
                    shadow = { look.shadow() },
                    innerShadow = { look.innerShadow() },
                    layerBlock =
                        if (interactive) {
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
                                pill.report(scaleX, scaleY, translationX, translationY, progress)
                            }
                        } else {
                            null
                        },
                    onDrawSurface = {
                        if (look.surfaceAlpha > 0f) {
                            drawRect(surface.copy(alpha = surface.alpha * look.surfaceAlpha))
                        }
                    },
                ).clickable(
                    interactionSource = null,
                    indication = if (interactive) null else LocalIndication.current,
                    role = Role.Button,
                    onClick = onClick,
                ).then(
                    if (interactive) {
                        Modifier.then(interactiveHighlight.modifier).then(interactiveHighlight.gestureModifier)
                    } else {
                        Modifier
                    },
                ),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                Modifier.padding(horizontal = contentPadding),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically,
                content = content,
            )
        }
    }
}

/**
 * A row of glass buttons that stick to each other. [spacing] is the gap between buttons.
 * Neighbours join when the gap gets smaller than 8dp (16dp while one is pressed); the closer
 * they are, the fatter the neck. Dragging a button towards its neighbour joins them too.
 */
@Composable
internal fun LguiGooGroup(
    backdrop: Backdrop,
    modifier: Modifier = Modifier,
    spacing: androidx.compose.ui.unit.Dp = 12.dp,
    content: @Composable LguiGooScope.() -> Unit,
) {
    val supported = android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU
    val registry = remember { LguiGooRegistry() }
    val scope = remember(registry, backdrop, supported) { LguiGooScope(registry, backdrop, supported) }
    Box(
        modifier.onGloballyPositioned {
            registry.coordinates = it
            registry.locateAll()
        },
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(spacing),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            scope.content()
        }
        if (supported) {
            GooNecks(registry, backdrop)
        }
    }
}

/** All necks of the group in one lens-free glass patch, clipped to the goo shape. */
@Composable
private fun androidx.compose.foundation.layout.BoxScope.GooNecks(
    registry: LguiGooRegistry,
    backdrop: Backdrop,
) {
    val density = LocalDensity.current.density
    val look = rememberGlassLook()
    val values = rememberGlassValues(GlassLookOpts)
    val surface = MaterialTheme.colorScheme.surface
    Box(
        Modifier
            .matchParentSize()
            .drawWithContent {
                val neck = computeNecks(registry, density)
                if (neck != null) {
                    clipPath(neck.asComposePath()) {
                        this@drawWithContent.drawContent()
                    }
                }
            }.drawPlainBackdrop(
                backdrop = backdrop,
                shape = { RectangleShape },
                effects = {
                    fun f(o: GlassOpt) = values[o] ?: o.default

                    fun pct(o: GlassOpt) = f(o) / 100f
                    if (f(GlassOpt.Vibrancy) >= 0.5f) vibrancy()
                    colorControls(pct(GlassOpt.Brightness), pct(GlassOpt.Contrast), pct(GlassOpt.Saturation))
                    val backdropAlpha = pct(GlassOpt.BackdropOpacity)
                    if (backdropAlpha < 1f) opacity(backdropAlpha)
                    blur(f(GlassOpt.BlurRadius).dp.toPx())
                },
                onDrawSurface = {
                    if (look.surfaceAlpha > 0f) {
                        drawRect(
                            surface.copy(alpha = surface.alpha * look.surfaceAlpha),
                            size = Size(size.width, size.height),
                        )
                    }
                },
            ),
    )
}

/** The neck path of all close neighbours, or null when none is joined. Reads live pill state. */
private fun computeNecks(
    registry: LguiGooRegistry,
    density: Float,
): AndroidPath? {
    val pills =
        registry.pills
            .filter { it.bounds.width > 0f && it.bounds.height > 0f }
            .sortedBy { it.painted().left }
    if (pills.size < 2) return null
    var combined: AndroidPath? = null
    for (i in 0 until pills.size - 1) {
        val pa = pills[i]
        val pb = pills[i + 1]
        val a = pa.painted()
        val b = pb.painted()
        val aligned = abs(a.center.y - b.center.y) < max(a.height, b.height) * 0.6f
        if (!aligned) continue
        val blend = (8f + 8f * max(pa.press, pb.press)) * density
        val neck = gooNeckPath(a, b, blend, 1.5f * density) ?: continue
        if (combined == null) combined = AndroidPath()
        combined.addPath(neck)
    }
    return combined
}
