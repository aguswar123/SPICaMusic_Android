// SPDX-License-Identifier: AGPL-3.0-or-later
// The song's artists as pills above the song parts.
package me.spica27.spicamusic.addons.player

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import me.spica27.spicamusic.R
import me.spica27.spicamusic.addons.colorfulx.LocalPlayerInk
import me.spica27.spicamusic.common.entity.LyricItem
import me.spica27.spicamusic.ui.player.LyricsViewModel
import org.koin.compose.viewmodel.koinActivityViewModel

/** How far one row of pills stands above the next. */
internal val CodaPillRow = 27.dp

/**
 * [partsShare] is how much of the song parts' row shows under this one, 0 to 1. Songs without
 * part labels have no such row, and the artists take its place.
 */
@Composable
internal fun CodaArtistPills(
    padding: Dp,
    partsShare: Float,
    modifier: Modifier = Modifier,
) {
    val cast = rememberCodaCast()
    if (cast.singers.isEmpty()) return
    val lyrics: LyricsViewModel = koinActivityViewModel()
    val state by lyrics.uiState.collectAsStateWithLifecycle()
    val items = state.displayed?.items.orEmpty()
    val hasParts =
        remember(items) {
            items.any { line ->
                val part =
                    when (line) {
                        is LyricItem.NormalLyric -> line.songPart
                        is LyricItem.WordsLyric -> line.songPart
                    }
                !part.isNullOrBlank()
            }
        }
    var picking by remember(state.currentMediaStoreId) { mutableStateOf(false) }
    if (picking) CodaVoiceDialog(cast) { picking = false }
    val ink = LocalPlayerInk.current
    LazyRow(
        modifier.offset(y = if (hasParts) -CodaPillRow * partsShare else 0.dp).fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = padding),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
    ) {
        items(cast.singers) { name ->
            Box(
                Modifier
                    .height(21.dp)
                    .clip(CircleShape)
                    .background(ink.copy(alpha = 0.16f))
                    .padding(horizontal = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    name,
                    color = ink,
                    fontSize = 11.sp,
                    lineHeight = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        // Shown until every voice of the lyrics has an artist.
        if (cast.unplaced) {
            item {
                Box(
                    Modifier
                        .height(21.dp)
                        .clip(CircleShape)
                        .background(ink.copy(alpha = 0.3f))
                        .clickable(onClickLabel = stringResource(R.string.coda_singer_pick)) { picking = true }
                        .padding(horizontal = 12.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("+", color = ink, fontSize = 14.sp, lineHeight = 16.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
