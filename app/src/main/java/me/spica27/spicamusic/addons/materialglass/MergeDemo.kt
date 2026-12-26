package me.spica27.spicamusic.addons.materialglass

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.Backdrop

private val Main = 72.dp
private val Side = 56.dp
private val Gap = 8.dp
private val Room = 48.dp
private val TravelMerge = 60.dp

/** MaterialGlass motion: two buttons bead out of the middle one and merge only while moving. */
@Composable
internal fun MergeDemo(backdrop: Backdrop) {
    var open by rememberSaveable { mutableStateOf(false) }
    val progress = remember { Animatable(if (open) 1f else 0f) }
    LaunchedEffect(open) {
        progress.animateTo(
            if (open) 1f else 0f,
            // A small threshold, so the buttons don't jump the last pixels when the spring ends.
            spring(dampingRatio = 1f, stiffness = 90f, visibilityThreshold = 0.0005f),
        )
    }

    val width = Main + (Side + Gap) * 2 + Room * 2
    val height = Main + Room * 2
    val density = LocalDensity.current
    val shapes: () -> List<GlassShape> = {
        with(density) {
            val t = progress.value.coerceIn(0f, 1f)
            val merge = TravelMerge.toPx() * (4f * t * (1f - t))
            val center = Offset(width.toPx() / 2f, height.toPx() / 2f)
            val travel = (Main / 2 + Gap + Side / 2).toPx() * t
            fun circle(x: Float, size: Dp, reach: Float): GlassShape {
                val r = size.toPx() / 2f
                return GlassShape(Rect(Offset(x, center.y), r), r, reach)
            }
            listOf(
                circle(center.x, Main, 0f),
                circle(center.x - travel, Side, merge),
                circle(center.x + travel, Side, merge),
            )
        }
    }

    val tint = MaterialTheme.colorScheme.onSurface
    Box(Modifier.size(width, height).mergedGlass(backdrop, shapes), contentAlignment = Alignment.Center) {
        listOf(-1f to Icons.Default.SkipPrevious, 1f to Icons.Default.SkipNext).forEach { (side, icon) ->
            Icon(
                icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.graphicsLayer {
                    val t = progress.value.coerceIn(0f, 1f)
                    translationX = side * (Main / 2 + Gap + Side / 2).toPx() * t
                    alpha = t * t
                },
            )
        }
        Box(
            // No ripple: it showed as a dark disc on the glass.
            Modifier.size(Main).clip(CircleShape).clickable(
                interactionSource = null,
                indication = null,
            ) { open = !open },
            contentAlignment = Alignment.Center,
        ) {
            Icon(if (open) Icons.Default.Pause else Icons.Default.PlayArrow, contentDescription = null, tint = tint)
        }
    }
}
