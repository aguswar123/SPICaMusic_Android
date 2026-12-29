package me.spica27.spicamusic.addons.library

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.padding
import me.spica27.spicamusic.R

/** The Glasmio settings of the Sleeve card: one section per edge. */
@Composable
internal fun SleeveEdgeSettings(v: Map<AlbumOpt, Float>) {
    EdgeSection(R.string.albums_sleeve_outer, v, OuterEdgeOpts)
    EdgeSection(R.string.albums_sleeve_inner, v, InnerEdgeOpts)
}

@Composable
internal fun EdgeSection(
    title: Int,
    v: Map<AlbumOpt, Float>,
    o: SleeveEdgeOpts,
    albumColor: Boolean = true,
) {
    @Composable
    fun chips(
        opt: AlbumOpt,
        vararg labels: Int,
    ) = key(opt) { AlbumsChips(opt.label, opt.key, v.getValue(opt).toInt(), labels.toList()) }
    val offOn = intArrayOf(R.string.albums_sleeve_off, R.string.albums_sleeve_on)

    Text(stringResource(title), Modifier.padding(top = 16.dp), style = MaterialTheme.typography.titleMedium)
    chips(o.on, *offOn)
    if (v.getValue(o.on) < 0.5f) return
    if (albumColor) {
        chips(o.light, R.string.albums_sleeve_natural, R.string.albums_sleeve_tint, R.string.albums_sleeve_album)
    } else {
        chips(o.light, R.string.albums_sleeve_natural, R.string.albums_sleeve_tint)
    }
    chips(o.custom, R.string.albums_sleeve_follow, R.string.albums_sleeve_custom)
    if (v.getValue(o.custom) < 0.5f) return
    chips(
        o.type,
        R.string.albums_sleeve_default,
        R.string.albums_sleeve_clear,
        R.string.albums_sleeve_ambient,
        R.string.albums_sleeve_plain,
        R.string.albums_sleeve_clear_outline,
    )
    listOf(o.width, o.opacity, o.angle, o.falloff).forEach { key(it) { AlbumsSlider(it, v.getValue(it)) } }
    chips(o.edges, *offOn)
    if (v.getValue(o.edges) >= 0.5f) key(o.outline) { AlbumsSlider(o.outline, v.getValue(o.outline)) }
}
