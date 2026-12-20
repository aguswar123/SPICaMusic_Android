package me.spica27.spicamusic.addons.lgui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shuffle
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.Backdrop
import me.spica27.spicamusic.R
import me.spica27.spicamusic.addons.lgui.glass.LguiGlassButton
import me.spica27.spicamusic.addons.lgui.glass.LguiGlassButtonGroup
import me.spica27.spicamusic.addons.lgui.glass.LguiGlassIconButton
import me.spica27.spicamusic.addons.lgui.glass.LguiGooGroup
import me.spica27.spicamusic.addons.lgui.glass.LguiGroupItem

/** Live preview of a glass part. Runs inside a glass stage (a colorful picture). */
@Composable
internal fun BoxScope.LguiGlassPreview(
    part: LguiPart,
    backdrop: Backdrop,
) {
    Column(
        Modifier.fillMaxWidth().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        when (part) {
            LguiPart.Button -> ButtonPreview(backdrop)
            LguiPart.ButtonGroup -> {
                GooPreview(backdrop)
                ButtonGroupPreview(backdrop)
            }
            else -> Unit
        }
    }
}

@Composable
private fun ButtonPreview(backdrop: Backdrop) {
    val onSurface = MaterialTheme.colorScheme.onSurface
    Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
        LguiGlassButton(onClick = {}, backdrop = backdrop) {
            Text(stringResource(R.string.lgui_gb_default), color = onSurface)
        }
        LguiGlassButton(onClick = {}, backdrop = backdrop, tint = Color(0xFF0088FF)) {
            Text(stringResource(R.string.lgui_gb_tinted), color = Color.White)
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
        LguiGlassIconButton(
            icon = Icons.Default.Search,
            description = stringResource(R.string.lgui_gb_icon_search),
            onClick = {},
            backdrop = backdrop,
        )
        LguiGlassButton(onClick = {}, backdrop = backdrop) {
            Text(stringResource(R.string.lgui_gb_with_icon), color = onSurface)
        }
        LguiGlassButton(onClick = {}, backdrop = backdrop, enabled = false) {
            Text(stringResource(R.string.lgui_gb_disabled), color = onSurface)
        }
    }
    Text(
        text = stringResource(R.string.lgui_gb_hint),
        color = Color.White,
        style = MaterialTheme.typography.bodySmall,
    )
}

@Composable
private fun ButtonGroupPreview(backdrop: Backdrop) {
    var merged by remember { mutableStateOf(false) }
    val play = stringResource(R.string.lgui_gg_play)
    val shuffle = stringResource(R.string.lgui_gg_shuffle)
    val more = stringResource(R.string.lgui_gg_more)
    LguiGlassButtonGroup(
        items =
            listOf(
                LguiGroupItem(label = play, icon = Icons.Default.PlayArrow),
                LguiGroupItem(label = "", icon = Icons.Default.Shuffle, description = shuffle),
                LguiGroupItem(label = "", icon = Icons.Default.MoreHoriz, description = more),
            ),
        backdrop = backdrop,
        merged = merged,
    )
    LguiGlassButtonGroup(
        items =
            listOf(
                LguiGroupItem(label = "", icon = Icons.Default.Favorite, description = stringResource(R.string.lgui_gg_like)),
                LguiGroupItem(label = "", icon = Icons.Default.Add, description = stringResource(R.string.lgui_gg_add)),
                LguiGroupItem(label = "", icon = Icons.Default.Share, description = stringResource(R.string.lgui_gg_share)),
            ),
        backdrop = backdrop,
        merged = merged,
    )
    Box {
        LguiGlassButton(onClick = { merged = !merged }, backdrop = backdrop) {
            Text(
                text = stringResource(if (merged) R.string.lgui_gg_split else R.string.lgui_gg_merge),
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
    Text(
        text = stringResource(R.string.lgui_gg_hint),
        color = Color.White,
        style = MaterialTheme.typography.bodySmall,
    )
}

@Composable
private fun GooPreview(backdrop: Backdrop) {
    Text(
        text = stringResource(R.string.lgui_goo_title),
        color = Color.White,
        style = MaterialTheme.typography.titleSmall,
    )
    GooIconRow(backdrop, R.string.lgui_goo_joined, 2.dp)
    GooIconRow(backdrop, R.string.lgui_goo_press, 14.dp)
    GooIconRow(backdrop, R.string.lgui_goo_drag, 28.dp)
    Text(
        text = stringResource(R.string.lgui_goo_text_row),
        color = Color.White,
        style = MaterialTheme.typography.bodySmall,
    )
    LguiGooGroup(backdrop = backdrop, spacing = 14.dp) {
        GooButton(onClick = {}) {
            Icon(Icons.Default.PlayArrow, null, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(22.dp))
            Text(stringResource(R.string.lgui_gg_play), color = MaterialTheme.colorScheme.onSurface)
        }
        GooButton(onClick = {}) {
            Text(stringResource(R.string.lgui_gg_shuffle), color = MaterialTheme.colorScheme.onSurface)
        }
    }
    Text(
        text = stringResource(R.string.lgui_goo_old),
        color = Color.White,
        style = MaterialTheme.typography.titleSmall,
    )
}

@Composable
private fun GooIconRow(
    backdrop: Backdrop,
    label: Int,
    spacing: Dp,
) {
    val tint = MaterialTheme.colorScheme.onSurface
    Text(stringResource(label), color = Color.White, style = MaterialTheme.typography.bodySmall)
    LguiGooGroup(backdrop = backdrop, spacing = spacing) {
        GooButton(onClick = {}, modifier = Modifier.size(48.dp), contentPadding = 0.dp) {
            Icon(Icons.Default.Favorite, null, tint = tint, modifier = Modifier.size(22.dp))
        }
        GooButton(onClick = {}, modifier = Modifier.size(48.dp), contentPadding = 0.dp) {
            Icon(Icons.Default.Add, null, tint = tint, modifier = Modifier.size(22.dp))
        }
        GooButton(onClick = {}, modifier = Modifier.size(48.dp), contentPadding = 0.dp) {
            Icon(Icons.Default.Share, null, tint = tint, modifier = Modifier.size(22.dp))
        }
    }
}
