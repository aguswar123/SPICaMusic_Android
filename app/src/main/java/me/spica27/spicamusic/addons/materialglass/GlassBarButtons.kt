package me.spica27.spicamusic.addons.materialglass

import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kyant.backdrop.Backdrop
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import me.spica27.spicamusic.R
import me.spica27.spicamusic.addons.icons.Icon
import me.spica27.spicamusic.addons.icons.painterResource

private const val MaxItems = 4
private const val PressScale = 1.12f
private val Room = 24.dp
private val MenuGap = 8.dp

/**
 * The menu button, with a back button that beads out of it when [showBack] is true.
 * [items] are (id, title) pairs that rise from the menu button as glass bubbles.
 */
@Composable
internal fun GlassBarButtons(
    backdrop: Backdrop,
    size: Dp,
    radius: Dp,
    iconSize: Dp,
    spacing: Dp,
    showBack: Boolean,
    @DrawableRes backIcon: Int,
    @DrawableRes menuIcon: Int,
    items: List<Pair<String, String>>,
    onBack: () -> Unit,
    onSelect: (String) -> Unit,
) {
    val values = rememberFabValues()
    fun value(opt: FabOpt) = values[opt] ?: opt.default
    val bubbleHeight = value(FabOpt.ItemHeight).dp
    val bubbleGap = value(FabOpt.ItemGap).dp
    val bubbleIcon = value(FabOpt.IconSize).dp
    val labelStyle = MaterialTheme.typography.bodyLarge.copy(fontSize = value(FabOpt.TextSize).sp)
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current

    // Nearest to the button first.
    val menu = items.takeLast(MaxItems).reversed()
    val widths = menu.map { (_, title) ->
        val fixed = value(FabOpt.ItemWidth)
        if (fixed > FabOpt.ItemWidth.min) {
            fixed.dp
        } else {
            val text = with(density) { measurer.measure(title, labelStyle).size.width.toDp() }
            40.dp + bubbleIcon + 8.dp + text + 2.dp
        }
    }

    var open by remember { mutableStateOf(false) }
    // Another page means another set of items.
    LaunchedEffect(items, showBack) { open = false }
    BackHandler(enabled = open) { open = false }

    val split = remember { Animatable(if (showBack) 1f else 0f) }
    LaunchedEffect(showBack) {
        split.animateTo(
            if (showBack) 1f else 0f,
            spring(dampingRatio = 0.75f, stiffness = 200f, visibilityThreshold = 0.0005f),
        )
    }
    val bubbles = remember { List(MaxItems) { Animatable(0f) } }
    LaunchedEffect(open) {
        val target = if (open) 1f else 0f
        bubbles.forEachIndexed { index, bubble ->
            launch {
                delay(40L * if (open) index else MaxItems - 1 - index)
                bubble.animateTo(
                    target,
                    spring(
                        dampingRatio = if (open) Spring.DampingRatioLowBouncy else Spring.DampingRatioNoBouncy,
                        stiffness = 120f,
                        visibilityThreshold = 0.0005f,
                    ),
                )
            }
        }
    }
    // The glass only grows to menu size while bubbles are out.
    val menuShown by remember { derivedStateOf { bubbles.any { it.value > 0f } } }

    val backSource = remember { MutableInteractionSource() }
    val menuSource = remember { MutableInteractionSource() }
    val backHeld by backSource.collectIsPressedAsState()
    val menuHeld by menuSource.collectIsPressedAsState()
    val bounce = spring<Float>(dampingRatio = 0.45f, stiffness = 500f)
    val backScale = animateFloatAsState(if (backHeld) PressScale else 1f, bounce, label = "back")
    val menuScale = animateFloatAsState(if (menuHeld) PressScale else 1f, bounce, label = "menu")

    val step = size + spacing
    // Bubbles line up with wherever the menu button is: at the left edge on home.
    val anchor = if (showBack) step else 0.dp
    val expanded = open || menuShown
    val widest = widths.maxOfOrNull { it.value }?.dp ?: 0.dp
    val rowWidth = step + size
    val nodeWidth = (if (expanded) maxOf(rowWidth, anchor + widest) else rowWidth) + Room * 2
    val menuHeight = if (expanded) MenuGap + (bubbleHeight + bubbleGap) * menu.size else 0.dp
    val nodeHeight = size + menuHeight + Room * 2
    val buttonTop = nodeHeight - Room - size
    fun bubbleTop(index: Int) = buttonTop - MenuGap - bubbleHeight - (bubbleHeight + bubbleGap) * index

    val shapes: () -> List<GlassShape> = {
        with(density) {
            val p = split.value
            val t = p.coerceIn(0f, 1f)
            val menuX = (Room + size / 2).toPx() + step.toPx() * p
            val backX = (Room + size / 2).toPx()
            val y = (buttonTop + size / 2).toPx()
            fun button(x: Float, scale: Float, merge: Float): GlassShape {
                val half = size.toPx() * scale / 2f
                return GlassShape(Rect(x - half, y - half, x + half, y + half), radius.toPx() * scale, merge)
            }
            // Merges only while the two are moving.
            val travel = size.toPx() * (4f * t * (1f - t))
            buildList {
                add(button(menuX, menuScale.value, travel))
                if (t > 0f) add(button(backX, backScale.value, travel))
                menu.indices.forEach { index ->
                    val e = bubbles[index].value.coerceAtLeast(0f)
                    if (e <= 0.02f) return@forEach
                    val widen = ((e - 0.5f) / 0.5f).coerceIn(0f, 1f)
                    val h = bubbleHeight.toPx()
                    val grow = (e / 0.4f).coerceAtMost(1f)
                    val w = h + (widths[index].toPx() - h) * widen
                    // From the menu button's center up to the left edge above it.
                    val left = menuX - h / 2f + ((Room + anchor).toPx() - (menuX - h / 2f)) * widen
                    val centerY = y + ((bubbleTop(index) + bubbleHeight / 2).toPx() - y) * e
                    val rect = Rect(Offset(left, centerY - h * grow / 2f), Size(w * grow, h * grow))
                    val merge = size.toPx() * (4f * e * (1f - e)).coerceIn(0f, 1f)
                    add(GlassShape(rect, h * grow / 2f, merge))
                }
            }
        }
    }

    val tint = MaterialTheme.colorScheme.onSurface
    val screen = LocalConfiguration.current
    Box(
        // Takes only the buttons' space in the bar; the glass and the menu draw around it.
        Modifier.layout { measurable, _ ->
            val placeable = measurable.measure(Constraints.fixed(nodeWidth.roundToPx(), nodeHeight.roundToPx()))
            val width = size.toPx() + step.toPx() * split.value.coerceIn(0f, 1f)
            layout(width.toInt(), size.roundToPx()) {
                placeable.place(-Room.roundToPx(), -buttonTop.roundToPx())
            }
        },
    ) {
        if (open) {
            // A tap anywhere else closes the menu.
            Box(
                Modifier
                    .layout { measurable, _ ->
                        val w = screen.screenWidthDp.dp.roundToPx()
                        val h = screen.screenHeightDp.dp.roundToPx()
                        val placeable = measurable.measure(Constraints.fixed(w * 2, h * 2))
                        layout(0, 0) { placeable.place(-w, -h) }
                    }
                    .clickable(interactionSource = null, indication = null) { open = false },
            )
        }
        // The open menu has its own opacity; the closed buttons follow V2's.
        val opacity: (Float) -> Float = { saved ->
            val out = (bubbles.maxOf { it.value } * 3f).coerceIn(0f, 1f)
            saved + (value(FabOpt.MenuOpacity) - saved) * out
        }
        Box(Modifier.size(nodeWidth, nodeHeight).mergedGlass(backdrop, shapes, opacity)) {
            if (menuShown) {
                menu.forEachIndexed { index, (id, title) ->
                    Row(
                        modifier = Modifier
                            .offset(Room + anchor, bubbleTop(index))
                            .size(widths[index], bubbleHeight)
                            .graphicsLayer {
                                val e = bubbles[index].value.coerceAtLeast(0f)
                                translationY = (buttonTop + size / 2 - bubbleTop(index) - bubbleHeight / 2).toPx() * (1f - e)
                                alpha = ((e - 0.8f) / 0.2f).coerceIn(0f, 1f)
                            }
                            .clip(CircleShape)
                            .clickable(enabled = open) {
                                open = false
                                onSelect(id)
                            }
                            .padding(horizontal = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val icon = when (id) {
                            "settings" -> Icons.Default.Settings
                            "artwork" -> Icons.Default.Image
                            "edit_view" -> Icons.Default.Edit
                            else -> Icons.Default.MoreHoriz
                        }
                        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(bubbleIcon))
                        Text(
                            title,
                            color = tint,
                            style = labelStyle,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                    }
                }
            }
            if (showBack) {
                Box(
                    Modifier
                        .offset(Room, buttonTop)
                        .size(size)
                        .clip(RoundedCornerShape(radius))
                        .clickable(interactionSource = backSource, indication = null) { onBack() },
                )
            }
            Box(
                Modifier
                    .offset(Room + anchor, buttonTop)
                    .size(size)
                    .clip(RoundedCornerShape(radius))
                    .clickable(interactionSource = menuSource, indication = null) { open = !open },
            )
            // The icons ride with their glass.
            Icon(
                painterResource(backIcon),
                contentDescription = stringResource(R.string.bbar_back),
                tint = tint,
                modifier = Modifier
                    .offset(Room + (size - iconSize) / 2, buttonTop + (size - iconSize) / 2)
                    .size(iconSize)
                    .graphicsLayer {
                        val t = split.value.coerceIn(0f, 1f)
                        alpha = t * t
                        scaleX = backScale.value
                        scaleY = backScale.value
                    },
            )
            Icon(
                painterResource(menuIcon),
                contentDescription = stringResource(R.string.bbar_menu),
                tint = tint,
                modifier = Modifier
                    .offset(Room + (size - iconSize) / 2, buttonTop + (size - iconSize) / 2)
                    .size(iconSize)
                    .graphicsLayer {
                        translationX = step.toPx() * split.value
                        scaleX = menuScale.value
                        scaleY = menuScale.value
                    },
            )
        }
    }
}
