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
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import me.spica27.spicamusic.R
import me.spica27.spicamusic.addons.colorfulx.LocalPageTextPalette
import me.spica27.spicamusic.addons.colorfulx.rememberAlbumColors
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
    /** The albums' card colors, or null for no background. */
    private val back: SleeveColors?,
    private val alpha: Float,
    private val shape: Shape,
    /** AETHER's lit edge, when there is no Glasmio highlight. */
    private val litEdge: Boolean,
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
        if (back != null && box.width > 0f && box.height > 0f) {
            val board = SleeveBoards.of(this, layoutDirection, box, Rect.Zero, shape, shape, radius.dp.toPx(), litEdge, lip = false)
            val clip = Path().apply { addOutline(shape.createOutline(box, layoutDirection, this@with)) }
            translate(side, gap) {
                clipPath(clip) {
                    drawRect(back.board ?: Color.Black, size = box, alpha = alpha)
                    drawImage(
                        board,
                        colorFilter = ColorFilter.tint(Color.White),
                        alpha = alpha * if (back.board == null) 1f else 0.5f,
                    )
                }
            }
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

/** Exactly what a Sleeve album card takes for its background here ("Card colors"). */
@Composable
private fun rememberSongBack(song: Song): SleeveColors {
    val prefs = koinInject<PreferencesManager>()
    val opt = AlbumOpt.SleeveColor
    val flow = remember { prefs.getFloat(opt.key, opt.default) }
    val mode = flow.collectWarm("lib_" + opt.key.name, opt.default).value.toInt()
    // On album and artist pages with ColorfulX, a light shade over the page's own colors.
    val page = LocalPageTextPalette.current
    if (page != null) return SleeveColors(Color.Black.copy(alpha = 0.18f), page.first, page.second)
    val source = rememberSleeveSource(mode, null, null)
    val settings = source.cover ?: return source.theme ?: AetherColors
    val found =
        rememberAlbumColors(song.album, song.artist, songArtwork(song.mediaStoreId), settings) ?: return AetherColors
    val c = found.colors.first()
    return SleeveColors(Color(c.r, c.g, c.b), found.first, found.second)
}

/** Null while both the background and the highlight are off. The highlight needs Android 16. */
@Composable
internal fun rememberSongEdge(song: Song): SongEdge? {
    val v = rememberSongValues()
    val look = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.BAKLAVA) rememberSleeveEdge(v, SongEdgeOptions) else null
    val back = if (v.getValue(AlbumOpt.SongBack) >= 0.5f) rememberSongBack(song) else null
    val shape = listCornerShape(v.getValue(AlbumOpt.SongCorner).dp)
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
    return SongEdge(modifier, radius, back, v.getValue(AlbumOpt.SongAlpha) / 100f, shape, litEdge = look == null)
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
            val back = v.getValue(AlbumOpt.SongBack).toInt().coerceAtMost(1)
            key(AlbumOpt.SongBack) {
                AlbumsChips(
                    AlbumOpt.SongBack.label,
                    AlbumOpt.SongBack.key,
                    back,
                    listOf(R.string.albums_sleeve_off, R.string.albums_sleeve_same),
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
