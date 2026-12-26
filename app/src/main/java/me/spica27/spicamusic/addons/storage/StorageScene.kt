package me.spica27.spicamusic.addons.storage

import android.text.format.Formatter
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import me.spica27.spicamusic.R
import me.spica27.spicamusic.storage.api.IAlbumRepository
import me.spica27.spicamusic.storage.api.IArtistRepository
import me.spica27.spicamusic.storage.api.ISongRepository
import me.spica27.spicamusic.ui.about.AboutItemDivider
import me.spica27.spicamusic.ui.about.AboutRow
import me.spica27.spicamusic.ui.about.AboutScaffold
import me.spica27.spicamusic.ui.about.AboutSectionCard
import me.spica27.spicamusic.ui.navigation.AppStorageRoute
import me.spica27.spicamusic.ui.navigation.LocalBackStack
import me.spica27.spicamusic.ui.navigation.StorageRoute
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
                    title = stringResource(R.string.storage_app),
                    subtitle = stringResource(R.string.storage_app_desc),
                    icon = Icons.Default.Storage,
                    onClick = { backStack.add(AppStorageRoute) },
                )
                AboutItemDivider()
                AboutRow(
                    title = stringResource(R.string.storage_songs),
                    subtitle = stringResource(R.string.storage_songs_desc),
                    icon = Icons.Default.MusicNote,
                    modifier = Modifier.alpha(0.5f),
                )
            }
        }
    }
}

/** Chart, groups and files, all on one screen. View only. */
@Composable
fun AppStorageScreen() {
    val context = LocalContext.current.applicationContext
    val songs = koinInject<ISongRepository>()
    val albums = koinInject<IAlbumRepository>()
    val artists = koinInject<IArtistRepository>()
    val groups by produceState<List<StorageGroup>?>(null) {
        value = withContext(Dispatchers.IO) { scanStorage(context, songs, albums, artists) }
    }
    // Titles of the open sub groups.
    var open by rememberSaveable { mutableStateOf(emptyList<String>()) }
    val readable = { bytes: Long -> Formatter.formatShortFileSize(context, bytes) }
    val date = SimpleDateFormat("d MMM yyyy", Locale.ENGLISH)

    AboutScaffold(title = stringResource(R.string.storage_app)) {
        val list = groups
        if (list == null) {
            item(key = "scanning") { Text(stringResource(R.string.storage_scanning)) }
            return@AboutScaffold
        }
        item(key = "chart") { StorageChart(list, readable(list.sumOf { it.bytes })) }
        list.forEach { group ->
            item(key = group.title) {
                AboutSectionCard(title = "${group.title} · ${readable(group.bytes)}") {
                    Box(Modifier.padding(horizontal = 16.dp).size(12.dp).background(Color(group.color), CircleShape))
                    group.subs.forEach { sub ->
                        val isOpen = sub.title in open
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clickable { open = if (isOpen) open - sub.title else open + sub.title }
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(sub.title, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    stringResource(R.string.storage_summary, readable(sub.bytes), sub.files.size),
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            }
                            Text(if (isOpen) "▲" else "▼")
                        }
                    }
                }
            }
            // Open file lists sit right under their group's card, so long lists stay lazy.
            group.subs.filter { it.title in open && it.files.isNotEmpty() }.forEach { sub ->
                item(key = "head_${sub.title}") { Text(sub.title, style = MaterialTheme.typography.titleSmall) }
                items(sub.files, key = { it.path }) { file ->
                    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), Arrangement.spacedBy(12.dp)) {
                        Column(Modifier.weight(1f)) {
                            Text(file.name, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            val unused = if (file.unused) stringResource(R.string.storage_unused) else ""
                            Text(
                                listOf(unused, file.detail, date.format(Date(file.modified)))
                                    .filter { it.isNotEmpty() }
                                    .joinToString(" · "),
                                style = MaterialTheme.typography.bodySmall,
                                color = if (file.unused) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Text(readable(file.bytes), style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }
        item(key = "note") { Text(stringResource(R.string.storage_note), style = MaterialTheme.typography.bodySmall) }
    }
}

@Composable
private fun StorageChart(
    groups: List<StorageGroup>,
    total: String,
) {
    val sum = groups.sumOf { it.bytes }.coerceAtLeast(1L)
    Box(Modifier.fillMaxWidth().padding(vertical = 16.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(220.dp)) {
            val stroke = 44.dp.toPx()
            var start = -90f
            groups.forEach { group ->
                val sweep = 360f * group.bytes / sum
                drawArc(
                    color = Color(group.color),
                    startAngle = start,
                    sweepAngle = sweep,
                    useCenter = false,
                    topLeft = androidx.compose.ui.geometry.Offset(stroke / 2, stroke / 2),
                    size = androidx.compose.ui.geometry.Size(this.size.width - stroke, this.size.height - stroke),
                    style = Stroke(stroke),
                )
                start += sweep
            }
        }
        Text(total, style = MaterialTheme.typography.headlineMedium)
    }
}
