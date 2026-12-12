package me.spica27.spicamusic.addons.morph.liquid

import android.graphics.RectF
import android.os.Build
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.systemBars
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.colorControls
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import com.kyant.shapes.RoundedRectangle
import kotlinx.coroutines.flow.first
import me.spica27.spicamusic.addons.mainscreen.GlassCard
import me.spica27.spicamusic.addons.mainscreen.GlassOpt
import me.spica27.spicamusic.addons.mainscreen.rememberGlassHighlightStyle
import me.spica27.spicamusic.addons.mainscreen.rememberGlassValues
import me.spica27.spicamusic.addons.morph.MorphSettings
import me.spica27.spicamusic.addons.morph.engine.content.GlassMenuContent
import me.spica27.spicamusic.addons.morph.engine.motion.GlassMorphTuning
import me.spica27.spicamusic.addons.morph.rememberMorphSettingsStore
import me.spica27.spicamusic.addons.morph.toMenuStyle
import me.spica27.spicamusic.addons.morph.toTriggerConfig
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** Where the open menu rests (window pixels inside the host). */
private class Placement(
    val left: Float,
    val top: Float,
    val width: Float,
    val height: Float,
    val maxScroll: Float,
)

/**
 * Liquid morph, stage 2: the open menu is drawn inside the app (Compose) so the Backdrop library can
 * blur the page behind it with the Liquid glass v2 values. It morphs out of its button with the
 * original engine motion ([MorphLiquidAnim]) and closes with the absorb animation.
 * Not ported yet: the blobby neck between button and menu, finger scrubbing, jelly (stage 3).
 */
@Composable
fun MorphLiquidHost(morph: MorphLiquid) {
    if (!morph.rendererOn) return
    val controller = morph.controller
    val request = controller.request ?: return
    val density = LocalDensity.current
    val context = LocalContext.current
    val store = rememberMorphSettingsStore()
    val s by store.settings.collectAsStateWithLifecycle(initialValue = MorphSettings())
    val speed by rememberUpdatedState(s.speed)
    val style = remember(s) { s.toMenuStyle() }
    val glassValues = rememberGlassValues(GlassOpt.entries.filter { it.group.card == GlassCard.Glass })
    val highlightStyle = rememberGlassHighlightStyle()
    val spec = remember(glassValues, highlightStyle) { MorphGlassSpec(glassValues, highlightStyle) }
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f

    var hostOrigin by remember { mutableStateOf(Offset.Zero) }
    var hostSize by remember { mutableStateOf(IntSize.Zero) }
    var scroll by remember(request) { mutableFloatStateOf(0f) }
    val content = remember(context, density.density) { GlassMenuContent(context, density.density) { null } }

    val ready = hostSize.width > 0 && hostSize.height > 0
    val topInset = WindowInsets.systemBars.getTop(density).toFloat()
    val bottomInset = WindowInsets.systemBars.getBottom(density).toFloat()
    val d = density.density

    // Same placement rules as the original session: the menu grows out of the button's own spot.
    val placement =
        remember(request, style, dark, s.menuWidth, s.alignment, hostSize, hostOrigin) {
            if (!ready) {
                null
            } else {
                val margin = 16f * d
                content.dark = dark
                content.style = style
                content.setItems(request.items, s.menuWidth.takeIf { it >= 0f }, max(1f, hostSize.width - margin * 2f))
                val a = request.anchor.translate(-hostOrigin.x, -hostOrigin.y)
                val top = topInset
                val bottom = hostSize.height - bottomInset
                val height = min(content.height, bottom - top - margin)
                val width = content.width
                val opensFromRight =
                    s.alignment == "end" || (s.alignment == "auto" && a.center.x > hostSize.width / 2f)
                val left =
                    when {
                        s.alignment == "center" -> a.center.x - width / 2f
                        opensFromRight -> a.right - width
                        else -> a.left
                    }.coerceIn(margin, max(hostSize.width - width - margin, margin))
                val roomBelow = bottom - a.top
                val roomAbove = a.bottom - top
                val opensAbove = roomBelow < height && roomAbove > roomBelow
                val menuTop =
                    (if (opensAbove) a.bottom - height else a.top).coerceIn(top, max(bottom - height, top))
                Placement(left, menuTop, width, height, max(content.height - height, 0f))
            }
        }

    val anim =
        remember(request, ready) {
            placement?.let { p ->
                val a = request.anchor.translate(-hostOrigin.x, -hostOrigin.y)
                val trigger = s.toTriggerConfig()
                MorphLiquidAnim(
                    density = d,
                    source = RectF(a.left, a.top, a.right, a.bottom),
                    target = RectF(p.left, p.top, p.left + p.width, p.top + p.height),
                    cornerRadius = style.cornerRadius * d,
                    tuning = GlassMorphTuning(trigger.shrink, trigger.absorb),
                )
            }
        }

    if (anim != null) {
        LaunchedEffect(anim) {
            var last = 0L
            while (true) {
                val now = withFrameNanos { it }
                val dt = if (last == 0L) 1f / 120f else ((now - last) / 1_000_000_000f).coerceIn(0f, 0.05f)
                last = now
                if (controller.closing && !anim.closing) anim.beginClose()
                val settled = anim.advance(dt * speed)
                controller.sourceOpacity = anim.sourceOpacity
                if (settled) {
                    if (anim.closing) {
                        controller.finish(request)
                        return@LaunchedEffect
                    }
                    anim.interactive = true
                    snapshotFlow { controller.closing }.first { it }
                    anim.beginClose()
                    last = 0L
                }
            }
        }
    }

    Box(
        Modifier
            .fillMaxSize()
            .onGloballyPositioned {
                hostOrigin = it.positionInWindow()
                hostSize = it.size
            }.pointerInput(request) { detectTapGestures { controller.close() } },
    ) {
        if (anim != null && placement != null) {
            val shape = { RoundedRectangle(with(density) { anim.radius().toDp() }) }
            val surface = if (dark) Color(0xFF1C1C1E) else Color.White
            val glassModifier =
                if (morph.liquidOn) {
                    Modifier.drawBackdrop(
                        backdrop = morph.backdrop,
                        shape = shape,
                        effects = {
                            if (spec.vibrancy) vibrancy()
                            colorControls(spec.brightness, spec.contrast, spec.saturation)
                            blur(spec.blurDp.dp.toPx())
                            lens(
                                spec.refractionHeightDp.dp.toPx(),
                                spec.refractionAmountDp.dp.toPx(),
                                spec.depthEffect,
                                spec.chromatic,
                            )
                        },
                        highlight = spec.highlight().let { h -> if (h == null) null else ({ h }) },
                        shadow = spec.shadow().let { sh -> if (sh == null) null else ({ sh }) },
                        innerShadow = spec.innerShadow().let { i -> if (i == null) null else ({ i }) },
                        onDrawSurface = { drawRect(surface.copy(alpha = spec.surfaceAlpha)) },
                    )
                } else {
                    // Liquid glass is off: Morph stays, the background is a plain fill.
                    Modifier
                        .clip(RoundedRectangle(style.cornerRadius.dp))
                        .background(if (dark) Color(0xFF262626) else Color(0xFFEEEEEE))
                        .border(1.dp, Color.White.copy(alpha = if (dark) 0.10f else 0.0f), RoundedRectangle(style.cornerRadius.dp))
                }
            Box(
                Modifier
                    // The shown rectangle changes every frame, so only layout and draw run (no recomposition).
                    .layout { measurable, constraints ->
                        anim.tick.intValue
                        val w = max(anim.shown.width().roundToInt(), 1)
                        val h = max(anim.shown.height().roundToInt(), 1)
                        val placeable = measurable.measure(Constraints.fixed(w, h))
                        layout(constraints.maxWidth, constraints.maxHeight) {
                            placeable.place(anim.shown.left.roundToInt(), anim.shown.top.roundToInt())
                        }
                    }.graphicsLayer {
                        anim.tick.intValue
                        alpha = anim.materialProgress
                    }.then(glassModifier)
                    .pointerInput(anim, placement) {
                        detectVerticalDragGestures { _, dy ->
                            if (anim.interactive) scroll = (scroll - dy).coerceIn(0f, placement.maxScroll)
                        }
                    }.pointerInput(anim, request) {
                        detectTapGestures { at ->
                            if (anim.interactive && !controller.closing) {
                                val row = content.rowAt(at.x, at.y + scroll)
                                if (row != null) {
                                    request.onSelect(row.item.id)
                                    if (!row.item.keepOpen) controller.close()
                                }
                            }
                        }
                    },
            ) {
                Canvas(
                    Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            anim.tick.intValue
                            alpha = anim.frame.rowsOpacity.coerceIn(0f, 1f)
                            val blurPx = anim.frame.contentBlur * s.menuMorphBlur
                            renderEffect =
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && blurPx > 0.01f) {
                                    BlurEffect(blurPx, blurPx, TileMode.Decal)
                                } else {
                                    null
                                }
                        },
                ) {
                    anim.tick.intValue
                    drawIntoCanvas { canvas ->
                        val native = canvas.nativeCanvas
                        val zoom = anim.frame.contentZoom
                        val sw = anim.shown.width()
                        val sh = anim.shown.height()
                        native.save()
                        native.clipRect(0f, 0f, size.width, size.height)
                        native.translate(sw * 0.5f * (1f - zoom), sh * 0.5f * (1f - zoom))
                        native.scale(sw / placement.width * zoom, sh / placement.height * zoom)
                        content.draw(native, scroll)
                        native.restore()
                    }
                }
            }
        }
    }
}
