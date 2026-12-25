package me.spica27.spicamusic.addons.artwork

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import me.spica27.spicamusic.R
import java.io.IOException

private const val APPLE_SOURCE = "Apple"
private const val AUDIO_DB_SOURCE = "TheAudioDB"

private class LogoSearch(
    val loading: Boolean = true,
    val image: ImageBitmap? = null,
    val bytes: ByteArray? = null,
    val artist: String = "",
    val error: String? = null,
    /** Apple only: the picture types it sent when there was no logo. */
    val fields: List<String> = emptyList(),
)

private suspend fun loadLogo(
    url: String,
    artist: String,
): LogoSearch {
    val bytes = OnlinePhotos.download(url)
    val image = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: throw IOException("Bad picture")
    return LogoSearch(loading = false, image = image.asImageBitmap(), bytes = bytes, artist = artist)
}

/** The first of Apple's logo pictures that really has a clear background. */
private suspend fun appleLogo(name: String): LogoSearch {
    val found = AppleMotion.logo(name)
    val rejected = ArrayList<String>()
    found.candidates.forEach { candidate ->
        val logo =
            try {
                loadLogo(candidate.url, found.artist)
            } catch (e: IOException) {
                null
            }
        if (logo?.image != null && hasClearBackground(logo.image.asAndroidBitmap())) return logo
        rejected += "${candidate.field} (${candidate.source})"
    }
    return LogoSearch(loading = false, fields = found.fields + rejected)
}

/** Some pixels see-through and some visible: not a flat box. */
private fun hasClearBackground(bitmap: Bitmap): Boolean {
    var clear = false
    var visible = false
    for (x in 0 until bitmap.width step maxOf(1, bitmap.width / 100)) {
        for (y in 0 until bitmap.height step maxOf(1, bitmap.height / 100)) {
            if (android.graphics.Color.alpha(bitmap.getPixel(x, y)) < 128) clear = true else visible = true
            if (clear && visible) return true
        }
    }
    return false
}

@Composable
private fun logoSearch(
    source: String,
    name: String,
    attempt: Int,
): LogoSearch {
    val state by produceState(LogoSearch(), source, name, attempt) {
        value = LogoSearch()
        value =
            try {
                if (source == APPLE_SOURCE) {
                    appleLogo(name)
                } else {
                    val found = OnlinePhotos.logo(name)
                    if (found == null) LogoSearch(loading = false) else loadLogo(found.second, found.first)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                LogoSearch(loading = false, error = e.message.orEmpty())
            }
    }
    return state
}

/** Name logo: from Apple or TheAudioDB, or the user's own transparent picture. */
@Composable
internal fun ArtworkLogoTab(
    target: ArtworkTarget,
    onClose: () -> Unit,
    onSetFolder: () -> Unit,
) {
    val context = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    var attempt by remember { mutableIntStateOf(0) }
    var own by remember { mutableStateOf<Uri?>(null) }
    var light by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val failed = stringResource(R.string.artwork_failed)
    val picker =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) {
                own = uri
                error = null
            }
        }
    // No service has album logos, so nothing is searched for them.
    val apple = if (target.isAlbum) LogoSearch(loading = false) else logoSearch(APPLE_SOURCE, target.name, attempt)
    val audioDb = if (target.isAlbum) LogoSearch(loading = false) else logoSearch(AUDIO_DB_SOURCE, target.name, attempt)
    var chosen by remember { mutableStateOf<String?>(null) }
    // Until the user picks, the first source that has a logo is shown.
    val source = chosen ?: if (apple.image == null && audioDb.image != null) AUDIO_DB_SOURCE else APPLE_SOURCE
    val search = if (source == APPLE_SOURCE) apple else audioDb
    val ownImage by produceState<ImageBitmap?>(null, own) {
        value = null
        val uri = own ?: return@produceState
        value =
            withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openInputStream(uri)?.use {
                        BitmapFactory
                            .decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = 2 })
                            ?.asImageBitmap()
                    }
                }.getOrNull()
            }
    }

    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(selected = !light, onClick = { light = false }, label = { Text(stringResource(R.string.artwork_preview_dark)) })
        FilterChip(selected = light, onClick = { light = true }, label = { Text(stringResource(R.string.artwork_preview_light)) })
    }
    if (!target.isAlbum) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(APPLE_SOURCE, AUDIO_DB_SOURCE).forEach { option ->
                FilterChip(
                    selected = own == null && source == option,
                    onClick = {
                        chosen = option
                        own = null
                    },
                    label = { Text(option) },
                )
            }
        }
    }
    val shown = if (own != null) ownImage else search.image
    Box(
        Modifier
            .fillMaxWidth()
            .height(130.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(if (light) Color(0xFFE9E7EF) else Color(0xFF15131C)),
        contentAlignment = Alignment.Center,
    ) {
        if (shown != null) {
            Image(shown, contentDescription = target.name, modifier = Modifier.fillMaxSize().padding(14.dp))
        } else if (own == null && search.loading) {
            CircularProgressIndicator()
        }
    }
    if (own == null && !target.isAlbum) {
        val note =
            when {
                search.loading -> stringResource(R.string.artwork_searching, source)
                search.error != null -> stringResource(R.string.artwork_search_failed, source) + " " + search.error
                search.image == null -> stringResource(R.string.artwork_no_logo)
                else -> "$source · ${search.artist} · ${search.image.width} × ${search.image.height} PNG"
            }
        Text(note, style = MaterialTheme.typography.bodySmall)
        if (source == APPLE_SOURCE && !search.loading && search.error == null && search.image == null) {
            Text(
                stringResource(R.string.artwork_apple_fields, search.fields.joinToString().ifEmpty { "-" }),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (search.error != null) {
            TextButton(onClick = { attempt++ }) { Text(stringResource(R.string.artwork_retry)) }
        }
    }
    OutlinedButton(onClick = { picker.launch(arrayOf("image/png", "image/webp")) }, enabled = !busy) {
        Text(stringResource(R.string.artwork_from_files))
    }
    error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    val uri = own
    val bytes = search.bytes
    if (ArtworkFolder.label == null) {
        Button(onClick = onSetFolder) { Text(stringResource(R.string.artwork_set_folder)) }
    } else if (uri != null || bytes != null) {
        Button(
            enabled = !busy,
            onClick = {
                busy = true
                error = null
                scope.launch {
                    try {
                        if (uri != null) {
                            ArtistArtworkStore.applyLogo(target, uri)
                        } else if (bytes != null) {
                            ArtistArtworkStore.applyLogo(target, bytes)
                        }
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
        ) { Text(stringResource(if (busy) R.string.artwork_saving else R.string.artwork_apply)) }
    }
    if (ArtistArtworkStore.logoStamp(target) != null) {
        TextButton(
            enabled = !busy,
            onClick = {
                ArtistArtworkStore.removeLogo(target)
                onClose()
            },
        ) { Text(stringResource(R.string.artwork_use_text)) }
    }
}
