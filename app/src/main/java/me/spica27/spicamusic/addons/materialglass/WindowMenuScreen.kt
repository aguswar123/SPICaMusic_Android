package me.spica27.spicamusic.addons.materialglass

import android.graphics.RectF
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import me.spica27.spicamusic.R
import me.spica27.spicamusic.addons.materialglass.morph.GlassMorphTuning
import me.spica27.spicamusic.addons.materialglass.morph.GlassMotion

private val ButtonSide = 56.dp
private val WindowWidth = 250.dp
private val WindowHeight = 530.dp
private val WindowRadius = 34.dp
private val RowHeight = 42.dp
private val HeadingHeight = 30.dp
private val SeparatorBlock = 21.dp

// Space around the glass node: the window kicks downward while it opens.
private val Near = 40.dp
private val Far = 96.dp

/** The button that grows into a window. Core motion only: the rows are placeholders. */
@Composable
fun WindowMenuScreen() {
    val backdrop = rememberLayerBackdrop()
    DemoStage(backdrop) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            Text(
                stringResource(R.string.material_glass_needs_13),
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.align(Alignment.Center),
            )
            return@DemoStage
        }

        val density = LocalDensity.current
        var open by rememberSaveable { mutableStateOf(false) }
        var frameCount by remember { mutableIntStateOf(0) }
        val motion = remember(density) {
            GlassMotion().apply {
                with(density) {
                    val near = Near.toPx()
                    val button = RectF(near, near, near + ButtonSide.toPx(), near + ButtonSide.toPx())
                    val window = RectF(near, near, near + WindowWidth.toPx(), near + WindowHeight.toPx())
                    initialize(
                        button, window, WindowRadius.toPx(), density.density, button,
                        false, GlassMorphTuning(null, null),
                    )
                }
            }
        }
        LaunchedEffect(open, motion) {
            if (open == motion.expanded) return@LaunchedEffect
            motion.retarget(open)
            var last = withFrameNanos { it }
            while (true) {
                val now = withFrameNanos { it }
                val seconds = ((now - last) / 1_000_000_000f).coerceAtMost(1f / 30f)
                last = now
                val settled = motion.advanceBy(seconds)
                frameCount++
                if (settled) break
            }
        }
        // A tap on the button while it is still moving turns it around.
        BackHandler(enabled = open) { open = false }

        val shapes: () -> List<GlassShape> = {
            frameCount // Redraws each frame of the motion.
            val frame = motion.frame
            fun RectF.shape(radius: Float, merge: Float) = GlassShape(
                Rect(left, top, right, bottom),
                radius.coerceAtMost(minOf(width(), height()) / 2f),
                merge,
            )
            listOf(
                frame.sourceLobe.shape(frame.sourceRadius, frame.smoothing),
                frame.bounds.shape(minOf(frame.radiusX, frame.radiusY), frame.smoothing),
            )
        }

        if (open) {
            Box(Modifier.fillMaxSize().clickable(interactionSource = null, indication = null) { open = false })
        }
        val tint = MaterialTheme.colorScheme.onSurface
        Box(
            Modifier
                .align(Alignment.TopStart)
                .statusBarsPadding()
                .padding(top = 72.dp)
                .offset(16.dp - Near, -Near)
                .wrapContentSize(Alignment.TopStart, unbounded = true)
                .requiredSize(Near + WindowWidth + Far, Near + WindowHeight + Far)
                .mergedGlass(backdrop, shapes),
        ) {
            Column(
                Modifier
                    .offset(Near, Near)
                    .size(WindowWidth, WindowHeight)
                    .graphicsLayer {
                        frameCount
                        alpha = motion.frame.rowsOpacity
                    }
                    .padding(horizontal = 28.dp, vertical = 10.dp),
            ) {
                val groups = listOf(
                    R.string.window_menu_sort to R.array.window_menu_sort_rows,
                    R.string.window_menu_sort_by to R.array.window_menu_sort_by_rows,
                    R.string.window_menu_grid to R.array.window_menu_grid_rows,
                )
                groups.forEachIndexed { index, (heading, rows) ->
                    if (index > 0) Box(Modifier.height(SeparatorBlock))
                    Box(Modifier.height(HeadingHeight), contentAlignment = Alignment.CenterStart) {
                        Text(stringResource(heading), color = tint, fontWeight = FontWeight.Bold)
                    }
                    stringArrayResource(rows).forEach { row ->
                        Box(
                            Modifier
                                .width(WindowWidth)
                                .height(RowHeight)
                                .clickable(enabled = open, interactionSource = null, indication = null) {
                                    open = false
                                },
                            contentAlignment = Alignment.CenterStart,
                        ) {
                            Text(row, color = tint)
                        }
                    }
                }
            }
            Box(
                Modifier
                    .offset(Near, Near)
                    .size(ButtonSide)
                    .graphicsLayer {
                        frameCount
                        alpha = motion.frame.sourceOpacity
                    }
                    .clip(CircleShape)
                    .then(
                        // Open, the button is gone and its spot belongs to the window.
                        if (open) Modifier else Modifier.clickable(interactionSource = null, indication = null) {
                            open = true
                        },
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.AutoMirrored.Filled.Sort,
                    contentDescription = stringResource(R.string.window_menu_title),
                    tint = tint,
                )
            }
        }
    }
}
