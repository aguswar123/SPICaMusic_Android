package me.spica27.spicamusic.addons.library

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.annotation.StringRes
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.datastore.preferences.core.Preferences
import kotlinx.coroutines.launch
import me.spica27.spicamusic.R
import me.spica27.spicamusic.core.preferences.PreferencesManager
import me.spica27.spicamusic.ui.about.AboutScaffold
import me.spica27.spicamusic.ui.about.AboutSectionCard
import org.koin.compose.koinInject
import kotlin.math.roundToInt

/** Settings only: the Album grid itself lives on the new main screen (Music tab, Albums). */
@Composable
fun AlbumsSettingsScreen() {
    val prefs = koinInject<PreferencesManager>()
    val scope = rememberCoroutineScope()
    val v = rememberAlbumsValues()
    AboutScaffold(title = stringResource(R.string.albums_view_settings)) {
        item(key = "sliders") {
            AboutSectionCard(
                title = stringResource(R.string.albums_settings_group),
                subtitle = stringResource(R.string.albums_settings_hint),
            ) {
                Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                    Text(stringResource(R.string.albums_opt_columns))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        val cols = if (v.getValue(AlbumOpt.Columns) >= 3f) 3 else 2
                        listOf(2, 3).forEach { n ->
                            FilterChip(
                                selected = cols == n,
                                onClick = { scope.launch { prefs.setFloat(AlbumOpt.Columns.key, n.toFloat()) } },
                                label = { Text(stringResource(R.string.albums_columns_n, n)) },
                            )
                        }
                    }
                    Text(stringResource(R.string.albums_opt_text_pos), Modifier.padding(top = 8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        val top = v.getValue(AlbumOpt.TextTop) >= 0.5f
                        FilterChip(
                            selected = top,
                            onClick = { scope.launch { prefs.setFloat(AlbumOpt.TextTop.key, 1f) } },
                            label = { Text(stringResource(R.string.albums_pos_top)) },
                        )
                        FilterChip(
                            selected = !top,
                            onClick = { scope.launch { prefs.setFloat(AlbumOpt.TextTop.key, 0f) } },
                            label = { Text(stringResource(R.string.albums_pos_bottom)) },
                        )
                    }
                    val sleeve = v.getValue(AlbumOpt.Sleeve) >= 0.5f
                    listOf(
                        AlbumOpt.Sleeve to listOf(R.string.albums_sleeve_original, R.string.albums_sleeve_sleeve),
                        AlbumOpt.SleeveColor to listOf(R.string.albums_sleeve_default, R.string.albums_sleeve_cover, R.string.albums_sleeve_theme),
                        AlbumOpt.SleeveGlass to listOf(R.string.albums_sleeve_off, R.string.albums_sleeve_on),
                        AlbumOpt.SleeveLight to listOf(R.string.albums_sleeve_natural, R.string.albums_sleeve_cover),
                        AlbumOpt.Align to listOf(R.string.albums_blur_align_left, R.string.albums_blur_align_middle, R.string.albums_blur_align_right),
                        AlbumOpt.Outside to listOf(R.string.albums_blur_inside, R.string.albums_blur_outside),
                        AlbumOpt.Progressive to listOf(R.string.albums_blur_flat, R.string.albums_blur_progressive),
                    ).filterNot { (opt, _) ->
                        val glass = sleeve && v.getValue(AlbumOpt.SleeveGlass) >= 0.5f
                        when (opt) {
                            AlbumOpt.Outside, AlbumOpt.Progressive -> sleeve
                            AlbumOpt.SleeveColor, AlbumOpt.SleeveGlass -> !sleeve
                            AlbumOpt.SleeveLight -> !glass
                            else -> false
                        }
                    }
                        .forEach { (opt, labels) -> AlbumsChips(opt.label, opt.key, v.getValue(opt).toInt(), labels) }
                    // Progressive blur has no tint and no strip line, so those sliders are hidden.
                    val progressive = v.getValue(AlbumOpt.Progressive) >= 0.5f
                    val flatOnly = setOf(AlbumOpt.Tint, AlbumOpt.LineWeight, AlbumOpt.LineAlpha)
                    // The Sleeve card has no blur panel.
                    val hidden = if (sleeve) flatOnly + AlbumOpt.Blur else if (progressive) flatOnly else emptySet()
                    AlbumOpt.entries.filter { it.slider && it !in hidden }.forEach { opt ->
                        key(opt) {
                            val saved = v.getValue(opt)
                            var drag by remember { mutableStateOf<Float?>(null) }
                            val value = drag ?: saved
                            val shown = if (opt.step < 1f) "%.1f".format(value) else value.roundToInt().toString()
                            Text("${stringResource(opt.label)}: $shown ${opt.unit}")
                            Slider(
                                value = value,
                                onValueChange = { drag = (it / opt.step).roundToInt() * opt.step },
                                valueRange = opt.min..opt.max,
                                onValueChangeFinished = {
                                    val end = drag
                                    if (end != null) {
                                        scope.launch {
                                            prefs.setFloat(opt.key, end)
                                            drag = null
                                        }
                                    }
                                },
                            )
                        }
                    }
                    TextButton(
                        onClick = { scope.launch { AlbumOpt.entries.forEach { prefs.setFloat(it.key, it.default) } } },
                    ) {
                        Text(stringResource(R.string.albums_view_reset))
                    }
                }
            }
        }
    }
}

/** One chip per choice; the saved value is the index of the chip. */
@Composable
internal fun AlbumsChips(
    @StringRes title: Int,
    key: Preferences.Key<String>,
    selected: Int,
    labels: List<Int>,
) {
    val prefs = koinInject<PreferencesManager>()
    val scope = rememberCoroutineScope()
    Text(stringResource(title), Modifier.padding(top = 8.dp))
    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        labels.forEachIndexed { index, label ->
            FilterChip(
                selected = selected == index,
                onClick = { scope.launch { prefs.setFloat(key, index.toFloat()) } },
                label = { Text(stringResource(label)) },
            )
        }
    }
}
