package me.spica27.spicamusic.addons.materialglass

import android.os.Build
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Radio
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import me.spica27.spicamusic.R
import kotlin.math.abs

private val Fab = 56.dp
private val Gap = 4.dp
private val FabGap = 8.dp
private val Room = 32.dp
private val TravelMerge = 60.dp
private const val CloseMergeScale = 0.4f
private const val StaggerMillis = 40L

// MaterialGlass's press growth and expansion springs.
private const val PressScale = 1.12f

private fun expansionSpec(opening: Boolean) = spring(
    dampingRatio = if (opening) Spring.DampingRatioLowBouncy else Spring.DampingRatioNoBouncy,
    stiffness = Spring.StiffnessVeryLow,
    visibilityThreshold = 0.0001f,
)

// Nearest to the button first. Widths are fixed for this demo.
private val Items = listOf(
    Triple(R.string.material_glass_item_theme, Icons.Default.Palette, 176.dp),
    Triple(R.string.material_glass_item_station, Icons.Default.Radio, 176.dp),
    Triple(R.string.material_glass_item_playlist, Icons.Default.MusicNote, 176.dp),
    Triple(R.string.material_glass_item_record, Icons.Default.Mic, 136.dp),
    Triple(R.string.material_glass_item_edit, Icons.Default.Edit, 116.dp),
    Triple(R.string.material_glass_item_share, Icons.Default.Share, 128.dp),
)

/** MaterialGlass FAB menu over the V2 port. A demo only: the items just close the menu. */
@Composable
fun MaterialGlassFabScreen() {
    val backdrop = rememberLayerBackdrop()
    DemoStage(backdrop) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            Text(
                stringResource(R.string.material_glass_needs_13),
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(16.dp),
            )
        } else {
            var open by rememberSaveable { mutableStateOf(false) }
            val items = remember { List(Items.size) { Animatable(if (open) 1f else 0f) } }
            // Eased, so tapping again mid-flight doesn't pop the shapes.
            val mergeScale = remember { Animatable(if (open) 1f else CloseMergeScale) }
            val turn = remember { Animatable(if (open) 1f else 0f) }
            LaunchedEffect(open) {
                val target = if (open) 1f else 0f
                launch { mergeScale.animateTo(if (open) 1f else CloseMergeScale) }
                launch { turn.animateTo(target, expansionSpec(open)) }
                items.forEachIndexed { index, item ->
                    // Only items still at their start wait their turn; a re-tap turns the rest at once.
                    val waiting = abs(item.value - (1f - target)) < 0.05f
                    launch {
                        if (waiting) delay(StaggerMillis * if (open) index else items.lastIndex - index)
                        item.animateTo(target, expansionSpec(open))
                    }
                }
            }

            val interaction = remember { MutableInteractionSource() }
            val press = remember { Animatable(0f) }
            LaunchedEffect(interaction) {
                var pressing: Job? = null
                interaction.interactions.collect { event ->
                    when (event) {
                        is PressInteraction.Press -> pressing = launch {
                            press.animateTo(1f, spring(dampingRatio = 0.7f, stiffness = 700f))
                        }

                        is PressInteraction.Release, is PressInteraction.Cancel -> {
                            val grow = pressing
                            launch {
                                // Let a quick tap finish growing before it springs back.
                                grow?.join()
                                press.animateTo(0f, spring(dampingRatio = 0.45f, stiffness = 300f))
                            }
                        }
                    }
                }
            }

            val width = 176.dp + Room * 2
            val height = Fab + FabGap + (Fab + Gap) * Items.size + Room * 2
            val right = width - Room
            val fabTop = height - Room - Fab
            fun restTop(index: Int) = fabTop - FabGap - Fab - (Fab + Gap) * index

            val pressing = rememberFabItemPress(Items.size)
            val haptics = LocalHapticFeedback.current

            // Each item's top and height with the presses applied, stacked up from the button.
            fun pressedSlots(): List<Pair<Dp, Dp>> {
                val (heights, gaps) = pressing.deltas((Fab * (PressScale - 1f)).value)
                var floor = fabTop - FabGap
                return List(Items.size) { i ->
                    val itemHeight = Fab + heights[i].dp
                    val top = floor - itemHeight
                    floor = top - (Gap + gaps[i].dp)
                    top to itemHeight
                }
            }

            val density = LocalDensity.current
            val shapes: () -> List<GlassShape> = {
                with(density) {
                    // Grows when pressed, toward the top and left like the original.
                    val grown = 1f + press.value * (PressScale - 1f)
                    val side = Fab.toPx() * grown
                    val corner = Offset(right.toPx(), (fabTop + Fab).toPx())
                    val fab = Rect(corner - Offset(side, side), Size(side, side))
                    val slots = pressedSlots()
                    buildList {
                        add(GlassShape(fab, 16.dp.toPx() * grown))
                        items.forEachIndexed { index, item ->
                            // Past 1 on the opening bounce, which flings the item a little higher.
                            val e = item.value.coerceAtLeast(0f)
                            val shrink = ((1f - e - 0.35f) / 0.65f).coerceIn(0f, 1f)
                            if (shrink >= 1f) return@forEachIndexed
                            val widen = ((e - 0.6f) / 0.4f).coerceIn(0f, 1f)
                            val scale = 1f - shrink
                            val held = pressing.press[index].value.coerceAtLeast(0f)
                            val w = (Fab.toPx() + (Items[index].third - Fab).toPx() * widen) *
                                (1f + held * (PressScale - 1f))
                            val (top, itemHeight) = slots[index]
                            val h = itemHeight.toPx()
                            val centerX = right.toPx() - w / 2f
                            val centerY = fabTop.toPx() + (top - fabTop).toPx() * e + h / 2f
                            val rect = Rect(
                                centerX - w * scale / 2f,
                                centerY - h * scale / 2f,
                                centerX + w * scale / 2f,
                                centerY + h * scale / 2f,
                            )
                            val merge = TravelMerge.toPx() * (4f * e * (1f - e)).coerceIn(0f, 1f) * mergeScale.value
                            // The pill squishes into a small-cornered rect while held.
                            val round = h / 2f
                            val radius = round + (16.dp.toPx() - round) * held.coerceAtMost(1f)
                            add(GlassShape(rect, radius * scale, merge))
                        }
                    }
                }
            }

            val tint = MaterialTheme.colorScheme.onSurface
            Box(
                Modifier
                    .align(Alignment.BottomEnd)
                    .padding(bottom = 48.dp)
                    .size(width, height)
                    .mergedGlass(backdrop, shapes),
            ) {
                Items.forEachIndexed { index, (label, icon, itemWidth) ->
                    Row(
                        modifier = Modifier
                            .offset(right - itemWidth, restTop(index))
                            .size(itemWidth, Fab)
                            .graphicsLayer {
                                val e = items[index].value.coerceAtLeast(0f)
                                val (top, itemHeight) = pressedSlots()[index]
                                // Stays centered in the glass as it grows and gets pushed.
                                val held = pressing.press[index].value.coerceAtLeast(0f)
                                translationX = -itemWidth.toPx() * held * (PressScale - 1f) / 2f
                                translationY = (fabTop - restTop(index)).toPx() * (1f - e) +
                                    ((top - restTop(index)) + (itemHeight - Fab) / 2).toPx() * e
                                alpha = ((e - 0.8f) / 0.2f).coerceIn(0f, 1f)
                            }
                            .semantics {
                                role = Role.Button
                                if (open) {
                                    onClick {
                                        open = false
                                        true
                                    }
                                }
                            }
                            // Press, or slide across the items and lift on the one you want.
                            .pointerInput(open) {
                                if (!open) return@pointerInput
                                fun hits(item: Int, at: Offset): Boolean {
                                    val top = restTop(item).toPx()
                                    return at.x >= (right - Items[item].third).toPx() && at.x <= right.toPx() &&
                                        at.y >= top - Gap.toPx() && at.y <= top + Fab.toPx() + Gap.toPx()
                                }
                                awaitEachGesture {
                                    val down = awaitFirstDown()
                                    down.consume()
                                    var held = index
                                    pressing.active = held
                                    try {
                                        while (true) {
                                            val change = awaitPointerEvent().changes
                                                .firstOrNull { it.id == down.id } ?: break
                                            if (!change.pressed) {
                                                // Demo only: choosing an item just closes the menu.
                                                if (held >= 0) open = false
                                                break
                                            }
                                            change.consume()
                                            val at = change.position +
                                                Offset((right - itemWidth).toPx(), restTop(index).toPx())
                                            val next = if (held >= 0 && hits(held, at)) {
                                                held
                                            } else {
                                                Items.indices.firstOrNull { hits(it, at) } ?: -1
                                            }
                                            if (next != held) {
                                                held = next
                                                pressing.active = next
                                                if (next >= 0) {
                                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                }
                                            }
                                        }
                                    } finally {
                                        pressing.active = -1
                                    }
                                }
                            },
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(icon, contentDescription = null, tint = tint)
                        Text(stringResource(label), color = tint, maxLines = 1)
                    }
                }
                Box(
                    Modifier
                        .offset(right - Fab, fabTop)
                        .size(Fab)
                        .clip(RoundedCornerShape(16.dp))
                        .clickable(interactionSource = interaction, indication = null) { open = !open },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Default.Add,
                        contentDescription = stringResource(R.string.material_glass_fab_title),
                        tint = tint,
                        modifier = Modifier.graphicsLayer {
                            // The bounce in turn makes the plus wiggle past the cross and settle.
                            rotationZ = 45f * turn.value
                            val grown = 1f + press.value * (PressScale - 1f)
                            scaleX = grown
                            scaleY = grown
                            translationX = -Fab.toPx() * (grown - 1f) / 2f
                            translationY = translationX
                        },
                    )
                }
            }
        }
    }
}
