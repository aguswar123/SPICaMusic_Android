package me.spica27.spicamusic.addons.materialglass

import android.os.Build
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import me.spica27.spicamusic.R

private val Fab = 56.dp
private val Gap = 4.dp
private val FabGap = 8.dp
private val Room = 32.dp
private val TravelMerge = 60.dp
private const val CloseMergeScale = 0.4f
private const val StaggerMillis = 40L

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
            LaunchedEffect(open) {
                launch { mergeScale.animateTo(if (open) 1f else CloseMergeScale) }
                items.forEachIndexed { index, item ->
                    launch {
                        delay(StaggerMillis * if (open) index else items.lastIndex - index)
                        item.animateTo(
                            if (open) 1f else 0f,
                            spring(dampingRatio = 1f, stiffness = 90f, visibilityThreshold = 0.0005f),
                        )
                    }
                }
            }

            val width = 176.dp + Room * 2
            val height = Fab + FabGap + (Fab + Gap) * Items.size + Room * 2
            val right = width - Room
            val fabTop = height - Room - Fab
            fun restTop(index: Int) = fabTop - FabGap - Fab - (Fab + Gap) * index

            val density = LocalDensity.current
            val shapes: () -> List<GlassShape> = {
                with(density) {
                    val fab = Rect(Offset((right - Fab).toPx(), fabTop.toPx()), Size(Fab.toPx(), Fab.toPx()))
                    buildList {
                        add(GlassShape(fab, 16.dp.toPx()))
                        items.forEachIndexed { index, item ->
                            val e = item.value.coerceIn(0f, 1f)
                            val shrink = ((1f - e - 0.35f) / 0.65f).coerceIn(0f, 1f)
                            if (shrink >= 1f) return@forEachIndexed
                            val widen = ((e - 0.6f) / 0.4f).coerceIn(0f, 1f)
                            val scale = 1f - shrink
                            val w = Fab.toPx() + (Items[index].third - Fab).toPx() * widen
                            val h = Fab.toPx()
                            val centerX = right.toPx() - w / 2f
                            val centerY = fabTop.toPx() + (restTop(index) - fabTop).toPx() * e + h / 2f
                            val rect = Rect(
                                centerX - w * scale / 2f,
                                centerY - h * scale / 2f,
                                centerX + w * scale / 2f,
                                centerY + h * scale / 2f,
                            )
                            val merge = TravelMerge.toPx() * (4f * e * (1f - e)) * mergeScale.value
                            add(GlassShape(rect, h * scale / 2f, merge))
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
                                val e = items[index].value.coerceIn(0f, 1f)
                                translationY = (fabTop - restTop(index)).toPx() * (1f - e)
                                alpha = ((e - 0.6f) / 0.4f).coerceIn(0f, 1f)
                            }
                            .clip(CircleShape)
                            .clickable(
                                interactionSource = null,
                                indication = null,
                                enabled = open,
                            ) { open = false },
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
                        .clickable(interactionSource = null, indication = null) { open = !open },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Default.Add,
                        contentDescription = stringResource(R.string.material_glass_fab_title),
                        tint = tint,
                        modifier = Modifier.graphicsLayer {
                            rotationZ = 45f * items.first().value.coerceIn(0f, 1f)
                        },
                    )
                }
            }
        }
    }
}
