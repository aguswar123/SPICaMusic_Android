package me.spica27.spicamusic.addons.library

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import me.spica27.spicamusic.R
import me.spica27.spicamusic.addons.colorfulx.LocalPageTextPalette
import me.spica27.spicamusic.addons.core.collectWarm
import me.spica27.spicamusic.artwork.songArtwork
import me.spica27.spicamusic.common.entity.Song
import me.spica27.spicamusic.core.preferences.PreferencesManager
import me.spica27.spicamusic.ui.about.AboutSectionCard
import org.koin.compose.koinInject

/** Song view's one setting: give rows the Sleeve album card look. */
internal val SongOpts = listOf(AlbumOpt.SongBack)

// The Album view settings a row takes over.
private val CardOpts =
    listOf(
        AlbumOpt.Columns, AlbumOpt.Corner, AlbumOpt.Outline, AlbumOpt.OutlineAlpha,
        AlbumOpt.SleeveAlpha, AlbumOpt.SleeveColor,
    ) + OuterEdgeOpts.all + InnerEdgeOpts.all

// The box around a row, from the row's own edges.
private val SideGap = 12.dp
private val RowGap = 3.dp

/** A song row drawn as an album card. */
internal class SongEdge(
    private val colors: SleeveColors,
    private val alpha: Float,
    private val radius: Dp,
    private val shape: Shape,
    private val outline: Dp,
    private val outlineAlpha: Float,
    private val outer: SleeveGlasmio?,
    private val outerTint: Color?,
    private val glow: ImageBitmap?,
    /** The cover's highlight, for rows that show a cover. */
    val cover: Modifier,
) {
    /** The highlight and its dark outline, over the row. */
    val modifier: Modifier =
        if (outer == null) {
            Modifier
        } else {
            Modifier.drawWithContent {
                drawContent()
                inset(SideGap.toPx(), RowGap.toPx()) {
                    SleeveGlasmioEdge.outline(this, radius.toPx(), outer, allRound = true)
                    SleeveGlasmioEdge.draw(this, radius.toPx(), outer, outerTint)
                }
            }
        }

    /** The card face and the playing song's tint, behind the row. */
    fun fill(
        scope: DrawScope,
        playing: Color,
    ) = with(scope) {
        val side = SideGap.toPx()
        val gap = RowGap.toPx()
        val box = Size(size.width - side * 2, size.height - gap * 2)
        if (box.width <= 0f || box.height <= 0f) return@with
        val light = colors.board != null && colors.board.luminance() > 0.5f
        val ownEdge = outer == null && outline <= 0.dp
        val board = SleeveBoards.of(this, layoutDirection, box, Rect.Zero, shape, shape, radius.toPx(), ownEdge, lip = false)
        val corners = shape.createOutline(box, layoutDirection, this)
        val clip = Path().apply { addOutline(corners) }
        translate(side, gap) {
            clipPath(clip) {
                drawSleeveFace(board, colors, alpha)
                if (glow != null && !light) {
                    val reach = (box.height * 0.6f).toInt()
                    drawImage(
                        glow, IntOffset.Zero, IntSize(glow.width, glow.height),
                        IntOffset(0, box.height.toInt() - reach), IntSize(box.width.toInt(), reach * 2),
                        alpha = 0.17f, blendMode = BlendMode.Plus, filterQuality = FilterQuality.Low,
                    )
                }
            }
        }
        drawRoundRect(playing, Offset(side, gap), box, CornerRadius(radius.toPx()))
        if (outer == null && outline > 0.dp) {
            translate(side, gap) { drawOutline(corners, Color.White, alpha = outlineAlpha, style = Stroke(outline.toPx())) }
        }
    }
}

@Composable
private fun rememberOptValues(options: List<AlbumOpt>): Map<AlbumOpt, Float> {
    val prefs = koinInject<PreferencesManager>()
    return options.associateWith { opt ->
        val flow = remember(opt) { prefs.getFloat(opt.key, opt.default) }
        flow.collectWarm("lib_" + opt.key.name, opt.default).value
    }
}

/** Null while "Album card style" is off. */
@Composable
internal fun rememberSongEdge(song: Song): SongEdge? {
    if (rememberOptValues(SongOpts).getValue(AlbumOpt.SongBack) < 0.5f) return null
    val v = rememberOptValues(CardOpts)
    val artwork = songArtwork(song.mediaStoreId)
    val outer = rememberSleeveEdge(v, OuterEdgeOpts)
    val inner = rememberSleeveEdge(v, InnerEdgeOpts)
    val source = rememberSleeveSource(v.getValue(AlbumOpt.SleeveColor).toInt(), outer, inner)
    // The page's own colors win on album and artist pages, as for the cards.
    val colors =
        if (LocalPageTextPalette.current != null) {
            rememberSleeveColors(song.album, song.artist, artwork, SleeveSource())
        } else {
            rememberSleeveColors(song.album, song.artist, artwork, source)
        }
    val light = rememberCoverLight(artwork)
    val outerTint = rememberEdgeTint(song.album, song.artist, artwork, source, outer, light?.color)
    val innerTint = rememberEdgeTint(song.album, song.artist, artwork, source, inner, light?.color)
    val columns = if (v.getValue(AlbumOpt.Columns) >= 3f) 3 else 2
    val radius = v.getValue(AlbumOpt.Corner).dp * AlbumCornerRef / columns
    val shape = listCornerShape(radius)
    val cover =
        if (inner == null) {
            Modifier
        } else {
            Modifier.drawWithContent {
                drawContent()
                // The cover's own corner, from how Song view clips it.
                val corner = (radius - 8.dp).coerceAtLeast(0.dp).toPx()
                SleeveGlasmioEdge.outline(this, corner, inner)
                SleeveGlasmioEdge.draw(this, corner, inner, innerTint)
            }
        }
    return SongEdge(
        colors, v.getValue(AlbumOpt.SleeveAlpha) / 100f, radius, shape,
        v.getValue(AlbumOpt.Outline).dp, v.getValue(AlbumOpt.OutlineAlpha) / 100f,
        outer, outerTint, light?.glow, cover,
    )
}

/** Part of Song view settings. The album and artist pages use it too. */
@Composable
internal fun SongEdgeSettings() {
    val v = rememberOptValues(SongOpts)
    AboutSectionCard(title = stringResource(R.string.albums_sleeve_songs)) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
            Text(stringResource(R.string.albums_sleeve_songs_hint))
            key(AlbumOpt.SongBack) {
                AlbumsChips(
                    AlbumOpt.SongBack.label,
                    AlbumOpt.SongBack.key,
                    v.getValue(AlbumOpt.SongBack).toInt().coerceAtMost(1),
                    listOf(R.string.albums_sleeve_off, R.string.albums_sleeve_on),
                )
            }
        }
    }
}
