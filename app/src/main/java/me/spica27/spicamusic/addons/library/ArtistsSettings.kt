package me.spica27.spicamusic.addons.library

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import me.spica27.spicamusic.R
import me.spica27.spicamusic.core.preferences.PreferencesManager
import me.spica27.spicamusic.ui.about.AboutScaffold
import me.spica27.spicamusic.ui.about.AboutSectionCard
import org.koin.compose.koinInject
import kotlin.math.roundToInt

/** Settings only: the Artist grid itself lives on the new main screen (Music tab, Artists). */
@Composable
fun ArtistsSettingsScreen() {
    val prefs = koinInject<PreferencesManager>()
    val scope = rememberCoroutineScope()
    val v = rememberArtistsValues()
    AboutScaffold(title = stringResource(R.string.artists_view_settings)) {
        item(key = "sliders") {
            AboutSectionCard(
                title = stringResource(R.string.artists_settings_group),
                subtitle = stringResource(R.string.artists_settings_hint),
            ) {
                Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                    Text(stringResource(R.string.artists_opt_columns))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        val cols = if (v.getValue(ArtistOpt.Columns) >= 4f) 4 else 3
                        listOf(3, 4).forEach { n ->
                            FilterChip(
                                selected = cols == n,
                                onClick = { scope.launch { prefs.setFloat(ArtistOpt.Columns.key, n.toFloat()) } },
                                label = { Text(stringResource(R.string.albums_columns_n, n)) },
                            )
                        }
                    }
                    Text(stringResource(R.string.albums_opt_text_pos), Modifier.padding(top = 8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        val top = v.getValue(ArtistOpt.TextTop) >= 0.5f
                        FilterChip(
                            selected = top,
                            onClick = { scope.launch { prefs.setFloat(ArtistOpt.TextTop.key, 1f) } },
                            label = { Text(stringResource(R.string.albums_pos_top)) },
                        )
                        FilterChip(
                            selected = !top,
                            onClick = { scope.launch { prefs.setFloat(ArtistOpt.TextTop.key, 0f) } },
                            label = { Text(stringResource(R.string.albums_pos_bottom)) },
                        )
                    }
                    listOf(
                        ArtistOpt.Align to listOf(R.string.albums_blur_align_left, R.string.albums_blur_align_middle, R.string.albums_blur_align_right),
                        ArtistOpt.Outside to listOf(R.string.albums_blur_inside, R.string.albums_blur_outside),
                        ArtistOpt.Progressive to listOf(R.string.albums_blur_flat, R.string.albums_blur_progressive),
                    ).forEach { (opt, labels) -> AlbumsChips(opt.label, opt.key, v.getValue(opt).toInt(), labels) }
                    // Progressive blur has no tint and no strip line, so those sliders are hidden.
                    val progressive = v.getValue(ArtistOpt.Progressive) >= 0.5f
                    val flatOnly = setOf(ArtistOpt.Tint, ArtistOpt.LineWeight, ArtistOpt.LineAlpha)
                    ArtistOpt.entries.filter { it.slider && !(progressive && it in flatOnly) }.forEach { opt ->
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
                        onClick = { scope.launch { ArtistOpt.entries.forEach { prefs.setFloat(it.key, it.default) } } },
                    ) {
                        Text(stringResource(R.string.albums_view_reset))
                    }
                }
            }
        }
    }
}
