package me.spica27.spicamusic.addons.albumpage

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import me.spica27.spicamusic.R
import me.spica27.spicamusic.addons.library.AlbumsStyle
import me.spica27.spicamusic.addons.library.AlbumsStyledCard
import me.spica27.spicamusic.addons.library.SleeveSource
import me.spica27.spicamusic.addons.library.rememberAlbumsStyle
import me.spica27.spicamusic.common.entity.Album
import androidx.compose.ui.unit.Dp

/** More from [artist] always shows 3 albums per row, whatever the Albums view column setting is. */
private const val MoreFromColumns = 3

/**
 * Your Albums view settings (padding, gaps, corner, outline, text) with 3 columns. The card is the
 * same one as in the Albums grid, so at 3 per row it shows "Album name · 10 songs" on one line and
 * the corner is scaled for 3 per row the same way. The defaults of the Albums view are used if the
 * style is not ready.
 */
@Composable
internal fun rememberMoreFromStyle(): AlbumsStyle {
    val albums = rememberAlbumsStyle()
    return remember(albums) {
        AlbumsStyle(
            columns = MoreFromColumns,
            textTop = albums?.textTop ?: false,
            padding = albums?.padding ?: 16.dp,
            gapX = albums?.gapX ?: 12.dp,
            gapY = albums?.gapY ?: 12.dp,
            corner = albums?.corner ?: 28.dp,
            outline = albums?.outline ?: 0.dp,
            outlineAlpha = albums?.outlineAlpha ?: 1f,
            textPadH = albums?.textPadH ?: 10.dp,
            textPadV = albums?.textPadV ?: 10.dp,
            titleSize = albums?.titleSize ?: 14f,
            artistSize = albums?.artistSize ?: 12f,
            textGap = albums?.textGap ?: 2.dp,
            align = albums?.align ?: 0,
            outside = albums?.outside ?: false,
            progressive = albums?.progressive ?: false,
            blur = albums?.blur ?: 24f,
            tint = albums?.tint ?: 0.25f,
            line = albums?.line ?: 1.dp,
            lineAlpha = albums?.lineAlpha ?: 0.35f,
            titleFont = albums?.titleFont,
            artistFont = albums?.artistFont,
            sleeve = albums?.sleeve ?: false,
            sleeveAlpha = albums?.sleeveAlpha ?: 1f,
            sleeveSource = albums?.sleeveSource ?: SleeveSource(),
            recordBlurSpec = false,
        )
    }
}

/**
 * "More from [artist]" as a plain list of rows with 3 albums each (it does not scroll sideways).
 * Adds nothing when the artist has no other albums.
 */
internal fun LazyListScope.albumPageMoreFrom(
    artistName: String,
    albums: List<Album>,
    style: AlbumsStyle,
    titleAlign: TextAlign,
    // The title is styled as the info line, like the artist page's section titles.
    values: Map<AlbumPageOpt, Float>,
    titleSpacing: Dp,
    onAlbumClick: (Album) -> Unit,
) {
    if (albums.isEmpty()) return
    item(key = "more_from_title", contentType = "more_from_title") {
        AlbumPageInfoText(
            line = stringResource(R.string.more_from_artist, artistName),
            values = values,
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(start = style.padding, end = style.padding, top = titleSpacing, bottom = titleSpacing),
            textAlign = titleAlign,
        )
    }
    val rows = albums.chunked(MoreFromColumns)
    items(
        count = rows.size,
        key = { index -> "more_from_row_${rows[index].first().id}" },
        contentType = { "more_from_row" },
    ) { index ->
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(start = style.padding, end = style.padding, bottom = style.gapY),
            horizontalArrangement = Arrangement.spacedBy(style.gapX),
        ) {
            rows[index].forEach { album ->
                AlbumsStyledCard(
                    album = album,
                    style = style,
                    onClick = { onAlbumClick(album) },
                    modifier = Modifier.weight(1f),
                )
            }
            // A short last row keeps the same cell width, so the cards never stretch.
            repeat(MoreFromColumns - rows[index].size) { Spacer(Modifier.weight(1f)) }
        }
    }
}
