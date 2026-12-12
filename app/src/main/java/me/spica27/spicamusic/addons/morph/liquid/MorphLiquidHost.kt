package me.spica27.spicamusic.addons.morph.liquid

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.colorControls
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import com.kyant.shapes.RoundedRectangle
import me.spica27.spicamusic.addons.mainscreen.GlassCard
import me.spica27.spicamusic.addons.mainscreen.GlassOpt
import me.spica27.spicamusic.addons.mainscreen.rememberGlassHighlightStyle
import me.spica27.spicamusic.addons.mainscreen.rememberGlassValues
import me.spica27.spicamusic.addons.morph.MorphSettings
import me.spica27.spicamusic.addons.morph.engine.content.GlassMenuContent
import me.spica27.spicamusic.addons.morph.rememberMorphSettingsStore
import me.spica27.spicamusic.addons.morph.toMenuStyle
import kotlin.math.max
import kotlin.math.min

/**
 * Stage 1 of Liquid morph: shows the open menu inside the app (Compose), so the Backdrop library
 * can blur the page behind it with the Liquid glass v2 values. No morph animation yet.
 * The rows are drawn by the original engine class [GlassMenuContent], so the layout settings apply.
 */
@Composable
fun MorphLiquidHost(morph: MorphLiquid) {
    if (!morph.rendererOn) return
    val request = morph.controller.request ?: return
    val density = LocalDensity.current
    val context = LocalContext.current
    val store = rememberMorphSettingsStore()
    val s by store.settings.collectAsStateWithLifecycle(initialValue = MorphSettings())
    val style = remember(s) { s.toMenuStyle() }
    val glassValues = rememberGlassValues(GlassOpt.entries.filter { it.group.card == GlassCard.Glass })
    val highlightStyle = rememberGlassHighlightStyle()
    val spec = remember(glassValues, highlightStyle) { MorphGlassSpec(glassValues, highlightStyle) }
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f

    var hostOrigin by remember { mutableStateOf(Offset.Zero) }
    var hostSize by remember { mutableStateOf(IntSize.Zero) }
    var scroll by remember(request) { mutableFloatStateOf(0f) }
    val content = remember(context, density.density) { GlassMenuContent(context, density.density) { null } }

    val margin = with(density) { 16.dp.toPx() }
    val gap = with(density) { 8.dp.toPx() }
    val topInset = WindowInsets.systemBars.getTop(density).toFloat()
    val bottomInset = WindowInsets.systemBars.getBottom(density).toFloat()

    val laidOut =
        remember(request, style, dark, s.menuWidth, hostSize) {
            content.dark = dark
            content.style = style
            content.setItems(request.items, s.menuWidth.takeIf { it >= 0f }, max(1f, hostSize.width - margin * 2f))
            true
        }

    Box(
        Modifier
            .fillMaxSize()
            .onGloballyPositioned {
                hostOrigin = it.positionInWindow()
                hostSize = it.size
            }.pointerInput(request) { detectTapGestures { morph.controller.close() } },
    ) {
        if (laidOut && hostSize.width > 0) {
            val menuW = content.width
            val room = hostSize.height - topInset - bottomInset - margin * 2f
            val menuH = min(content.height, max(room, 1f))
            val maxScroll = max(0f, content.height - menuH)
            val anchor = request.anchor.translate(-hostOrigin.x, -hostOrigin.y)
            val rawLeft = if (anchor.center.x > hostSize.width / 2f) anchor.right - menuW else anchor.left
            val left = rawLeft.coerceIn(margin, max(margin, hostSize.width - margin - menuW))
            val below = hostSize.height - bottomInset - margin - anchor.bottom - gap
            val above = anchor.top - gap - topInset - margin
            val rawTop = if (menuH <= below || below >= above) anchor.bottom + gap else anchor.top - gap - menuH
            val top = rawTop.coerceIn(topInset + margin, max(topInset + margin, hostSize.height - bottomInset - margin - menuH))

            val shape = remember(style.cornerRadius) { RoundedRectangle(style.cornerRadius.dp) }
            val surface = if (dark) Color(0xFF1C1C1E) else Color.White
            val glassModifier =
                if (morph.liquidOn) {
                    Modifier.drawBackdrop(
                        backdrop = morph.backdrop,
                        shape = { shape },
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
                        .clip(shape)
                        .background(if (dark) Color(0xFF262626) else Color(0xFFEEEEEE))
                        .border(1.dp, Color.White.copy(alpha = if (dark) 0.10f else 0.0f), shape)
                }
            Box(
                Modifier
                    .offset { IntOffset(left.toInt(), top.toInt()) }
                    .size(with(density) { menuW.toDp() }, with(density) { menuH.toDp() })
                    .then(glassModifier)
                    .pointerInput(content, maxScroll) {
                        detectVerticalDragGestures { _, dy -> scroll = (scroll - dy).coerceIn(0f, maxScroll) }
                    }.pointerInput(content, request) {
                        detectTapGestures { at ->
                            val row = content.rowAt(at.x, at.y + scroll)
                            if (row != null) {
                                request.onSelect(row.item.id)
                                if (!row.item.keepOpen) morph.controller.close()
                            }
                        }
                    },
            ) {
                Canvas(Modifier.fillMaxSize()) {
                    drawIntoCanvas { canvas ->
                        val native = canvas.nativeCanvas
                        native.save()
                        native.clipRect(0f, 0f, size.width, size.height)
                        content.draw(native, scroll)
                        native.restore()
                    }
                }
            }
        }
    }
}
