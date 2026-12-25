package me.spica27.spicamusic.addons.artwork

import android.text.format.Formatter
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import me.spica27.spicamusic.R

private class Search(
    val loading: Boolean = true,
    val photos: List<OnlinePhoto> = emptyList(),
    val failed: Boolean = false,
)

/** One source's results. A failure here does not affect the other source. */
@Composable
private fun search(
    source: PhotoSource,
    target: ArtworkTarget,
    link: AppleAlbumLink?,
    attempt: Int,
): Search {
    val state by produceState(Search(), keys = arrayOf<Any?>(source, target, link, attempt)) {
        value = Search()
        value =
            try {
                Search(loading = false, photos = OnlinePhotos.search(source, target, link))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Search(loading = false, failed = true)
            }
    }
    return state
}

/** Source filter, result grid and the quality list of the chosen photo. */
@Composable
internal fun OnlinePhotoPicker(
    target: ArtworkTarget,
    link: AppleAlbumLink?,
    selected: OnlinePhoto?,
    size: Int,
    enabled: Boolean,
    onSelect: (OnlinePhoto) -> Unit,
    onSize: (Int) -> Unit,
) {
    var filter by rememberSaveable { mutableStateOf<PhotoSource?>(null) }
    var attempt by remember { mutableIntStateOf(0) }
    val results = PhotoSource.entries.associateWith { key(it) { search(it, target, link, attempt) } }
    val shown = PhotoSource.entries.filter { filter == null || filter == it }

    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(selected = filter == null, onClick = { filter = null }, label = { Text(stringResource(R.string.artwork_all)) })
        PhotoSource.entries.forEach { source ->
            FilterChip(selected = filter == source, onClick = { filter = source }, label = { Text(source.label) })
        }
    }
    shown.forEach { source ->
        val result = results.getValue(source)
        val message =
            when {
                result.loading -> R.string.artwork_searching
                result.failed -> R.string.artwork_search_failed
                result.photos.isEmpty() -> R.string.artwork_none
                else -> null
            }
        if (message != null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(message, source.label), style = MaterialTheme.typography.bodySmall)
                if (result.failed) {
                    TextButton(onClick = { attempt++ }) { Text(stringResource(R.string.artwork_retry)) }
                }
            }
        }
    }
    shown.flatMap { results.getValue(it).photos }.chunked(2).forEach { pair ->
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            pair.forEach { photo ->
                key(photo) {
                    PhotoCell(photo, photo == selected, enabled, Modifier.weight(1f)) { onSelect(photo) }
                }
            }
            if (pair.size == 1) Spacer(Modifier.weight(1f))
        }
    }
    if (selected != null) {
        Text(stringResource(R.string.artwork_quality), style = MaterialTheme.typography.titleSmall)
        selected.source.sizes.forEach { option ->
            key(selected, option) {
                val context = LocalContext.current
                val unknown = stringResource(R.string.artwork_size_unknown)
                val bytes by produceState("…", unknown) {
                    value = OnlinePhotos.size(selected.url(option))?.let { Formatter.formatShortFileSize(context, it) } ?: unknown
                }
                FilterChip(
                    selected = option == size,
                    enabled = enabled,
                    onClick = { onSize(option) },
                    label = {
                        Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("$option × $option")
                            Text(bytes)
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
private fun PhotoCell(
    photo: OnlinePhoto,
    selected: Boolean,
    enabled: Boolean,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    val image by produceState<ImageBitmap?>(null, photo) {
        value = OnlinePhotos.preview(photo.url(300))?.asImageBitmap()
    }
    val shape = RoundedCornerShape(14.dp)
    Column(
        modifier
            .clip(shape)
            .border(2.dp, if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant, shape)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(6.dp),
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(9.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant),
        ) {
            image?.let {
                Image(it, contentDescription = photo.artist, modifier = Modifier.matchParentSize(), contentScale = ContentScale.Crop)
            }
        }
        Text(photo.artist, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Text(photo.source.label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
