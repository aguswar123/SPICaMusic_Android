package me.spica27.spicamusic.addons.thumbnails

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Image
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import me.spica27.spicamusic.R
import me.spica27.spicamusic.addons.artwork.ArtworkFolderCard
import me.spica27.spicamusic.addons.core.rememberAddonManager
import me.spica27.spicamusic.core.preferences.PreferencesManager
import me.spica27.spicamusic.ui.about.AboutItemDivider
import me.spica27.spicamusic.ui.about.AboutRow
import me.spica27.spicamusic.ui.about.AboutScaffold
import me.spica27.spicamusic.ui.about.AboutSectionCard
import me.spica27.spicamusic.addons.library.rememberAlbumsBlurSpec
import me.spica27.spicamusic.addons.library.rememberAlbumsStyle
import me.spica27.spicamusic.addons.library.rememberArtistsStyle
import me.spica27.spicamusic.ui.navigation.LocalBackStack
import me.spica27.spicamusic.ui.navigation.ThumbnailsRoute
import org.koin.compose.koinInject
import java.util.Locale

/** Row shown in the Add-ons list. Opens the Thumbnails screen. */
@Composable
fun ThumbnailsEntryRow() {
    val manager = rememberAddonManager()
    val backStack = LocalBackStack.current
    val on by manager.addonSwitch(ThumbnailsAddon).collectAsStateWithLifecycle(initialValue = false)
    AboutRow(
        title = stringResource(R.string.thumbs_title),
        subtitle = stringResource(if (on) R.string.thumbs_entry_on else R.string.thumbs_entry_off),
        icon = Icons.Default.Image,
        onClick = { backStack.add(ThumbnailsRoute) },
    )
}

@Composable
fun ThumbnailsScreen() {
    val manager = rememberAddonManager()
    val prefs = koinInject<PreferencesManager>()
    val scope = rememberCoroutineScope()
    val on by manager.addonSwitch(ThumbnailsAddon).collectAsStateWithLifecycle(initialValue = false)
    val cfg by ThumbRuntime.config.collectAsStateWithLifecycle()
    val progress by ThumbBuilder.progress.collectAsStateWithLifecycle()
    val autoFlow = remember(prefs) { prefs.getFloat(ThumbAutoKey, 1f).map { it >= 0.5f } }
    val auto by autoFlow.collectAsStateWithLifecycle(initialValue = true)
    var stats by remember { mutableStateOf<Map<ThumbGroup, ThumbStats>>(emptyMap()) }
    val busyGroups = progress.filterValues { it.busy }.keys
    // Tells the builder the current Album view blur, so Build saves the cards with it.
    rememberAlbumsStyle()?.let { rememberAlbumsBlurSpec(it) }
    rememberArtistsStyle()?.let { rememberAlbumsBlurSpec(it) }

    // Counts are re-read when a size changes or a build / clear finishes.
    LaunchedEffect(cfg.choice, cfg.version, busyGroups) {
        stats =
            withContext(Dispatchers.IO) {
                ThumbGroup.entries.filter { !it.soon }.associateWith { ThumbSource.stats(it) }
            }
    }

    AboutScaffold(title = stringResource(R.string.thumbs_title)) {
        item(key = "artwork_folder") { ArtworkFolderCard() }
        item(key = "switch") {
            AboutSectionCard(title = stringResource(R.string.thumbs_title)) {
                AboutRow(
                    title = stringResource(R.string.thumbs_switch),
                    subtitle = stringResource(R.string.thumbs_desc),
                    icon = Icons.Default.Image,
                    onClick = { scope.launch { manager.setEnabled(ThumbnailsAddon, !on) } },
                    trailingContent = {
                        Switch(checked = on, onCheckedChange = { scope.launch { manager.setEnabled(ThumbnailsAddon, it) } })
                    },
                )
            }
        }
        ThumbGroup.entries.forEach { group ->
            item(key = "group_${group.id}") {
                AboutSectionCard(title = stringResource(group.title), subtitle = stringResource(group.hint)) {
                    if (group.soon) {
                        Text(
                            stringResource(R.string.thumbs_soon),
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp).alpha(0.6f),
                        )
                    } else {
                        GroupBody(group, stats[group], progress[group], cfg.choice[group] ?: group.sizes[1], on) { idx ->
                            scope.launch {
                                prefs.setFloat(group.sizeKey, idx.toFloat())
                                withContext(Dispatchers.IO) { ThumbStore.clearOthers(group, group.sizes[idx]) }
                                ThumbRuntime.bump()
                            }
                        }
                    }
                }
            }
        }
        item(key = "all") {
            AboutSectionCard(title = stringResource(R.string.thumbs_all_groups)) {
                AboutRow(
                    title = stringResource(R.string.thumbs_auto),
                    subtitle = stringResource(R.string.thumbs_auto_desc),
                    icon = Icons.Default.Image,
                    onClick = { scope.launch { prefs.setFloat(ThumbAutoKey, if (auto) 0f else 1f) } },
                    trailingContent = {
                        Switch(checked = auto, onCheckedChange = { scope.launch { prefs.setFloat(ThumbAutoKey, if (it) 1f else 0f) } })
                    },
                )
                AboutItemDivider()
                Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { ThumbBuilder.build(ThumbGroup.entries.filter { !it.soon }) },
                        enabled = on && busyGroups.isEmpty(),
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text(stringResource(R.string.thumbs_build_all)) }
                    OutlinedButton(
                        onClick = {
                            ThumbBuilder.cancelAll()
                            scope.launch {
                                withContext(Dispatchers.IO) { ThumbStore.clear(null) }
                                ThumbRuntime.bump()
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text(stringResource(R.string.thumbs_clear_all)) }
                }
            }
        }
    }
}

@Composable
private fun GroupBody(
    group: ThumbGroup,
    stats: ThumbStats?,
    progress: GroupProgress?,
    px: Int,
    enabled: Boolean,
    onSize: (Int) -> Unit,
) {
    val busy = progress?.busy == true
    val done = stats?.done ?: 0
    val total = stats?.total ?: 0
    val mb = String.format(Locale.US, "%.1f", (stats?.bytes ?: 0L) / 1_048_576.0)
    val fraction =
        when {
            busy && progress!!.total > 0 -> progress.done.toFloat() / progress.total
            total > 0 -> done.toFloat() / total
            else -> 0f
        }
    val message =
        when {
            busy -> stringResource(R.string.thumbs_building, progress!!.done, progress.total)
            total > 0 && done >= total -> stringResource(R.string.thumbs_up_to_date)
            done > 0 -> stringResource(R.string.thumbs_missing, total - done)
            else -> stringResource(R.string.thumbs_nothing)
        }
    Column(
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp).alpha(if (enabled) 1f else 0.45f),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(stringResource(R.string.thumbs_stats, done, total, mb), style = MaterialTheme.typography.bodyMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val labels = listOf(R.string.thumbs_size_small, R.string.thumbs_size_medium, R.string.thumbs_size_large)
            group.sizes.forEachIndexed { idx, size ->
                FilterChip(
                    selected = px == size,
                    onClick = { if (enabled && !busy) onSize(idx) },
                    label = { Text("${stringResource(labels[idx])} $size px") },
                )
            }
        }
        LinearProgressIndicator(progress = { fraction }, modifier = Modifier.fillMaxWidth())
        Text(message, style = MaterialTheme.typography.bodySmall)
        Button(
            onClick = { ThumbBuilder.build(listOf(group)) },
            enabled = enabled && !busy && !(total > 0 && done >= total),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                when {
                    busy -> stringResource(R.string.thumbs_btn_building)
                    total > 0 && done >= total -> stringResource(R.string.thumbs_up_to_date)
                    done > 0 -> stringResource(R.string.thumbs_btn_missing, total - done)
                    else -> stringResource(R.string.thumbs_btn_build)
                },
            )
        }
    }
}
