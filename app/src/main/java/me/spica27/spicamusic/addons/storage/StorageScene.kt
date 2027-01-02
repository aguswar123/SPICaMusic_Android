package me.spica27.spicamusic.addons.storage

import android.content.Context
import android.text.format.Formatter
import androidx.annotation.StringRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import me.spica27.spicamusic.R
import me.spica27.spicamusic.addons.artwork.VideoMove
import me.spica27.spicamusic.storage.api.IAlbumRepository
import me.spica27.spicamusic.storage.api.IArtistRepository
import me.spica27.spicamusic.storage.api.ISongRepository
import me.spica27.spicamusic.ui.about.AboutItemDivider
import me.spica27.spicamusic.ui.about.AboutRow
import me.spica27.spicamusic.ui.about.AboutScaffold
import me.spica27.spicamusic.ui.about.AboutSectionCard
import me.spica27.spicamusic.ui.navigation.AppStorageRoute
import me.spica27.spicamusic.ui.navigation.ExternalStorageRoute
import me.spica27.spicamusic.ui.navigation.LocalBackStack
import me.spica27.spicamusic.ui.navigation.StorageRoute
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.Icon
import androidx.compose.material3.TextButton
import androidx.compose.runtime.remember
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.text.font.FontWeight
import me.spica27.spicamusic.ui.listeningstats.StatsCard
import me.spica27.spicamusic.ui.listeningstats.StatsMetric
import me.spica27.spicamusic.ui.theme.Shapes
import me.spica27.spicamusic.ui.theme.Spacing
import org.koin.compose.koinInject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Row in the Add-ons list. */
@Composable
internal fun StorageEntryRow() {
    val backStack = LocalBackStack.current
    AboutRow(
        title = stringResource(R.string.storage_title),
        subtitle = stringResource(R.string.storage_desc),
        icon = Icons.Default.Storage,
        onClick = { backStack.add(StorageRoute) },
    )
}

@Composable
fun StorageScreen() {
    val backStack = LocalBackStack.current
    AboutScaffold(title = stringResource(R.string.storage_title)) {
        item(key = "menu") {
            AboutSectionCard(title = stringResource(R.string.storage_title)) {
                AboutRow(
                    title = stringResource(R.string.storage_local),
                    subtitle = stringResource(R.string.storage_local_desc),
                    icon = Icons.Default.Storage,
                    onClick = { backStack.add(AppStorageRoute) },
                )
                AboutItemDivider()
                AboutRow(
                    title = stringResource(R.string.storage_external),
                    subtitle = stringResource(R.string.storage_external_desc),
                    icon = Icons.Default.MusicNote,
                    onClick = { backStack.add(ExternalStorageRoute) },
                )
            }
        }
    }
}

/** What is stored inside the app. */
@Composable
fun AppStorageScreen() {
    StorageReport(R.string.storage_local, R.string.storage_note, external = false, scan = ::scanStorage)
}

/** Songs and folder videos, outside the app. */
@Composable
fun ExternalStorageScreen() {
    StorageReport(R.string.storage_external, R.string.storage_external_note, external = true, scan = ::scanExternal)
}

/** Summary, groups and files on one screen, in the style of the Quality section. View only. */
@Composable
private fun StorageReport(
    @StringRes title: Int,
    @StringRes note: Int,
    external: Boolean,
    scan: suspend (Context, ISongRepository, IAlbumRepository, IArtistRepository) -> List<StorageGroup>,
) {
    val context = LocalContext.current.applicationContext
    val songs = koinInject<ISongRepository>()
    val albums = koinInject<IAlbumRepository>()
    val artists = koinInject<IArtistRepository>()
    // Scanned again when moving videos starts or ends.
    val moving = VideoMove.state?.running
    val groups by produceState<List<StorageGroup>?>(null, moving) {
        value = withContext(Dispatchers.IO) { scan(context, songs, albums, artists) }
    }
    // Titles of the open sub groups, and how many files each one shows.
    var open by rememberSaveable { mutableStateOf(emptyList<String>()) }
    var limits by remember { mutableStateOf(emptyMap<String, Int>()) }

    AboutScaffold(title = stringResource(title)) {
        val list = groups
        if (list == null) {
            item(key = "scanning") { Text(stringResource(R.string.storage_scanning)) }
            return@AboutScaffold
        }
        item(key = "summary") { StorageSummary(list, external) }
        val hasAppVideos = !external && list.first().bytes > 0L
        if (hasAppVideos || (!external && moving != null)) {
            item(key = "move") { MoveVideosCard() }
        }
        items(list, key = { it.title }) { group ->
            StatsCard {
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                    Text(
                        group.title,
                        Modifier.weight(1f),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(Formatter.formatShortFileSize(context, group.bytes), style = MaterialTheme.typography.titleMedium)
                }
                group.subs.forEach { sub ->
                    val isOpen = sub.title in open
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(Shapes.SmallCornerBasedShape)
                            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                            .clickable { open = if (isOpen) open - sub.title else open + sub.title }
                            .padding(Spacing.Medium),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(sub.title, style = MaterialTheme.typography.titleSmall)
                            Note(
                                stringResource(
                                    R.string.storage_summary,
                                    Formatter.formatShortFileSize(context, sub.bytes),
                                    sub.files.size,
                                ),
                            )
                        }
                        Icon(if (isOpen) Icons.Default.ExpandLess else Icons.Default.ExpandMore, contentDescription = null)
                    }
                    if (isOpen) {
                        val limit = limits[sub.title] ?: PAGE
                        sub.files.take(limit).forEach { StorageFileRow(it) }
                        if (sub.files.size > limit) {
                            TextButton(onClick = { limits = limits + (sub.title to limit + PAGE) }) {
                                Text(stringResource(R.string.storage_show_more))
                            }
                        }
                    }
                }
            }
        }
        item(key = "note") { Note(stringResource(note)) }
    }
}

private const val PAGE = 30

@Composable
private fun StorageSummary(
    groups: List<StorageGroup>,
    external: Boolean,
) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    val palette =
        listOf(colors.primary, colors.onSurface.copy(alpha = 0.75f), colors.primary.copy(alpha = 0.45f), colors.outline, colors.outlineVariant, colors.tertiary)
    val total = groups.sumOf { it.bytes }
    val files = groups.flatMap { group -> group.subs.flatMap { it.files } }
    StatsCard {
        StatsMetric(Formatter.formatShortFileSize(context, total), stringResource(R.string.storage_total), prominent = true)
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(Spacing.Large)) {
            StatsMetric(files.size.toString(), stringResource(R.string.storage_files), Modifier.weight(1f))
            val marked = files.filter { if (external) it.inApp else it.unused }.sumOf { it.bytes }
            StatsMetric(
                Formatter.formatShortFileSize(context, marked),
                stringResource(if (external) R.string.storage_in_app else R.string.storage_unused),
                Modifier.weight(1f),
            )
        }
        Canvas(Modifier.fillMaxWidth().height(20.dp).clip(Shapes.SmallCornerBasedShape)) {
            var x = 0f
            groups.forEachIndexed { index, group ->
                val width = size.width * group.bytes / total.coerceAtLeast(1L)
                drawRect(palette[index % palette.size], Offset(x, 0f), Size(width, size.height))
                x += width
            }
        }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(Spacing.Medium),
            verticalArrangement = Arrangement.spacedBy(Spacing.Small),
        ) {
            groups.forEachIndexed { index, group ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.ExtraSmall)) {
                    Box(Modifier.size(8.dp).background(palette[index % palette.size], CircleShape))
                    val share = 100 * group.bytes / total.coerceAtLeast(1L)
                    Text("${group.title} $share%", style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

@Composable
private fun StorageFileRow(file: StorageFile) {
    val context = LocalContext.current
    Row(Modifier.fillMaxWidth().padding(horizontal = Spacing.Medium), Arrangement.spacedBy(Spacing.Medium)) {
        Column(Modifier.weight(1f)) {
            Text(file.name, maxLines = 2, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium)
            val unused = if (file.unused) stringResource(R.string.storage_unused) else ""
            val date =
                if (file.modified > 0L) SimpleDateFormat("d MMM yyyy", Locale.ENGLISH).format(Date(file.modified)) else ""
            Note(listOf(unused, file.detail, date).filter { it.isNotEmpty() }.joinToString(" · "))
        }
        Text(Formatter.formatShortFileSize(context, file.bytes), style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
private fun Note(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}
