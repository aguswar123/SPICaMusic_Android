package me.spica27.spicamusic.addons.albumpage

import me.spica27.spicamusic.addons.colorfulx.LocalPageTextPalette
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
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import com.kyant.backdrop.Backdrop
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
import me.spica27.spicamusic.addons.icons.Icon as CustomIcon
import me.spica27.spicamusic.addons.icons.customIconPainter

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
    backdrop: Backdrop? = null,
) {
    val playerViewModel = LocalPlayerViewModel.current
    val currentMediaItem by playerViewModel.currentMediaItem.collectAsStateWithLifecycle()
    val playingId = currentMediaItem?.mediaId
    val fromThisAlbum =
        remember(playingId, songs) {
            playingId != null && songs.any { it.mediaStoreId.toString() == playingId }
        }

    AlbumPageButtonsRow(
        songs = songs,
        fromThisPage = fromThisAlbum,
        onPlayClick = { if (fromThisAlbum) viewModel.togglePlayPause() else viewModel.playAll() },
        values = values,
        modifier = modifier,
        backdrop = backdrop,
    )
}

/** The two buttons themselves, also used by the artist page. */
@Composable
internal fun AlbumPageButtonsRow(
    songs: List<Song>,
    fromThisPage: Boolean,
    onPlayClick: () -> Unit,
    values: Map<AlbumPageOpt, Float>,
    modifier: Modifier = Modifier,
    backdrop: Backdrop? = null,
) {
    val playerViewModel = LocalPlayerViewModel.current
    val isPlaying by playerViewModel.isPlaying.collectAsStateWithLifecycle()

    val playWeight = values.getValue(AlbumPageOpt.PlayWeight).coerceAtLeast(0.1f)
    val height = values.getValue(AlbumPageOpt.ButtonHeight)
    val corner = values.getValue(AlbumPageOpt.ButtonCorner)
    val iconSize = values.getValue(AlbumPageOpt.ButtonIcon)
    val shape = remember(corner) { RoundedRectangle(corner.dp, RoundedCornerStyle.Continuous) }

    val gap = values.getValue(AlbumPageOpt.ButtonGap).dp
    // With a backdrop both buttons are the same liquid glass, so there are no two colors.
    val glass = if (backdrop != null) buttonGlassSpec(values) else null

    Row(
        modifier = modifier.fillMaxWidth().padding(horizontal = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(gap),
    ) {
        AlbumPageButton(
            text = stringResource(R.string.album_page_play),
            icon = if (isPlaying && fromThisPage) Icons.Default.Pause else Icons.Default.PlayArrow,
            iconId = if (isPlaying && fromThisPage) "page.pause" else "page.play",
            primary = true,
            height = height,
            iconSize = iconSize,
            shape = shape,
            backdrop = backdrop,
            glass = glass,
            onClick = onPlayClick,
            modifier = Modifier.weight(playWeight),
        )
        AlbumPageButton(
            text = stringResource(R.string.album_page_shuffle),
            icon = Icons.Default.Shuffle,
            iconId = "page.mix",
            primary = false,
            height = height,
            iconSize = iconSize,
            shape = shape,
            backdrop = backdrop,
            glass = glass,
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
    iconId: String,
    primary: Boolean,
    height: Float,
    iconSize: Float,
    shape: androidx.compose.ui.graphics.Shape,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    backdrop: Backdrop? = null,
    glass: AlbumGlassSpec? = null,
) {
    if (backdrop != null && glass != null) {
        val color =
            LocalPageTextPalette.current?.first
                ?: if (isDarkGlassTint(glass.tintMode)) Color.White else Color(0xFF1C1C1C)
        val glassShape = remember(glass.corner) { RoundedCornerShape(glass.corner.dp) }
        Box(modifier.height(height.dp)) {
            Box(Modifier.matchParentSize().albumGlass(backdrop, glass))
            Row(
                modifier = Modifier.fillMaxSize().clip(glassShape).clickHighlight(onClick = onClick),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            ) {
                AlbumPageButtonLabel(text, icon, iconId, iconSize, color)
            }
        }
        return
    }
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
        AlbumPageButtonLabel(text, icon, iconId, iconSize, content)
    }
}

@Composable
private fun AlbumPageButtonLabel(
    text: String,
    icon: ImageVector,
    iconId: String,
    iconSize: Float,
    color: Color,
) {
    val custom = customIconPainter(iconId) // Custom icons add-on
    if (custom != null) {
        CustomIcon(custom, contentDescription = null, modifier = Modifier.size(iconSize.dp), tint = color)
    } else {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(iconSize.dp),
            tint = color,
        )
    }
    Text(
        text = text,
        fontSize = 15.sp,
        fontWeight = FontWeight.SemiBold,
        color = color,
        maxLines = 1,
    )
}
