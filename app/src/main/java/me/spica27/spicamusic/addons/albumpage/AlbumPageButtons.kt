package me.spica27.spicamusic.addons.albumpage

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kyant.shapes.RoundedCornerStyle
import com.kyant.shapes.RoundedRectangle
import me.spica27.spicamusic.R
import me.spica27.spicamusic.common.entity.Song
import me.spica27.spicamusic.ui.albumdetail.AlbumDetailViewModel
import me.spica27.spicamusic.ui.player.LocalPlayerViewModel
import me.spica27.spicamusic.ui.widget.clickHighlight

/**
 * The Play and Shuffle buttons of the new album page.
 * Play turns into Pause while this album is playing. Shuffle plays the album in random order.
 */
@Composable
internal fun AlbumPageButtons(
    songs: List<Song>,
    viewModel: AlbumDetailViewModel,
    values: Map<AlbumPageOpt, Float>,
    modifier: Modifier = Modifier,
) {
    val playerViewModel = LocalPlayerViewModel.current
    val currentMediaItem by playerViewModel.currentMediaItem.collectAsStateWithLifecycle()
    val isPlaying by playerViewModel.isPlaying.collectAsStateWithLifecycle()
    val playingId = currentMediaItem?.mediaId
    val fromThisAlbum =
        remember(playingId, songs) {
            playingId != null && songs.any { it.mediaStoreId.toString() == playingId }
        }

    val playWeight = values.getValue(AlbumPageOpt.PlayWeight).coerceAtLeast(0.1f)
    val height = values.getValue(AlbumPageOpt.ButtonHeight)
    val corner = values.getValue(AlbumPageOpt.ButtonCorner)
    val iconSize = values.getValue(AlbumPageOpt.ButtonIcon)
    val shape = remember(corner) { RoundedRectangle(corner.dp, RoundedCornerStyle.Continuous) }

    Row(
        modifier = modifier.fillMaxWidth().padding(horizontal = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        AlbumPageButton(
            text = stringResource(R.string.album_page_play),
            icon = if (isPlaying && fromThisAlbum) Icons.Default.Pause else Icons.Default.PlayArrow,
            primary = true,
            height = height,
            iconSize = iconSize,
            shape = shape,
            onClick = { if (fromThisAlbum) viewModel.togglePlayPause() else viewModel.playAll() },
            modifier = Modifier.weight(playWeight),
        )
        AlbumPageButton(
            text = stringResource(R.string.album_page_shuffle),
            icon = Icons.Default.Shuffle,
            primary = false,
            height = height,
            iconSize = iconSize,
            shape = shape,
            onClick = {
                if (songs.isNotEmpty()) {
                    playerViewModel.updatePlaylistWithSongs(songs.shuffled(), autoStart = true)
                }
            },
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun AlbumPageButton(
    text: String,
    icon: ImageVector,
    primary: Boolean,
    height: Float,
    iconSize: Float,
    shape: androidx.compose.ui.graphics.Shape,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val container = if (primary) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondaryContainer
    val content = if (primary) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSecondaryContainer
    Row(
        modifier =
            modifier
                .height(height.dp)
                .clip(shape)
                .background(container)
                .clickHighlight(onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(iconSize.dp),
            tint = content,
        )
        Text(
            text = text,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            color = content,
            maxLines = 1,
        )
    }
}
