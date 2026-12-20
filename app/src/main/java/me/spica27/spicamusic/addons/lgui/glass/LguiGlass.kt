package me.spica27.spicamusic.addons.lgui.glass

import android.os.Build
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.matchParentSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.shapes.Capsule
import me.spica27.spicamusic.addons.liquidglass.components.LiquidButton
import me.spica27.spicamusic.addons.liquidglass.utils.rememberGlassLook

/*
 * Glass parts of the Liquid glass UI section. Every glass surface is drawn with Liquid glass v2
 * (com.kyant.backdrop) and follows its settings. The LiquidGlassUI project is only a design
 * reference for sizes and behavior.
 */

private val ButtonHeight = 48.dp
private val ButtonPadding = 16.dp
private val ButtonSpacing = 8.dp
private val GroupGap = 8.dp

private fun glassSupported() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

/** A colorful picture for previews. The glass parts sample it. */
private fun DrawScope.drawStage() {
    drawRect(
        Brush.linearGradient(
            listOf(Color(0xFF3A1C71), Color(0xFFD76D77), Color(0xFFFFAF7B)),
            start = Offset.Zero,
            end = Offset(size.width, size.height),
        ),
    )
    val r = size.minDimension
    drawCircle(Color(0x6600E5FF), radius = r * 0.35f, center = Offset(size.width * 0.2f, size.height * 0.3f))
    drawCircle(Color(0x66FFEB3B), radius = r * 0.3f, center = Offset(size.width * 0.8f, size.height * 0.7f))
    for (i in 0..8) {
        drawRect(
            Color.White.copy(alpha = 0.10f),
            topLeft = Offset(0f, size.height * i / 9f),
            size = Size(size.width, 4.dp.toPx()),
        )
    }
}

/** A rounded picture with glass parts on top. [content] gets the backdrop that samples the picture. */
@Composable
internal fun LguiGlassStage(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.(Backdrop) -> Unit,
) {
    val backdrop = rememberLayerBackdrop()
    Box(modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp))) {
        Box(
            Modifier
                .matchParentSize()
                .layerBackdrop(backdrop)
                .drawBehind { drawStage() },
        )
        content(backdrop)
    }
}

/**
 * Glass button: the Liquid glass v2 button at the reference size (48dp high, 16dp side padding).
 * Press and drag effects come from Liquid glass v2 -> Button. Below Android 13 it is a plain pill.
 */
@Composable
internal fun LguiGlassButton(
    onClick: () -> Unit,
    backdrop: Backdrop,
    modifier: Modifier = Modifier,
    tint: Color = Color.Unspecified,
    enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit,
) {
    if (glassSupported()) {
        LiquidButton(
            onClick = if (enabled) onClick else ({}),
            backdrop = backdrop,
            modifier =
                modifier
                    .heightIn(min = ButtonHeight)
                    .alpha(if (enabled) 1f else 0.4f)
                    .then(if (enabled) Modifier else Modifier.semantics { disabled() }),
            isInteractive = if (enabled) null else false,
            tint = tint,
        ) {
            Row(
                Modifier.padding(horizontal = ButtonPadding),
                horizontalArrangement = Arrangement.spacedBy(ButtonSpacing, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically,
                content = content,
            )
        }
    } else {
        Row(
            modifier
                .heightIn(min = ButtonHeight)
                .alpha(if (enabled) 1f else 0.4f)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .clickable(enabled = enabled, onClick = onClick)
                .padding(horizontal = ButtonPadding),
            horizontalArrangement = Arrangement.spacedBy(ButtonSpacing, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
            content = content,
        )
    }
}

/** A round icon-only glass button (48dp). */
@Composable
internal fun LguiGlassIconButton(
    icon: ImageVector,
    description: String,
    onClick: () -> Unit,
    backdrop: Backdrop,
    modifier: Modifier = Modifier,
) {
    val tint = MaterialTheme.colorScheme.onSurface
    if (glassSupported()) {
        LiquidButton(
            onClick = onClick,
            backdrop = backdrop,
            modifier = modifier.size(ButtonHeight).semantics { contentDescription = description },
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(24.dp))
        }
    } else {
        Box(
            modifier
                .size(ButtonHeight)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .clickable(onClick = onClick)
                .semantics { contentDescription = description },
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(24.dp))
        }
    }
}

internal data class LguiGroupItem(
    val label: String,
    val icon: ImageVector? = null,
    /** Spoken name for an icon-only item. */
    val description: String? = null,
    val onClick: () -> Unit = {},
)

/**
 * A group of glass buttons. [merged] = false: separate buttons with a small gap.
 * [merged] = true: the gaps close and the buttons melt into one glass shape.
 * This is an approximation of the reference goo effect, built on Liquid glass v2:
 * the buttons cross-fade into one container capsule while the gap animates shut.
 */
@Composable
internal fun LguiGlassButtonGroup(
    items: List<LguiGroupItem>,
    backdrop: Backdrop,
    merged: Boolean,
    modifier: Modifier = Modifier,
) {
    val progress by animateFloatAsState(
        targetValue = if (merged) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.75f, stiffness = 300f),
        label = "lgui_group_merge",
    )
    val colors = MaterialTheme.colorScheme
    val look = rememberGlassLook()
    val gap: Dp = lerp(GroupGap, 0.dp, progress.coerceIn(0f, 1f))
    val surface = colors.surface
    val glass = glassSupported()
    Box(modifier.height(ButtonHeight)) {
        if (glass) {
            Box(
                Modifier
                    .matchParentSize()
                    .graphicsLayer { alpha = progress.coerceIn(0f, 1f) }
                    .drawBackdrop(
                        backdrop = backdrop,
                        shape = { Capsule() },
                        effects = { look.applyEffects(this) },
                        highlight = { look.highlight() },
                        shadow = { look.shadow() },
                        innerShadow = { look.innerShadow() },
                        onDrawSurface = {
                            if (look.surfaceAlpha > 0f) {
                                drawRect(surface.copy(alpha = surface.alpha * look.surfaceAlpha))
                            }
                        },
                    ),
            )
        }
        Row(
            Modifier.height(ButtonHeight),
            horizontalArrangement = Arrangement.spacedBy(gap),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            items.forEachIndexed { index, item ->
                Box(
                    Modifier
                        .height(ButtonHeight)
                        .widthIn(min = ButtonHeight)
                        .semantics(mergeDescendants = true) {
                            contentDescription = item.description ?: item.label
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    if (glass) {
                        // Own glass of this button. It fades out while the group melts together.
                        LiquidButton(
                            onClick = item.onClick,
                            backdrop = backdrop,
                            modifier =
                                Modifier
                                    .matchParentSize()
                                    .graphicsLayer { alpha = 1f - progress.coerceIn(0f, 1f) },
                        ) {}
                    } else {
                        Box(
                            Modifier
                                .matchParentSize()
                                .clip(CircleShape)
                                .background(colors.surfaceVariant)
                                .clickable(onClick = item.onClick),
                        )
                    }
                    if (index > 0) {
                        Box(
                            Modifier
                                .align(Alignment.CenterStart)
                                .size(width = 1.dp, height = 20.dp)
                                .background(colors.onSurface.copy(alpha = 0.18f * progress.coerceIn(0f, 1f))),
                        )
                    }
                    Row(
                        Modifier.padding(horizontal = ButtonPadding),
                        horizontalArrangement = Arrangement.spacedBy(ButtonSpacing),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (item.icon != null) {
                            Icon(
                                item.icon,
                                contentDescription = null,
                                tint = colors.onSurface,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                        if (item.label.isNotEmpty()) {
                            Text(item.label, color = colors.onSurface)
                        }
                    }
                }
            }
        }
    }
}
