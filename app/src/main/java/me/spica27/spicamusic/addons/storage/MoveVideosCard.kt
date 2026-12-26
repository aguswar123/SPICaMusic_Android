package me.spica27.spicamusic.addons.storage

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import kotlinx.coroutines.flow.first
import me.spica27.spicamusic.R
import me.spica27.spicamusic.addons.artwork.ArtworkFolder
import me.spica27.spicamusic.addons.artwork.VideoMove
import me.spica27.spicamusic.addons.artwork.artworkTarget
import me.spica27.spicamusic.storage.api.IAlbumRepository
import me.spica27.spicamusic.storage.api.IArtistRepository
import me.spica27.spicamusic.ui.listeningstats.StatsCard
import me.spica27.spicamusic.ui.listeningstats.StatsCardTitle
import org.koin.compose.koinInject

/** Asks first, then moves the old app copies of videos to the user's folder. */
@Composable
internal fun MoveVideosCard() {
    val context = LocalContext.current.applicationContext
    val albums = koinInject<IAlbumRepository>()
    val artists = koinInject<IArtistRepository>()
    val state = VideoMove.state
    var ask by remember { mutableStateOf(false) }
    val hasFolder = ArtworkFolder.label != null
    StatsCard {
        StatsCardTitle(R.string.storage_move_title)
        if (state != null) {
            Text(
                if (state.running) {
                    stringResource(R.string.storage_move_progress, state.done, state.total)
                } else {
                    stringResource(R.string.storage_move_done, state.moved, state.kept)
                },
                style = MaterialTheme.typography.bodySmall,
            )
        }
        if (!hasFolder) {
            Text(stringResource(R.string.storage_move_no_folder), style = MaterialTheme.typography.bodySmall)
        }
        Button(onClick = { ask = true }, enabled = hasFolder && state?.running != true) {
            Text(stringResource(R.string.storage_move_title))
        }
    }
    if (ask) {
        AlertDialog(
            onDismissRequest = { ask = false },
            title = { Text(stringResource(R.string.storage_move_title)) },
            text = { Text(stringResource(R.string.storage_move_confirm)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        ask = false
                        VideoMove.start(context) {
                            artists.getAllArtistsFlow().first().map { it.artworkTarget() } +
                                albums.getAllAlbumsFlow().first().map { it.artworkTarget() }
                        }
                    },
                ) { Text(stringResource(R.string.storage_move_yes)) }
            },
            dismissButton = { TextButton(onClick = { ask = false }) { Text(stringResource(R.string.storage_move_cancel)) } },
        )
    }
}
