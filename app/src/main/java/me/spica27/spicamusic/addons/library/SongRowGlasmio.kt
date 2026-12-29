package me.spica27.spicamusic.addons.library

import android.os.Build
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import me.spica27.spicamusic.R
import me.spica27.spicamusic.addons.core.collectWarm
import me.spica27.spicamusic.artwork.songArtwork
import me.spica27.spicamusic.common.entity.Song
import me.spica27.spicamusic.core.preferences.PreferencesManager
import me.spica27.spicamusic.ui.about.AboutSectionCard
import org.koin.compose.koinInject

private val SongEdgeOptions =
    SleeveEdgeOpts(
        AlbumOpt.SongOn, AlbumOpt.SongLight, AlbumOpt.SongCustom, AlbumOpt.SongType, AlbumOpt.SongWidth,
        AlbumOpt.SongOpacity, AlbumOpt.SongAngle, AlbumOpt.SongFalloff, AlbumOpt.SongEdges, AlbumOpt.SongOutline,
    )
internal val SongOpts = SongEdgeOptions.all + AlbumOpt.SongCorner

// The box around a row, from the row's own edges.
private val SideGap = 12.dp
private val RowGap = 3.dp

/** The highlight of one song row. */
internal class SongEdge(
    val modifier: Modifier,
    private val radius: Float,
) {
    /** The playing song's tint, kept inside the box. */
    fun fill(
        scope: DrawScope,
        color: Color,
    ) = with(scope) {
        val side = SideGap.toPx()
        val gap = RowGap.toPx()
        drawRoundRect(color, Offset(side, gap), Size(size.width - side * 2, size.height - gap * 2), CornerRadius(radius.dp.toPx()))
    }
}

@Composable
private fun rememberSongValues(): Map<AlbumOpt, Float> {
    val prefs = koinInject<PreferencesManager>()
    return SongOpts.associateWith { opt ->
        val flow = remember(opt) { prefs.getFloat(opt.key, opt.default) }
        flow.collectWarm("lib_" + opt.key.name, opt.default).value
    }
}

/** Null while off, and below Android 16. */
@Composable
internal fun rememberSongEdge(song: Song): SongEdge? {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.BAKLAVA) return null
    val v = rememberSongValues()
    val look = rememberSleeveEdge(v, SongEdgeOptions) ?: return null
    val tint =
        if (look.light == SleeveLightCover) rememberCoverLight(songArtwork(song.mediaStoreId))?.color else null
    val radius = v.getValue(AlbumOpt.SongCorner)
    val modifier =
        Modifier.drawWithContent {
            drawContent()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.BAKLAVA) {
                inset(SideGap.toPx(), RowGap.toPx()) {
                    SleeveGlasmioEdge.outline(this, radius.dp.toPx(), look)
                    SleeveGlasmioEdge.draw(this, radius.dp.toPx(), look, tint)
                }
            }
        }
    return SongEdge(modifier, radius)
}

/** Shown on both the album page and the artist page settings; they share these values. */
@Composable
internal fun SongEdgeSettings() {
    val prefs = koinInject<PreferencesManager>()
    val scope = rememberCoroutineScope()
    val v = rememberSongValues()
    AboutSectionCard(title = stringResource(R.string.albums_sleeve_songs)) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
            Text(stringResource(R.string.albums_sleeve_songs_hint))
            EdgeSection(R.string.albums_sleeve_songs, v, SongEdgeOptions, albumColor = false)
            if (v.getValue(AlbumOpt.SongOn) >= 0.5f) {
                key(AlbumOpt.SongCorner) { AlbumsSlider(AlbumOpt.SongCorner, v.getValue(AlbumOpt.SongCorner)) }
                TextButton(onClick = { scope.launch { SongOpts.forEach { prefs.setFloat(it.key, it.default) } } }) {
                    Text(stringResource(R.string.albums_sleeve_songs_reset))
                }
            }
        }
    }
}
