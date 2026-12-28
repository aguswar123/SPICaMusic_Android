package me.spica27.spicamusic.addons.materialglass

import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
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
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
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
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import me.spica27.spicamusic.R
import me.spica27.spicamusic.addons.icons.Icon
import me.spica27.spicamusic.addons.icons.painterResource

private const val MaxItems = 4
private const val PressScale = 1.12f

// Back budding out and merging home take the same time at 100% animation speed.
private const val BackMillis = 500
private val BackEasing = CubicBezierEasing(0.4f, 0f, 0.2f, 1f)

// The same ease with a very small bounce at the end, for the way out only.
private val BackOutEasing = CubicBezierEasing(0.4f, 0f, 0.2f, 1.2f)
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
    val speed = value(FabOpt.AnimSpeed) / 100f
    val backMillis = (BackMillis / speed).toInt()
    val density = LocalDensity.current

    var open by remember { mutableStateOf(false) }
    val bubbles = remember { List(MaxItems) { Animatable(0f) } }
    // The glass only grows to menu size while bubbles are out.
    val menuShown by remember { derivedStateOf { bubbles.any { it.value > 0f } } }
    val live = open || menuShown
    // Taken when the menu opens: a page change while it closes must not move or swap it.
    var openItems by remember { mutableStateOf(items) }
    var openedWithBack by remember { mutableStateOf(showBack) }
    // Nearest to the button first.
    val menu = (if (live) openItems else items).takeLast(MaxItems).reversed()
    val widths = menu.map { (_, title) ->
        val fixed = value(FabOpt.ItemWidth)
        if (fixed > FabOpt.ItemWidth.min) {
            fixed.dp
        } else {
            val text = with(density) { measurer.measure(title, labelStyle).size.width.toDp() }
            40.dp + bubbleIcon + 8.dp + text + 2.dp
        }
    }

    // Another page means another set of items.
    LaunchedEffect(items, showBack) { open = false }
    BackHandler(enabled = open) { open = false }

    // A bubble tapped on home turns into the back button.
    var chosen by remember { mutableIntStateOf(-1) }
    val morph = remember { Animatable(0f) }
    val backShown by rememberUpdatedState(showBack)
    LaunchedEffect(chosen) {
        val picked = chosen
        if (picked < 0) return@LaunchedEffect
        val navigated = withTimeoutOrNull(300L) { snapshotFlow { backShown }.first { it } } != null
        if (navigated) {
            morph.animateTo(1f, tween(backMillis, easing = BackEasing))
            bubbles[picked].snapTo(0f)
            morph.snapTo(0f)
        } else {
            // It didn't open a page: close like the others.
            bubbles[picked].animateTo(0f, spring(stiffness = 70f * speed * speed, visibilityThreshold = 0.0005f))
        }
        chosen = -1
    }

    val split = remember { Animatable(if (showBack) 1f else 0f) }
    LaunchedEffect(showBack) {
        split.animateTo(
            if (showBack) 1f else 0f,
            tween(backMillis, easing = if (showBack) BackOutEasing else BackEasing),
        )
    }
    LaunchedEffect(open) {
        val target = if (open) 1f else 0f
        bubbles.forEachIndexed { index, bubble ->
            // The tapped bubble is moved by the morph instead.
            if (!open && index == chosen) return@forEachIndexed
            launch {
                delay((40L * (if (open) index else MaxItems - 1 - index) / speed).toLong())
                bubble.animateTo(
                    target,
                    spring(
                        dampingRatio = if (open) Spring.DampingRatioLowBouncy else Spring.DampingRatioNoBouncy,
                        stiffness = 70f * speed * speed,
                        visibilityThreshold = 0.0005f,
                    ),
                )
            }
        }
    }
    val backSource = remember { MutableInteractionSource() }
    val menuSource = remember { MutableInteractionSource() }
    val backHeld by backSource.collectIsPressedAsState()
    val menuHeld by menuSource.collectIsPressedAsState()
    val bounce = spring<Float>(dampingRatio = 0.45f, stiffness = 500f)
    val backScale = animateFloatAsState(if (backHeld) PressScale else 1f, bounce, label = "back")
    val menuScale = animateFloatAsState(if (menuHeld) PressScale else 1f, bounce, label = "menu")

    val step = size + spacing
    // Bubbles line up with where the menu button was when they opened.
    val anchor = if (if (live) openedWithBack else showBack) step else 0.dp
    val expanded = live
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
            // Stronger late in the move, so the neck stretches longer before it lets go.
            val travel = size.toPx() * (4f * t * (1f - t)) * (0.7f + 0.8f * t)
            val morphing = chosen >= 0 && showBack
            buildList {
                add(button(menuX, menuScale.value, travel))
                if (t > 0f && !morphing) add(button(backX, backScale.value, travel))
                menu.indices.forEach { index ->
                    val e = bubbles[index].value.coerceAtLeast(0f)
                    if (e <= 0.02f) return@forEach
                    val m = if (morphing && index == chosen) morph.value.coerceIn(0f, 1f) else 0f
                    if (m > 0f) {
                        // From the bubble's resting place down into the back button.
                        fun mix(from: Float, to: Float) = from + (to - from) * m
                        val top = bubbleTop(index).toPx()
                        val half = size.toPx() / 2f
                        val rect = Rect(
                            mix((Room + anchor).toPx(), backX - half),
                            mix(top, y - half),
                            mix((Room + anchor + widths[index]).toPx(), backX + half),
                            mix(top + bubbleHeight.toPx(), y + half),
                        )
                        val round = mix(bubbleHeight.toPx() / 2f, radius.toPx())
                        add(GlassShape(rect, round, size.toPx() * 4f * m * (1f - m)))
                        return@forEach
                    }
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
                                val m = if (index == chosen) morph.value.coerceIn(0f, 1f) else 0f
                                val drop = (buttonTop + size / 2 - bubbleTop(index) - bubbleHeight / 2).toPx()
                                translationY = drop * (1f - e) + drop * m
                                translationX = (size / 2 - widths[index] / 2).toPx() * m
                                alpha = ((e - 0.8f) / 0.2f).coerceIn(0f, 1f) * (1f - m * 3f).coerceIn(0f, 1f)
                            }
                            .clip(CircleShape)
                            .clickable(enabled = open) {
                                // Settings opens a page, so on home its bubble can become "back".
                                if (!showBack && id == "settings") chosen = index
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
                            "library_songs" -> Icons.Default.MusicNote
                            "library_albums" -> Icons.Default.Album
                            "library_artists" -> Icons.Default.Person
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
                    .clickable(interactionSource = menuSource, indication = null) {
                        if (chosen < 0) {
                            if (!open) {
                                openItems = items
                                openedWithBack = showBack
                            }
                            open = !open
                        }
                    },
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
                        // While a bubble is turning into back, the arrow arrives with it.
                        alpha = if (chosen >= 0 && showBack) {
                            ((morph.value - 0.4f) / 0.6f).coerceIn(0f, 1f)
                        } else {
                            t * t
                        }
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
