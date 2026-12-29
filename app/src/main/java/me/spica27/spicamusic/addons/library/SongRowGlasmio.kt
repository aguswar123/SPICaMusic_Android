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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import me.spica27.spicamusic.R
import me.spica27.spicamusic.addons.colorfulx.LocalPageTextPalette
import me.spica27.spicamusic.addons.colorfulx.rememberHomeLook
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
internal val SongOpts = SongEdgeOptions.all + listOf(AlbumOpt.SongCorner, AlbumOpt.SongBack, AlbumOpt.SongAlpha)

// The box around a row, from the row's own edges.
private val SideGap = 12.dp
private val RowGap = 3.dp

/** The box of one song row: its background, its highlight or both. */
internal class SongEdge(
    val modifier: Modifier,
    private val radius: Float,
    /** The card background, top and bottom color, or null for none. */
    private val back: Pair<Color, Color>?,
    private val alpha: Float,
) {
    /** The background and the playing song's tint, kept inside the box. */
    fun fill(
        scope: DrawScope,
        color: Color,
    ) = with(scope) {
        val side = SideGap.toPx()
        val gap = RowGap.toPx()
        val at = Offset(side, gap)
        val box = Size(size.width - side * 2, size.height - gap * 2)
        val round = CornerRadius(radius.dp.toPx())
        if (back != null) {
            drawRoundRect(Brush.verticalGradient(listOf(back.first, back.second)), at, box, round, alpha = alpha)
        }
        drawRoundRect(color, at, box, round)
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

/** AETHER's board greys, or the colors the Sleeve cards would take here. */
@Composable
private fun rememberSongBack(mode: Int): Pair<Color, Color>? {
    if (mode == 0) return null
    val aether = Color(0xFF1C1C1C) to Color(0xFF121212)
    if (mode == 1) return aether
    // On album and artist pages with ColorfulX, a light shade over the page's own colors.
    if (LocalPageTextPalette.current != null) {
        val shade = Color.Black.copy(alpha = 0.18f)
        return shade to shade
    }
    val color = rememberHomeLook()?.colors?.first() ?: return aether
    val flat = Color(color.r, color.g, color.b)
    return flat to flat
}

/** Null while both the background and the highlight are off. The highlight needs Android 16. */
@Composable
internal fun rememberSongEdge(song: Song): SongEdge? {
    val v = rememberSongValues()
    val look = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.BAKLAVA) rememberSleeveEdge(v, SongEdgeOptions) else null
    val back = rememberSongBack(v.getValue(AlbumOpt.SongBack).toInt())
    if (look == null && back == null) return null
    val tint =
        if (look?.light == SleeveLightCover) rememberCoverLight(songArtwork(song.mediaStoreId))?.color else null
    val radius = v.getValue(AlbumOpt.SongCorner)
    val modifier =
        if (look == null) {
            Modifier
        } else {
            Modifier.drawWithContent {
                drawContent()
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.BAKLAVA) {
                    inset(SideGap.toPx(), RowGap.toPx()) {
                        SleeveGlasmioEdge.outline(this, radius.dp.toPx(), look)
                        SleeveGlasmioEdge.draw(this, radius.dp.toPx(), look, tint)
                    }
                }
            }
        }
    return SongEdge(modifier, radius, back, v.getValue(AlbumOpt.SongAlpha) / 100f)
}

/** Part of Song view settings. The album and artist pages use these values too. */
@Composable
internal fun SongEdgeSettings() {
    val prefs = koinInject<PreferencesManager>()
    val scope = rememberCoroutineScope()
    val v = rememberSongValues()
    AboutSectionCard(title = stringResource(R.string.albums_sleeve_songs)) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
            Text(stringResource(R.string.albums_sleeve_songs_hint))
            EdgeSection(R.string.albums_sleeve_songs, v, SongEdgeOptions, albumColor = false)
            val back = v.getValue(AlbumOpt.SongBack).toInt()
            key(AlbumOpt.SongBack) {
                AlbumsChips(
                    AlbumOpt.SongBack.label,
                    AlbumOpt.SongBack.key,
                    back,
                    listOf(R.string.albums_sleeve_off, R.string.albums_sleeve_default, R.string.albums_sleeve_theme),
                )
            }
            if (back > 0) key(AlbumOpt.SongAlpha) { AlbumsSlider(AlbumOpt.SongAlpha, v.getValue(AlbumOpt.SongAlpha)) }
            if (back > 0 || v.getValue(AlbumOpt.SongOn) >= 0.5f) {
                key(AlbumOpt.SongCorner) { AlbumsSlider(AlbumOpt.SongCorner, v.getValue(AlbumOpt.SongCorner)) }
                TextButton(onClick = { scope.launch { SongOpts.forEach { prefs.setFloat(it.key, it.default) } } }) {
                    Text(stringResource(R.string.albums_sleeve_songs_reset))
                }
            }
        }
    }
}
