package me.spica27.spicamusic.addons.artwork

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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import me.spica27.spicamusic.R
import me.spica27.spicamusic.common.entity.Artist
import java.io.IOException

private const val LOGO_SOURCE = "TheAudioDB"

private class LogoSearch(
    val loading: Boolean = true,
    val image: ImageBitmap? = null,
    val bytes: ByteArray? = null,
    val artist: String = "",
    val failed: Boolean = false,
)

/** Name logo: one result from TheAudioDB, or the user's own transparent picture. */
@Composable
internal fun ArtworkLogoTab(
    artist: Artist,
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
    val search by produceState(LogoSearch(), artist.name, attempt) {
        value = LogoSearch()
        value =
            try {
                val found = OnlinePhotos.logo(artist.name)
                if (found == null) {
                    LogoSearch(loading = false)
                } else {
                    val bytes = OnlinePhotos.download(found.second)
                    val image = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: throw IOException("Bad picture")
                    LogoSearch(loading = false, image = image.asImageBitmap(), bytes = bytes, artist = found.first)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                LogoSearch(loading = false, failed = true)
            }
    }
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
            Image(shown, contentDescription = artist.name, modifier = Modifier.fillMaxSize().padding(14.dp))
        } else if (own == null && search.loading) {
            CircularProgressIndicator()
        }
    }
    if (own == null) {
        val note =
            when {
                search.loading -> stringResource(R.string.artwork_searching, LOGO_SOURCE)
                search.failed -> stringResource(R.string.artwork_search_failed, LOGO_SOURCE)
                search.image == null -> stringResource(R.string.artwork_no_logo)
                else -> "$LOGO_SOURCE · ${search.artist} · ${search.image?.width} × ${search.image?.height} PNG"
            }
        Text(note, style = MaterialTheme.typography.bodySmall)
        if (search.failed) {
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
                            ArtistArtworkStore.applyLogo(artist, uri)
                        } else if (bytes != null) {
                            ArtistArtworkStore.applyLogo(artist, bytes)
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
    if (ArtistArtworkStore.logoStamp(artist.name) != null) {
        TextButton(
            enabled = !busy,
            onClick = {
                ArtistArtworkStore.removeLogo(artist)
                onClose()
            },
        ) { Text(stringResource(R.string.artwork_use_text)) }
    }
}
