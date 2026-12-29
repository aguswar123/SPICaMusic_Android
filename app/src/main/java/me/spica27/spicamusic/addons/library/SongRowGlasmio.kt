package me.spica27.spicamusic.addons.library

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
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import me.spica27.spicamusic.R
import me.spica27.spicamusic.addons.colorfulx.LocalPageTextPalette
import me.spica27.spicamusic.addons.core.collectWarm
import me.spica27.spicamusic.artwork.songArtwork
import me.spica27.spicamusic.common.entity.Song
import me.spica27.spicamusic.core.preferences.PreferencesManager
import me.spica27.spicamusic.ui.about.AboutSectionCard
import org.koin.compose.koinInject

/** Song view's one setting: give rows the Sleeve album card look. */
internal val SongOpts =
    listOf(AlbumOpt.SongBack, AlbumOpt.SongDarkOutline, AlbumOpt.SongDarkWidth, AlbumOpt.SongDarkFalloff,
        AlbumOpt.SongRadius, AlbumOpt.SongSide)

// The Album view settings a row takes over.
private val CardOpts =
    listOf(
        AlbumOpt.Columns, AlbumOpt.Corner, AlbumOpt.Outline, AlbumOpt.OutlineAlpha,
        AlbumOpt.SleeveAlpha, AlbumOpt.SleeveColor,
    ) + OuterEdgeOpts.all + InnerEdgeOpts.all

// The box around a row, from the row's own top and bottom. The side gap is a setting, and the
// row's content already leaves room for the default one.
private val DefaultSide = 12.dp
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
    private val dark: SleeveGlasmio,
    private val rowOutline: RowOutline,
    private val sideGap: Dp,
    /** The cover's highlight, for rows that show a cover. */
    val cover: Modifier,
) {
    /** The highlight and its dark outline, over the row. */
    val modifier: Modifier =
        Modifier.drawWithContent {
            drawContent()
            inset(sideGap.toPx(), RowGap.toPx()) {
                SleeveGlasmioEdge.outline(this, radius.toPx(), dark, rowOutline)
                if (outer != null) SleeveGlasmioEdge.draw(this, radius.toPx(), outer, outerTint)
            }
        }
            // A wider gap moves the content in with the box, after the drawing above.
            .padding(horizontal = (sideGap - DefaultSide).coerceAtLeast(0.dp))

    /** The card face and the playing song's tint, behind the row. */
    fun fill(
        scope: DrawScope,
        playing: Color,
    ) = with(scope) {
        val side = sideGap.toPx()
        val gap = RowGap.toPx()
        val box = Size(size.width - side * 2, size.height - gap * 2)
        if (box.width <= 0f || box.height <= 0f) return@with
        val ownEdge = outer == null && outline <= 0.dp
        val board = SleeveBoards.of(this, layoutDirection, box, Rect.Zero, shape, shape, radius.toPx(), ownEdge, lip = false)
        val corners = shape.createOutline(box, layoutDirection, this)
        val clip = Path().apply { addOutline(corners) }
        translate(side, gap) {
            clipPath(clip) {
                drawSleeveFace(board, colors, alpha)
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
    val own = rememberOptValues(SongOpts)
    if (own.getValue(AlbumOpt.SongBack) < 0.5f) return null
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
    val wantsArt = outer?.light == SleeveLightCover || inner?.light == SleeveLightCover
    val art = if (wantsArt) rememberCoverLight(artwork)?.color else null
    val outerTint = rememberEdgeTint(song.album, song.artist, artwork, source, outer, art)
    val innerTint = rememberEdgeTint(song.album, song.artist, artwork, source, inner, art)
    val columns = if (v.getValue(AlbumOpt.Columns) >= 3f) 3 else 2
    val radius = v.getValue(AlbumOpt.Corner).dp * AlbumCornerRef / columns
    // The box has its own corner; the cover's highlight keeps following the albums'.
    val rowRadius = own.getValue(AlbumOpt.SongRadius).dp
    val shape = listCornerShape(rowRadius)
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
        colors, v.getValue(AlbumOpt.SleeveAlpha) / 100f, rowRadius, shape,
        v.getValue(AlbumOpt.Outline).dp, v.getValue(AlbumOpt.OutlineAlpha) / 100f,
        outer, outerTint,
        // The rows' own dark outline, with or without a highlight.
        dark =
            SleeveGlasmio(
                type = outer?.type ?: 0, widthDp = 0f, opacity = 0f, angle = 0f, falloff = 0f,
                edges = own.getValue(AlbumOpt.SongDarkOutline) > 0f,
                outline = own.getValue(AlbumOpt.SongDarkOutline) / 100f,
                light = 0,
            ),
        rowOutline =
            RowOutline(own.getValue(AlbumOpt.SongDarkWidth), own.getValue(AlbumOpt.SongDarkFalloff) / 100f),
        sideGap = own.getValue(AlbumOpt.SongSide).dp,
        cover = cover,
    )
}

/** Part of Song view settings. The album and artist pages use it too. */
@Composable
internal fun SongEdgeSettings() {
    val v = rememberOptValues(SongOpts)
    val prefs = koinInject<PreferencesManager>()
    val scope = rememberCoroutineScope()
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
            if (v.getValue(AlbumOpt.SongBack) >= 0.5f) {
                SongOpts.drop(1).forEach { opt -> key(opt) { AlbumsSlider(opt, v.getValue(opt)) } }
                TextButton(onClick = { scope.launch { SongOpts.drop(1).forEach { prefs.setFloat(it.key, it.default) } } }) {
                    Text(stringResource(R.string.albums_sleeve_dark_reset))
                }
            }
        }
    }
}
