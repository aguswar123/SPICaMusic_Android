package me.spica27.spicamusic.addons.morph

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import me.spica27.spicamusic.R
import me.spica27.spicamusic.addons.morph.engine.records.GlassMenuItemRecord
import me.spica27.spicamusic.addons.morph.liquid.LiquidMorphButton

private const val PlusPath = "M11 4h2v7h7v2h-7v7h-2v-7H4v-2h7z"
private const val PlayPath = "M8 5v14l11-7z"

/**
 * A small colorful stage with two Morph buttons, at the top of the Liquid Morph settings page.
 * The stage is opaque, so the glass of the resting button and of the open menu see the same pixels.
 */
@Composable
internal fun MorphTryStage() {
    val stage = rememberLayerBackdrop()
    var selected by remember { mutableStateOf<String?>(null) }
    val items = listOf(
        GlassMenuItemRecord(
            id = "actions",
            actions = listOf(
                GlassMenuItemRecord(id = "play", title = stringResource(R.string.lm_try_play), iconPath = PlayPath),
                GlassMenuItemRecord(id = "queue", title = stringResource(R.string.lm_try_queue), iconPath = PlusPath),
                GlassMenuItemRecord(id = "share", title = stringResource(R.string.lm_try_share)),
            ),
        ),
        GlassMenuItemRecord(id = "sep0", separator = true),
        GlassMenuItemRecord(id = "heading", title = stringResource(R.string.lm_try_heading), heading = true),
        GlassMenuItemRecord(id = "title", title = stringResource(R.string.lm_try_title_row), checked = true, keepOpen = true),
        GlassMenuItemRecord(id = "artist", title = stringResource(R.string.lm_try_artist), checked = false, keepOpen = true),
        GlassMenuItemRecord(id = "album", title = stringResource(R.string.lm_try_album), checked = false, keepOpen = true),
        GlassMenuItemRecord(id = "sep1", separator = true),
        GlassMenuItemRecord(
            id = "more",
            title = stringResource(R.string.lm_try_more),
            subtitle = stringResource(R.string.lm_try_more_sub),
            chevron = true,
        ),
        GlassMenuItemRecord(id = "delete", title = stringResource(R.string.lm_try_delete), destructive = true),
    )
    Text(
        text = stringResource(R.string.lm_try_hint),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 8.dp),
    )
    Box(
        Modifier
            .padding(top = 8.dp)
            .fillMaxWidth()
            .height(220.dp)
            .clip(RoundedCornerShape(28.dp)),
    ) {
        Box(
            Modifier
                .matchParentSize()
                .layerBackdrop(stage)
                .background(
                    Brush.linearGradient(
                        listOf(Color(0xFF3F6FE0), Color(0xFF9B59E6), Color(0xFFFF8A65)),
                    ),
                )
                .drawBehind {
                    drawCircle(Color(0x55FFFFFF), radius = size.minDimension * .28f, center = Offset(size.width * .2f, size.height * .3f))
                    drawCircle(Color(0x33000000), radius = size.minDimension * .34f, center = Offset(size.width * .78f, size.height * .72f))
                },
        )
        LiquidMorphButton(
            items = items,
            onSelect = { selected = it.title },
            backdrop = stage,
            modifier = Modifier.align(Alignment.TopEnd).padding(16.dp).size(56.dp),
        ) {
            Icon(Icons.Default.MoreVert, contentDescription = null, tint = Color.White)
        }
        LiquidMorphButton(
            items = items,
            onSelect = { selected = it.title },
            backdrop = stage,
            modifier = Modifier.align(Alignment.BottomStart).padding(16.dp).height(52.dp).widthIn(min = 160.dp),
        ) {
            Text(stringResource(R.string.lm_try_button), color = Color.White, modifier = Modifier.padding(horizontal = 20.dp))
        }
    }
    selected?.let {
        Text(
            text = stringResource(R.string.lm_try_selected, it),
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.padding(top = 6.dp),
        )
    }
}
