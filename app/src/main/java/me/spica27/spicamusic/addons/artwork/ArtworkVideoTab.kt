package me.spica27.spicamusic.addons.artwork

import android.net.Uri
import android.text.format.Formatter
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import me.spica27.spicamusic.R

private const val APPLE = "Apple"

private class VideoSearch(
    val loading: Boolean = true,
    val variants: List<MotionVariant> = emptyList(),
    val error: String? = null,
)

/** Animated artwork: Apple's variants (preview, download) or the user's own MP4. */
@Composable
internal fun ArtworkVideoTab(
    target: ArtworkTarget,
    link: AppleAlbumLink?,
    onClose: () -> Unit,
    onSetFolder: () -> Unit,
) {
    val context = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    var attempt by remember { mutableIntStateOf(0) }
    var chosenCodec by remember { mutableStateOf<String?>(null) }
    var selected by remember { mutableStateOf<MotionVariant?>(null) }
    var files by remember { mutableStateOf<MotionFiles?>(null) }
    var own by remember { mutableStateOf<Uri?>(null) }
    var busy by remember { mutableStateOf(false) }
    var progress by remember { mutableStateOf<Float?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    val failed = stringResource(R.string.artwork_failed)
    val picker =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) {
                own = uri
                selected = null
                files = null
                error = null
            }
        }
    val search by produceState(VideoSearch(), target, link, attempt) {
        value = VideoSearch()
        selected = null
        files = null
        value =
            try {
                VideoSearch(loading = false, variants = AppleMotion.search(target, link))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                VideoSearch(loading = false, error = e.message.orEmpty())
            }
    }

    when {
        search.loading -> Text(stringResource(R.string.artwork_searching, APPLE))
        search.error != null -> {
            Text(stringResource(R.string.artwork_search_failed, APPLE) + " " + search.error.orEmpty())
            TextButton(onClick = { attempt++ }) { Text(stringResource(R.string.artwork_retry)) }
        }
        search.variants.isEmpty() -> Text(stringResource(if (target.isAlbum) R.string.artwork_no_album_video else R.string.artwork_no_video))
    }
    // An Apple video is downloaded first: streamed, it would show the 10 second gap.
    var downloaded by remember { mutableStateOf<File?>(null) }
    LaunchedEffect(files) {
        downloaded = null
        progress = null
        // Only one preview is kept: drop the earlier one before the next download.
        deleteArtworkPreviews(context)
        val wanted = files ?: return@LaunchedEffect
        val target = File(context.cacheDir, "artwork_preview_${wanted.urls.hashCode()}.mp4")
        try {
            AppleMotion.download(wanted, target) { progress = it }
            withContext(Dispatchers.IO) { VideoStartFix.apply(target) }
            downloaded = target
        } catch (e: CancellationException) {
            target.delete()
            throw e
        } catch (e: Exception) {
            target.delete()
            error = "$failed ${e.message.orEmpty()}"
        }
    }
    // Panel closed (also after Apply, which has made its own copy by then).
    DisposableEffect(Unit) { onDispose { deleteArtworkPreviews(context) } }
    val preview = (own ?: downloaded?.let { Uri.fromFile(it) })?.toString()
    if (preview != null) {
        LoopingVideo(preview, playing = true, modifier = Modifier.size(220.dp).clip(RoundedCornerShape(16.dp)))
    }
    // One codec at a time. H.264 comes first as every phone plays it.
    val codecs = search.variants.map { it.codec }.distinct().sortedBy { it != "H.264" }
    val codec = chosenCodec?.takeIf { it in codecs } ?: codecs.firstOrNull()
    if (codecs.isNotEmpty()) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            codecs.forEach { option ->
                FilterChip(
                    selected = option == codec,
                    onClick = { chosenCodec = option },
                    label = { Text("$option (${search.variants.count { it.codec == option }})") },
                )
            }
        }
    }
    search.variants.filter { it.codec == codec }.forEach { variant ->
        key(variant) {
            val unknown = stringResource(R.string.artwork_size_unknown)
            val size by produceState("…", variant) {
                value =
                    try {
                        AppleMotion.size(AppleMotion.files(variant))?.let { Formatter.formatShortFileSize(context, it) } ?: unknown
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        unknown
                    }
            }
            FilterChip(
                selected = variant == selected,
                enabled = !busy,
                onClick = {
                    selected = variant
                    own = null
                    files = null
                    error = null
                },
                label = {
                    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("${variant.width} × ${variant.height} · ${variant.shape}")
                        Text(size)
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
    selected?.let { variant ->
        Text(variant.artist, style = MaterialTheme.typography.bodySmall)
        key(variant) {
            val found by produceState<MotionFiles?>(null, variant) {
                value =
                    try {
                        AppleMotion.files(variant)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        error = "$failed ${e.message.orEmpty()}"
                        null
                    }
                files = value
            }
            if (found == null && error == null) LinearProgressIndicator(Modifier.fillMaxWidth())
        }
    }
    OutlinedButton(onClick = { picker.launch(arrayOf("video/mp4")) }, enabled = !busy) {
        Text(stringResource(R.string.artwork_from_files))
    }
    error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    val uri = own ?: downloaded?.let { Uri.fromFile(it) }
    if (files != null && downloaded == null && error == null) {
        val value = progress
        if (value == null) {
            LinearProgressIndicator(Modifier.fillMaxWidth())
        } else {
            LinearProgressIndicator(progress = { value }, modifier = Modifier.fillMaxWidth())
        }
    }
    if (ArtworkFolder.label == null) {
        Button(onClick = onSetFolder) { Text(stringResource(R.string.artwork_set_folder)) }
    } else if (uri != null) {
        Button(
            enabled = !busy,
            onClick = {
                busy = true
                progress = null
                error = null
                scope.launch {
                    try {
                        ArtistArtworkStore.applyVideo(target, uri)
                        onClose()
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        error = "$failed ${e.message.orEmpty()}"
                    } finally {
                        busy = false
                    }
                }
            },
        ) {
            Text(stringResource(if (busy) R.string.artwork_saving else R.string.artwork_apply))
        }
    }
    if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
    if (ArtistArtworkStore.has(target)) {
        TextButton(
            enabled = !busy,
            onClick = {
                ArtistArtworkStore.restore(target)
                onClose()
            },
        ) { Text(stringResource(R.string.artwork_restore)) }
    }
}
