package me.spica27.spicamusic.addons.library

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import me.spica27.spicamusic.R
import me.spica27.spicamusic.core.preferences.PreferencesManager
import me.spica27.spicamusic.ui.about.AboutScaffold
import me.spica27.spicamusic.ui.about.AboutSectionCard
import org.koin.compose.koinInject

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
                subtitle = stringResource(R.string.albums_sleeve_artists_hint),
            ) {
                Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                    Text(stringResource(R.string.artists_opt_columns))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        val cols = if (v.getValue(ArtistOpt.Columns) >= 3f) 3 else 2
                        listOf(2, 3).forEach { n ->
                            FilterChip(
                                selected = cols == n,
                                onClick = { scope.launch { prefs.setFloat(ArtistOpt.Columns.key, n.toFloat()) } },
                                label = { Text(stringResource(R.string.albums_columns_n, n)) },
                            )
                        }
                    }
                }
            }
        }
    }
}
