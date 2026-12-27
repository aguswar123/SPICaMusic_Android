package me.spica27.spicamusic.addons.materialglass

import android.os.Build
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.statusBarsPadding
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
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import me.spica27.spicamusic.R
import me.spica27.spicamusic.addons.liquidglass.components.LiquidButton
import kotlin.math.abs

private val FabGap = 8.dp
private val Room = 32.dp
private val TravelMerge = 60.dp
private const val CloseMergeScale = 0.4f
private const val StaggerMillis = 40L

// MaterialGlass's press growth and expansion springs.
private const val PressScale = 1.12f

private fun expansionSpec(opening: Boolean, speed: Float) = spring(
    dampingRatio = if (opening) Spring.DampingRatioLowBouncy else Spring.DampingRatioNoBouncy,
    stiffness = Spring.StiffnessVeryLow * speed * speed,
    visibilityThreshold = 0.0001f,
)

// Nearest to the button first.
private val Items = listOf(
    R.string.material_glass_item_theme to Icons.Default.Palette,
    R.string.material_glass_item_station to Icons.Default.Radio,
    R.string.material_glass_item_playlist to Icons.Default.MusicNote,
    R.string.material_glass_item_record to Icons.Default.Mic,
    R.string.material_glass_item_edit to Icons.Default.Edit,
    R.string.material_glass_item_share to Icons.Default.Share,
)

private val SidePadding = 20.dp
private val IconSpacing = 8.dp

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
            val speed = rememberFabValues().getValue(FabOpt.AnimSpeed) / 100f
            LaunchedEffect(open) {
                val target = if (open) 1f else 0f
                launch { mergeScale.animateTo(if (open) 1f else CloseMergeScale) }
                launch { turn.animateTo(target, expansionSpec(open, speed)) }
                items.forEachIndexed { index, item ->
                    // Only items still at their start wait their turn; a re-tap turns the rest at once.
                    val waiting = abs(item.value - (1f - target)) < 0.05f
                    launch {
                        if (waiting) delay((StaggerMillis * (if (open) index else items.lastIndex - index) / speed).toLong())
                        item.animateTo(target, expansionSpec(open, speed))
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

            val values = rememberFabValues()
            fun value(opt: FabOpt) = values[opt] ?: opt.default
            val buttonSize = value(FabOpt.ButtonSize).dp
            val buttonRadius = value(FabOpt.ButtonRadius).dp.coerceAtMost(buttonSize / 2)
            val iconSize = value(FabOpt.IconSize).dp
            val bubbleHeight = value(FabOpt.ItemHeight).dp
            val gap = value(FabOpt.ItemGap).dp
            val labelStyle = MaterialTheme.typography.bodyLarge.copy(fontSize = value(FabOpt.TextSize).sp)
            val measurer = rememberTextMeasurer()
            val density = LocalDensity.current
            val widths = Items.map { (label, _) ->
                val text = stringResource(label)
                val width = value(FabOpt.ItemWidth)
                if (width > FabOpt.ItemWidth.min) {
                    width.dp
                } else {
                    val textWidth = with(density) { measurer.measure(text, labelStyle).size.width.toDp() }
                    // A little spare, so rounding never cuts the last letter.
                    SidePadding * 2 + iconSize + IconSpacing + textWidth + 2.dp
                }
            }

            val width = maxOf(widths.maxOf { it.value }.dp, buttonSize) + Room * 2
            val height = buttonSize + FabGap + (bubbleHeight + gap) * Items.size + Room * 2
            val right = width - Room
            val fabTop = height - Room - buttonSize
            fun restTop(index: Int) = fabTop - FabGap - bubbleHeight - (bubbleHeight + gap) * index

            val pressing = rememberFabItemPress(Items.size)
            val haptics = LocalHapticFeedback.current

            // Each item's top and height with the presses applied, stacked up from the button.
            fun pressedSlots(): List<Pair<Dp, Dp>> {
                val (heights, gaps) = pressing.deltas((bubbleHeight * (PressScale - 1f)).value)
                var floor = fabTop - FabGap
                return List(Items.size) { i ->
                    val itemHeight = bubbleHeight + heights[i].dp
                    val top = floor - itemHeight
                    floor = top - (gap + gaps[i].dp)
                    top to itemHeight
                }
            }

            val shapes: () -> List<GlassShape> = {
                with(density) {
                    // Grows when pressed, toward the top and left like the original.
                    val grown = 1f + press.value * (PressScale - 1f)
                    val side = buttonSize.toPx() * grown
                    val corner = Offset(right.toPx(), (fabTop + buttonSize).toPx())
                    val fab = Rect(corner - Offset(side, side), Size(side, side))
                    val slots = pressedSlots()
                    buildList {
                        add(GlassShape(fab, buttonRadius.toPx() * grown))
                        items.forEachIndexed { index, item ->
                            // Past 1 on the opening bounce, which flings the item a little higher.
                            val e = item.value.coerceAtLeast(0f)
                            val shrink = ((1f - e - 0.35f) / 0.65f).coerceIn(0f, 1f)
                            if (shrink >= 1f) return@forEachIndexed
                            val widen = ((e - 0.6f) / 0.4f).coerceIn(0f, 1f)
                            val scale = 1f - shrink
                            val held = pressing.press[index].value.coerceAtLeast(0f)
                            val w = (bubbleHeight.toPx() + (widths[index] - bubbleHeight).toPx() * widen) *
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
                            val radius = round + (h * 16f / 56f - round) * held.coerceAtMost(1f)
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
                    .mergedGlass(backdrop, shapes) { saved ->
                        val out = (items.maxOf { it.value } * 3f).coerceIn(0f, 1f)
                        saved + (value(FabOpt.MenuOpacity) - saved) * out
                    },
            ) {
                Items.forEachIndexed { index, (label, icon) ->
                    val itemWidth = widths[index]
                    Row(
                        modifier = Modifier
                            .offset(right - itemWidth, restTop(index))
                            .size(itemWidth, bubbleHeight)
                            .graphicsLayer {
                                val e = items[index].value.coerceAtLeast(0f)
                                val (top, itemHeight) = pressedSlots()[index]
                                // Stays centered in the glass as it grows and gets pushed.
                                val held = pressing.press[index].value.coerceAtLeast(0f)
                                translationX = -itemWidth.toPx() * held * (PressScale - 1f) / 2f
                                translationY = (fabTop - restTop(index)).toPx() * (1f - e) +
                                    ((top - restTop(index)) + (itemHeight - bubbleHeight) / 2).toPx() * e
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
                            .pointerInput(open, widths, bubbleHeight, gap, buttonSize) {
                                if (!open) return@pointerInput
                                fun hits(item: Int, at: Offset): Boolean {
                                    val top = restTop(item).toPx()
                                    return at.x >= (right - widths[item]).toPx() && at.x <= right.toPx() &&
                                        at.y >= top - gap.toPx() && at.y <= top + bubbleHeight.toPx() + gap.toPx()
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
                            }
                            // Keeps a narrow bubble's text off its round ends.
                            .padding(horizontal = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(IconSpacing, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(iconSize))
                        Text(
                            stringResource(label),
                            color = tint,
                            style = labelStyle,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                    }
                }
                Box(
                    Modifier
                        .offset(right - buttonSize, fabTop)
                        .size(buttonSize)
                        .clip(RoundedCornerShape(buttonRadius))
                        .clickable(interactionSource = interaction, indication = null) { open = !open },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Default.Add,
                        contentDescription = stringResource(R.string.material_glass_fab_title),
                        tint = tint,
                        modifier = Modifier.size(iconSize).graphicsLayer {
                            // The bounce in turn makes the plus wiggle past the cross and settle.
                            rotationZ = 45f * turn.value
                            val grown = 1f + press.value * (PressScale - 1f)
                            scaleX = grown
                            scaleY = grown
                            translationX = -buttonSize.toPx() * (grown - 1f) / 2f
                            translationY = translationX
                        },
                    )
                }
            }

            // Real Liquid Glass V2 pills at the same heights and sizes, to compare with the port.
            if (open) {
                Box(Modifier.align(Alignment.BottomStart).padding(bottom = 48.dp).size(width, height)) {
                    Items.forEachIndexed { index, (label, icon) ->
                        LiquidButton(
                            onClick = {},
                            backdrop = backdrop,
                            modifier = Modifier
                                .offset(8.dp, restTop(index))
                                .size(widths[index], bubbleHeight),
                        ) {
                            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(iconSize))
                            Text(stringResource(label), color = tint, style = labelStyle, maxLines = 1)
                        }
                    }
                }
            }

            var showSettings by rememberSaveable { mutableStateOf(false) }
            IconButton(
                onClick = { showSettings = !showSettings },
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(8.dp)
                    .background(MaterialTheme.colorScheme.surface, CircleShape),
            ) {
                Icon(Icons.Default.Tune, contentDescription = stringResource(R.string.material_glass_settings))
            }
            if (showSettings) {
                FabSettingsPanel(
                    values,
                    Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 64.dp),
                )
            }
        }
    }
}
