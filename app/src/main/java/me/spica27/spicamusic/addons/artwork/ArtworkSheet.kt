package me.spica27.spicamusic.addons.artwork

import android.graphics.ImageDecoder
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.material3.LinearProgressIndicator
import android.widget.Toast
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import me.spica27.spicamusic.R
import me.spica27.spicamusic.common.entity.Album
import me.spica27.spicamusic.common.entity.Artist
import me.spica27.spicamusic.ui.navigation.LocalBackStack
import me.spica27.spicamusic.ui.navigation.ThumbnailsRoute

/** Set by the bottom bar menu, read by the artist page. */
internal object ArtworkUi {
    var open by mutableStateOf(false)
}

/** Placed on the artist page: shows the Artwork panel when the menu asks for it. */
@Composable
internal fun ArtistArtworkHost(artist: Artist) {
    DisposableEffect(artist.artistId) { onDispose { ArtworkUi.open = false } }
    if (ArtworkUi.open && ArtistArtworkStore.active) ArtworkSheet(artist.artworkTarget()) { ArtworkUi.open = false }
}

/** The same on the album page. */
@Composable
internal fun AlbumArtworkHost(album: Album) {
    DisposableEffect(album.id) { onDispose { ArtworkUi.open = false } }
    if (ArtworkUi.open && ArtistArtworkStore.active) ArtworkSheet(album.artworkTarget()) { ArtworkUi.open = false }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ArtworkSheet(
    target: ArtworkTarget,
    onClose: () -> Unit,
) {
    val context = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    val backStack = LocalBackStack.current
    var picked by remember { mutableStateOf<Uri?>(null) }
    var online by remember { mutableStateOf<OnlinePhoto?>(null) }
    var size by remember { mutableIntStateOf(0) }
    var progress by remember { mutableStateOf<Float?>(null) }
    var tab by remember { mutableIntStateOf(0) }
    var linkText by remember { mutableStateOf("") }
    val link = AppleAlbumLink.parse(linkText)
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val failed = stringResource(R.string.artwork_failed)
    val picker =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) {
                picked = uri
                online = null
                error = null
            }
        }
    val preview by produceState<ImageBitmap?>(null, picked) {
        value = null
        val uri = picked ?: return@produceState
        value =
            withContext(Dispatchers.IO) {
                runCatching {
                    ImageDecoder
                        .decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri)) { decoder, info, _ ->
                            val side = maxOf(info.size.width, info.size.height)
                            if (side > 600) {
                                decoder.setTargetSize(
                                    maxOf(1, info.size.width * 600 / side),
                                    maxOf(1, info.size.height * 600 / side),
                                )
                            }
                        }.asImageBitmap()
                }.getOrNull()
            }
    }
    ModalBottomSheet(onDismissRequest = onClose, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(stringResource(R.string.artwork_for, target.name), style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(R.string.artwork_tab_photo, R.string.artwork_tab_video, R.string.artwork_tab_logo).forEachIndexed { index, title ->
                    FilterChip(selected = tab == index, onClick = { tab = index }, label = { Text(stringResource(title)) })
                }
            }
            // For the exact edition of an album.
            if (target.isAlbum && tab != 2) {
                OutlinedTextField(
                    value = linkText,
                    onValueChange = {
                        linkText = it
                        online = null
                    },
                    label = { Text(stringResource(R.string.artwork_link)) },
                    singleLine = true,
                    isError = linkText.isNotBlank() && link == null,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            val setFolder = {
                onClose()
                backStack.add(ThumbnailsRoute)
                Unit
            }
            if (tab == 1) {
                ArtworkVideoTab(target, link, onClose, setFolder)
            } else if (tab == 2) {
                ArtworkLogoTab(target, onClose, setFolder)
            } else {
                OnlinePhotoPicker(
                    target = target,
                    link = link,
                    selected = online,
                    size = size,
                    enabled = !busy,
                    onSelect = {
                        online = it
                        size = it.source.sizes.last()
                        picked = null
                        error = null
                    },
                    onSize = { size = it },
                )
                preview?.let {
                    Image(
                        bitmap = it,
                        contentDescription = null,
                        modifier = Modifier.size(200.dp).clip(RoundedCornerShape(16.dp)),
                        contentScale = ContentScale.Crop,
                    )
                }
                OutlinedButton(onClick = { picker.launch(arrayOf("image/jpeg", "image/png", "image/webp")) }, enabled = !busy) {
                    Text(stringResource(R.string.artwork_from_files))
                }
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                val source = picked
                if (ArtworkFolder.label == null) {
                    Button(
                        onClick = {
                            onClose()
                            backStack.add(ThumbnailsRoute)
                        },
                    ) { Text(stringResource(R.string.artwork_set_folder)) }
                } else if (source != null || online != null) {
                    Button(
                        enabled = !busy,
                        onClick = {
                            busy = true
                            error = null
                            progress = null
                            scope.launch {
                                try {
                                    val photo = online
                                    if (photo != null) {
                                        val bytes = OnlinePhotos.download(photo.url(size)) { progress = it }
                                        val (width, height) = ArtistArtworkStore.apply(target, bytes)
                                        Toast.makeText(context, "$width × $height", Toast.LENGTH_SHORT).show()
                                    } else if (source != null) {
                                        ArtistArtworkStore.apply(target, source)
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
                    ) {
                        val label =
                            when {
                                busy -> R.string.artwork_saving
                                online != null -> R.string.artwork_download_apply
                                else -> R.string.artwork_apply
                            }
                        Text(stringResource(label))
                    }
                    if (busy && online != null) {
                        val value = progress
                        if (value == null) {
                            LinearProgressIndicator(Modifier.fillMaxWidth())
                        } else {
                            LinearProgressIndicator(progress = { value }, modifier = Modifier.fillMaxWidth())
                        }
                    }
                }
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
        }
    }
}
