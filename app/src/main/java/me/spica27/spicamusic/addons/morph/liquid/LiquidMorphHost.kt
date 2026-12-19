package me.spica27.spicamusic.addons.morph.liquid

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.systemBars
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.shapes.RoundedCornerStyle
import com.kyant.shapes.RoundedRectangle
import me.spica27.spicamusic.addons.liquidglass.utils.rememberGlassLook
import me.spica27.spicamusic.addons.mainscreen.GlassOpt
import me.spica27.spicamusic.addons.mainscreen.rememberGlassValues
import kotlin.math.max
import kotlin.math.roundToInt

private const val MaxFrameSeconds = 1f / 20f

/** Extra surface tint of the open menu (the rows need a calmer background than a small button). */
private const val MenuSurfaceExtra = 0.45f

/**
 * Liquid Morph host. It wraps the whole app: every Morph button opens its menu in the layer drawn
 * on top of everything. The app is recorded into its own backdrop only while a menu is opening or
 * open, and the menu glass is drawn from that backdrop with the Backdrop library.
 */
@Composable
internal fun LiquidMorphHost(
    modifier: Modifier,
    content: @Composable () -> Unit,
) {
    val state = remember { LiquidMorphState() }
    val hostBackdrop = rememberLayerBackdrop()
    val density = LocalDensity.current
    val context = LocalContext.current
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val systemBars = WindowInsets.systemBars
    val top = systemBars.getTop(density).toFloat()
    val bottom = systemBars.getBottom(density).toFloat()
    SideEffect {
        state.density = density.density
        state.context = context
        state.dark = dark
        state.insetTop = top
        state.insetBottom = bottom
    }
    val recording = state.session != null || state.warm
    Box(
        modifier.onGloballyPositioned {
            state.hostOrigin = it.positionInRoot()
            state.hostWidth = it.size.width
            state.hostHeight = it.size.height
        },
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .then(if (recording) Modifier.layerBackdrop(hostBackdrop) else Modifier),
        ) {
            CompositionLocalProvider(LocalLiquidMorph provides state) { content() }
        }
        val session = state.session
        if (session != null) {
            key(session) { MorphSessionLayer(state, session, hostBackdrop) }
        }
    }
}

@Composable
private fun MorphSessionLayer(
    state: LiquidMorphState,
    session: MorphSession,
    hostBackdrop: Backdrop,
) {
    val look = rememberGlassLook()
    val density = LocalDensity.current
    val haptics = LocalHapticFeedback.current
    val surface = MaterialTheme.colorScheme.surface
    val request = session.request
    val tintStrength =
        (rememberGlassValues(listOf(GlassOpt.ButtonTint))[GlassOpt.ButtonTint] ?: GlassOpt.ButtonTint.default) / 100f
    val buttonSurface = if (request.surfaceColor.isSpecified) request.surfaceColor else surface

    SideEffect { session.haptic = { haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove) } }
    BackHandler(enabled = session.expanded) { session.requestClose() }
    LaunchedEffect(session) {
        var last = withFrameNanos { it }
        while (true) {
            val now = withFrameNanos { it }
            val seconds = ((now - last) / 1_000_000_000f).coerceIn(0f, MaxFrameSeconds)
            last = now
            if (session.tick(seconds * session.speed)) {
                state.finish(session)
                break
            }
        }
    }

    Box(Modifier.fillMaxSize().morphTouch(session)) {
        // The menu shell. It is fully visible from the first frame, a small blob inside the button.
        Box(
            Modifier
                .placedAt(session) { session.shown }
                .drawBackdrop(
                    backdrop = hostBackdrop,
                    shape = {
                        session.frameTick
                        RoundedRectangle(with(density) { session.shellRadius().toDp() }, RoundedCornerStyle.Continuous)
                    },
                    effects = { look.applyEffects(this) },
                    highlight = { look.highlight() },
                    shadow = { look.shadow() },
                    innerShadow = { look.innerShadow() },
                    onDrawSurface = {
                        if (look.surfaceAlpha > 0f) {
                            drawRect(surface.copy(alpha = surface.alpha * look.surfaceAlpha))
                        }
                        session.frameTick
                        val extra = MenuSurfaceExtra * session.frame.contentProgress.coerceIn(0f, 1f)
                        if (extra > 0f) drawRect(surface.copy(alpha = extra))
                    },
                ),
        ) {
            Box(
                Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        session.frameTick
                        val frame = session.frame
                        alpha = frame.rowsOpacity.coerceIn(0f, 1f)
                        val blur = frame.contentBlur
                        renderEffect = if (blur > .01f) BlurEffect(blur, blur, TileMode.Decal) else null
                    }
                    .drawBehind {
                        session.frameTick
                        drawIntoCanvas { session.drawMenu(it.nativeCanvas) }
                    },
            )
        }

        // The button lobe: the same glass as the resting button, shrinking into the menu.
        Box(
            Modifier
                .placedAt(session) { session.lobe }
                .graphicsLayer {
                    session.frameTick
                    alpha = session.frame.sourceOpacity.coerceIn(0f, 1f)
                }
                .drawBackdrop(
                    backdrop = hostBackdrop,
                    shape = request.shape,
                    effects = { look.applyEffects(this) },
                    highlight = { look.highlight() },
                    shadow = { look.shadow() },
                    innerShadow = { look.innerShadow() },
                    onDrawSurface = {
                        if (request.tint.isSpecified) {
                            drawRect(request.tint, blendMode = BlendMode.Hue)
                            drawRect(request.tint.copy(alpha = tintStrength))
                        }
                        if (look.surfaceAlpha > 0f) {
                            drawRect(buttonSurface.copy(alpha = buttonSurface.alpha * look.surfaceAlpha))
                        }
                    },
                ),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                Modifier
                    .requiredSize(
                        with(density) { session.anchorWidth.toDp() },
                        with(density) { session.anchorHeight.toDp() },
                    )
                    .graphicsLayer {
                        session.frameTick
                        val frame = session.frame
                        val zoom = frame.sourceZoom
                        scaleX = session.lobe.width() / session.anchorWidth * zoom
                        scaleY = session.lobe.height() / session.anchorHeight * zoom
                        val blur = frame.sourceBlur
                        renderEffect = if (blur > .01f) BlurEffect(blur, blur, TileMode.Decal) else null
                    },
                contentAlignment = Alignment.Center,
            ) {
                request.lobeContent()
            }
        }
    }
}

/** Places a child at the rectangle [rect], read while laying out, so the motion never recomposes. */
private fun Modifier.placedAt(
    session: MorphSession,
    rect: () -> android.graphics.RectF,
): Modifier =
    layout { measurable, constraints ->
        session.frameTick
        val r = rect()
        val w = max(r.width().roundToInt(), 1)
        val h = max(r.height().roundToInt(), 1)
        val placeable = measurable.measure(Constraints.fixed(w, h))
        layout(constraints.maxWidth, constraints.maxHeight) {
            placeable.place(IntOffset(r.left.roundToInt(), r.top.roundToInt()))
        }
    }

/** While the menu is up it takes every touch: scroll, press plate, jelly, select, dismiss. */
private fun Modifier.morphTouch(session: MorphSession): Modifier =
    pointerInput(session) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            down.consume()
            session.onDown(down.position.x, down.position.y)
            while (true) {
                val event = awaitPointerEvent()
                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                change.consume()
                if (change.changedToUp()) {
                    session.onUp(change.position.x, change.position.y)
                    break
                } else if (!change.pressed) {
                    session.onCancel()
                    break
                } else {
                    session.onMove(change.position.x, change.position.y)
                }
            }
        }
    }
