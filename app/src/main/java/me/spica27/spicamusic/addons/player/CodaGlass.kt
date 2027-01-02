// SPDX-License-Identifier: AGPL-3.0-or-later
// Coda's glass: Liquid glass v2 as it is set, with a blur of its own, and its morphing menu.
package me.spica27.spicamusic.addons.player

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.LayerBackdrop
import com.kyant.backdrop.drawBackdrop
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import me.spica27.spicamusic.addons.colorfulx.LocalPlayerInk
import me.spica27.spicamusic.addons.icons.Icon
import me.spica27.spicamusic.addons.liquidglass.utils.GlassLook
import me.spica27.spicamusic.addons.mainscreen.GlassCard
import me.spica27.spicamusic.addons.mainscreen.GlassOpt
import me.spica27.spicamusic.addons.mainscreen.rememberGlassHighlightStyle
import me.spica27.spicamusic.addons.mainscreen.rememberGlassValues
import me.spica27.spicamusic.addons.materialglass.GlassShape
import me.spica27.spicamusic.addons.materialglass.mergedGlass
import kotlin.math.roundToInt

/** One piece of Liquid glass v2 over [backdrop]. */
@Composable
internal fun Modifier.codaGlass(
    backdrop: Backdrop,
    shape: Shape,
): Modifier {
    val values = rememberGlassValues(GlassOpt.entries.filter { it.group.card == GlassCard.Glass })
    val style = rememberGlassHighlightStyle()
    val blur = rememberCoda(CodaGlassBlur)
    val look = remember(values, style, blur) { GlassLook(values + (GlassOpt.BlurRadius to blur.toFloat()), style) }
    // Read while drawing, so a theme change always redraws the glass.
    val surface by rememberUpdatedState(MaterialTheme.colorScheme.surface)
    return drawBackdrop(
        backdrop = backdrop,
        shape = { shape },
        effects = { look.applyEffects(this) },
        highlight = { look.highlight() },
        shadow = { look.shadow() },
        innerShadow = { look.innerShadow() },
        onDrawSurface = { drawRect(surface.copy(alpha = surface.alpha * look.surfaceAlpha)) },
    )
}

/** What the menu button hands to the morphing menu, which is drawn over the whole page. */
internal class CodaFab {
    /** Set while the buttons are glass. */
    var glass by mutableStateOf<LayerBackdrop?>(null)
    var open by mutableStateOf(false)

    /** True while the menu draws the button itself. */
    var showing by mutableStateOf(false)

    /** The menu button, in the window. */
    var anchor by mutableStateOf(Rect.Zero)
    var entries by mutableStateOf(emptyList<CodaEntry>())
}

private val ItemWidth = 240.dp
private val ItemHeight = 48.dp
private val ItemGap = 8.dp
private val Room = 24.dp
private val TravelMerge = 60.dp

/** MaterialGlass's FAB menu, opening downward from the menu button. */
@Composable
internal fun CodaFabMenu(
    fab: CodaFab,
    modifier: Modifier = Modifier,
) {
    val backdrop = fab.glass
    val entries = fab.entries
    if (backdrop == null || entries.isEmpty()) {
        LaunchedEffect(Unit) {
            fab.open = false
            fab.showing = false
        }
        return
    }
    val items = remember(entries.size) { List(entries.size) { Animatable(0f) } }
    LaunchedEffect(fab.open, items) {
        if (fab.open) fab.showing = true
        val jobs =
            items.mapIndexed { index, item ->
                launch {
                    delay(40L * if (fab.open) index else items.lastIndex - index)
                    item.animateTo(
                        if (fab.open) 1f else 0f,
                        spring(
                            dampingRatio = if (fab.open) Spring.DampingRatioLowBouncy else Spring.DampingRatioNoBouncy,
                            stiffness = Spring.StiffnessLow,
                        ),
                    )
                }
            }
        jobs.forEach { it.join() }
        if (!fab.open) fab.showing = false
    }
    if (!fab.showing) return
    BackHandler(fab.open) { fab.open = false }
    val density = LocalDensity.current
    var origin by remember { mutableStateOf(Offset.Zero) }
    val ink = LocalPlayerInk.current
    val blur = rememberCoda(CodaGlassBlur).toFloat()
    Box(
        modifier
            .fillMaxSize()
            .onGloballyPositioned { origin = it.positionInRoot() }
            // A touch beside the menu closes it.
            .pointerInput(Unit) { detectTapGestures { fab.open = false } },
    ) {
        val button = fab.anchor.translate(-origin.x, -origin.y)
        with(density) {
            val room = Room.toPx()
            val width = ItemWidth.toPx() + room * 2f
            val height = button.height + (ItemHeight + ItemGap).toPx() * entries.size + ItemGap.toPx() + room * 2f
            val right = width - room

            fun restTop(index: Int) = room + button.height + ItemGap.toPx() + (ItemHeight + ItemGap).toPx() * index

            val shapes: () -> List<GlassShape> = {
                buildList {
                    val side = button.width
                    add(GlassShape(Rect(Offset(right - side, room), Size(side, button.height)), button.height / 2f))
                    items.forEachIndexed { index, item ->
                        val e = item.value.coerceAtLeast(0f)
                        val shrink = ((1f - e - 0.35f) / 0.65f).coerceIn(0f, 1f)
                        if (shrink >= 1f) return@forEachIndexed
                        val widen = ((e - 0.6f) / 0.4f).coerceIn(0f, 1f)
                        val scale = 1f - shrink
                        val h = ItemHeight.toPx()
                        val w = h + (ItemWidth.toPx() - h) * widen
                        val x = right - w / 2f
                        val y = room + (restTop(index) - room) * e + h / 2f
                        val merge = TravelMerge.toPx() * (4f * e * (1f - e)).coerceIn(0f, 1f) * (if (fab.open) 1f else 0.4f)
                        val rect = Rect(x - w * scale / 2f, y - h * scale / 2f, x + w * scale / 2f, y + h * scale / 2f)
                        add(GlassShape(rect, h / 2f * scale, merge))
                    }
                }
            }
            val left = button.right - right
            val top = button.top - room
            Box(
                Modifier
                    .offset { IntOffset(left.roundToInt(), top.roundToInt()) }
                    .size(width.toDp(), height.toDp())
                    .mergedGlass(backdrop, shapes, blur) { it },
            ) {
                entries.forEachIndexed { index, entry ->
                    Row(
                        Modifier
                            .offset { IntOffset(room.roundToInt(), restTop(index).roundToInt()) }
                            .size(ItemWidth, ItemHeight)
                            .graphicsLayer {
                                val e = items[index].value
                                translationY = (room - restTop(index)) * (1f - e)
                                alpha = ((e - 0.8f) / 0.2f).coerceIn(0f, 1f)
                            }.clip(CircleShape)
                            .clickable(enabled = fab.open) {
                                fab.open = false
                                entry.action()
                            }.padding(horizontal = 18.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        val icon = entry.icon ?: Icons.Rounded.Check.takeIf { entry.checked }
                        if (icon != null) Icon(icon, null, Modifier.size(20.dp), ink) else Box(Modifier.size(20.dp))
                        Text(entry.text, color = ink, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                Box(
                    Modifier
                        .offset { IntOffset((right - button.width).roundToInt(), room.roundToInt()) }
                        .size(button.width.toDp(), button.height.toDp())
                        .clip(CircleShape)
                        .clickable { fab.open = false },
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Filled.MoreHoriz, null, Modifier.size(24.dp), ink) }
            }
        }
    }
}
