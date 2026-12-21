package me.spica27.spicamusic.addons.albumpage

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import me.spica27.spicamusic.addons.mainscreen.AddonBarSpace
import me.spica27.spicamusic.addons.mainscreen.rememberMainScreenUiActive
import me.spica27.spicamusic.artwork.artwork
import me.spica27.spicamusic.common.entity.Album
import me.spica27.spicamusic.ui.albumdetail.AlbumDetailScreen
import me.spica27.spicamusic.ui.albumdetail.AlbumDetailViewModel
import me.spica27.spicamusic.ui.navigation.LocalBackStack
import me.spica27.spicamusic.ui.navigation.SongMenuRoute
import me.spica27.spicamusic.ui.widget.AudioCover
import me.spica27.spicamusic.ui.widget.artistDisplay
import me.spica27.spicamusic.ui.widget.clickHighlight
import me.spica27.spicamusic.ui.widget.rememberIOSOverScrollEffect
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf
import kotlin.math.roundToInt

/**
 * Hook target for AppEntryProvider: the new album page while the Main screen UI is on,
 * the original album page otherwise.
 */
@Composable
fun AlbumPageOrOriginal(album: Album) {
    if (rememberMainScreenUiActive() == true) AlbumPageScreen(album) else AlbumDetailScreen(album)
}

/**
 * New album page: the 3:4 cover, the title block, the Play and Shuffle buttons and the info bubbles.
 * The real song list, More from and the scroll effects follow in the next patches, so the song list below
 * is only a plain temporary one.
 */
@Composable
fun AlbumPageScreen(album: Album) {
    val backStack = LocalBackStack.current
    val viewModel: AlbumDetailViewModel =
        koinViewModel(key = "AlbumDetailViewModel_${album.id}") { parametersOf(album.id) }
    val songs by viewModel.songs.collectAsStateWithLifecycle()
    val v = rememberAlbumPageValues()

    val coverArtwork = remember(album) { album.artwork() }
    val nameSize = v.getValue(AlbumPageOpt.NameSize)
    val artistSize = v.getValue(AlbumPageOpt.ArtistSize)
    val nameGap = v.getValue(AlbumPageOpt.NameGap)
    val titleY = v.getValue(AlbumPageOpt.TitleY)
    val showArtist = v.getValue(AlbumPageOpt.ShowArtist) >= 0.5f
    val place = v.getValue(AlbumPageOpt.TextAlign).roundToInt()
    val bubblePos = bubblePosOf(v)
    val horizontal =
        when (place) {
            0 -> Alignment.Start
            2 -> Alignment.End
            else -> Alignment.CenterHorizontally
        }
    val textAlign =
        when (place) {
            0 -> TextAlign.Start
            2 -> TextAlign.End
            else -> TextAlign.Center
        }

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
        overscrollEffect = rememberIOSOverScrollEffect(Orientation.Vertical),
        contentPadding = PaddingValues(0.dp),
    ) {
        // The cover reaches the top of the screen. The title position slider changes its height
        // in the list, so everything below moves with the title. The cover keeps its full size and
        // is simply drawn behind the title when the title moves up.
        item(key = "cover", contentType = "cover") {
            AudioCover(
                artwork = coverArtwork,
                modifier = Modifier.fillMaxWidth().aspectRatio(3f / 4f).shiftBelow(titleY.dp),
            )
        }
        if (bubblePos == AlbumBubblePos.OnCover) {
            item(key = "bubbles", contentType = "bubbles") {
                AlbumPageBubbles(album = album, songs = songs, values = v, onCover = true)
            }
        }
        item(key = "title", contentType = "title") {
            Column(
                modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 18.dp),
                horizontalAlignment = horizontal,
            ) {
                Text(
                    text = album.title,
                    fontSize = nameSize.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = textAlign,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                if (showArtist) {
                    Text(
                        text = album.artistDisplay(),
                        fontSize = artistSize.sp,
                        fontWeight = FontWeight.Medium,
                        textAlign = textAlign,
                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f),
                        modifier = Modifier.padding(top = nameGap.dp),
                    )
                }
            }
        }
        if (bubblePos == AlbumBubblePos.AboveButtons) {
            item(key = "bubbles", contentType = "bubbles") {
                AlbumPageBubbles(
                    album = album,
                    songs = songs,
                    values = v,
                    onCover = false,
                    modifier = Modifier.padding(top = 14.dp),
                )
            }
        }
        item(key = "buttons", contentType = "buttons") {
            AlbumPageButtons(
                songs = songs,
                viewModel = viewModel,
                values = v,
                modifier = Modifier.padding(top = 16.dp),
            )
        }
        if (bubblePos == AlbumBubblePos.BelowButtons) {
            item(key = "bubbles", contentType = "bubbles") {
                AlbumPageBubbles(
                    album = album,
                    songs = songs,
                    values = v,
                    onCover = false,
                    modifier = Modifier.padding(top = 14.dp),
                )
            }
        }
        // Temporary plain list (replaced by the real song list in a later patch).
        item(key = "list_gap", contentType = "gap") {
            Spacer(Modifier.height(16.dp))
        }
        items(
            count = songs.size,
            key = { index -> songs[index].mediaStoreId },
            contentType = { "song" },
        ) { index ->
            val song = songs[index]
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .clickHighlight(onClick = { viewModel.playSongInList(song) })
                        .padding(start = 20.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = song.displayName,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).padding(vertical = 14.dp),
                )
                IconButton(onClick = { backStack.add(SongMenuRoute(song)) }) {
                    Icon(Icons.Default.MoreVert, contentDescription = null)
                }
            }
        }
        item(key = "bottom_space", contentType = "space") { AddonBarSpace() }
    }
}

/**
 * Changes the height this item takes in the list by [shift] without moving or resizing its content:
 * a negative value lets the next items slide up over it, a positive value adds space below it.
 */
private fun Modifier.shiftBelow(shift: Dp): Modifier =
    layout { measurable, constraints ->
        val placeable = measurable.measure(constraints)
        val dy = shift.roundToPx()
        layout(placeable.width, (placeable.height + dy).coerceAtLeast(0)) { placeable.place(0, 0) }
    }
