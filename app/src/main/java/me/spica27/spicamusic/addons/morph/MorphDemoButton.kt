package me.spica27.spicamusic.addons.morph

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import me.spica27.spicamusic.R
import me.spica27.spicamusic.addons.core.rememberAddonManager
import me.spica27.spicamusic.addons.morph.engine.records.GlassMenuItemRecord

/**
 * Hook for AppScaffold: a floating test button with a sample menu, shown on every screen
 * when Morph is on and the "Demo button" setting is on. It does not touch any app data.
 */
@Composable
fun MorphDemoButton() {
    val manager = rememberAddonManager()
    val store = rememberMorphSettingsStore()
    val flow = remember(manager) { manager.isActive(MorphAddon) }
    val active by flow.collectAsStateWithLifecycle(initialValue = false)
    val settings by store.settings.collectAsStateWithLifecycle(initialValue = MorphSettings())
    if (!active || !settings.demoButton) return

    var layout by remember { mutableStateOf("list") }
    var sort by remember { mutableStateOf("playlist_type") }
    val grid = stringResource(R.string.morph_demo_grid)
    val list = stringResource(R.string.morph_demo_list)
    val fav = stringResource(R.string.morph_demo_fav)
    val share = stringResource(R.string.morph_demo_share)
    val delete = stringResource(R.string.morph_demo_delete)
    val play = stringResource(R.string.morph_demo_play)
    val shuffle = stringResource(R.string.morph_demo_shuffle)
    val pin = stringResource(R.string.morph_demo_pin)
    val playlist = stringResource(R.string.morph_demo_playlist)
    val album = stringResource(R.string.morph_demo_album)
    val albumName = stringResource(R.string.morph_demo_album_name)
    val sorts =
        listOf(
            "title" to stringResource(R.string.morph_demo_title),
            "date_added" to stringResource(R.string.morph_demo_date_added),
            "last_played" to stringResource(R.string.morph_demo_last_played),
            "updated" to stringResource(R.string.morph_demo_updated),
            "playlist_type" to stringResource(R.string.morph_demo_playlist_type),
        )
    val items =
        remember(layout, sort, grid, list, sorts, fav, share, delete, play, shuffle, pin, playlist, album, albumName) {
            buildList {
                add(
                    GlassMenuItemRecord(
                        actions =
                            listOf(
                                GlassMenuItemRecord(id = "fav", title = fav, icon = "star"),
                                GlassMenuItemRecord(id = "share", title = share, icon = "share"),
                                GlassMenuItemRecord(id = "delete", title = delete, icon = "trash", destructive = true),
                            ),
                    ),
                )
                add(GlassMenuItemRecord(separator = true))
                add(GlassMenuItemRecord(id = "play", title = play, icon = "play"))
                add(GlassMenuItemRecord(id = "shuffle", title = shuffle, icon = "shuffle"))
                add(GlassMenuItemRecord(separator = true))
                add(GlassMenuItemRecord(id = "pin", title = pin, icon = "pin"))
                add(GlassMenuItemRecord(id = "playlist", title = playlist, icon = "playlist", chevron = true))
                add(GlassMenuItemRecord(id = "album", title = album, subtitle = albumName, icon = "album"))
                add(GlassMenuItemRecord(separator = true))
                add(GlassMenuItemRecord(id = "grid", title = grid, icon = "grid", checked = layout == "grid"))
                add(GlassMenuItemRecord(id = "list", title = list, icon = "list", checked = layout == "list"))
                add(GlassMenuItemRecord(separator = true))
                sorts.forEach { (id, title) -> add(GlassMenuItemRecord(id = id, title = title, checked = sort == id)) }
            }
        }

    Box(Modifier.fillMaxSize()) {
        MorphGlassButton(
            items = items,
            tint = MaterialTheme.colorScheme.onSurface.toArgb(),
            label = stringResource(R.string.morph_demo_cd),
            onSelect = { id ->
                if (id == "grid" || id == "list") {
                    layout = id
                } else if (sorts.any { it.first == id }) {
                    sort = id
                }
            },
            modifier = Modifier.align(Alignment.CenterEnd).padding(end = 16.dp),
        )
    }
}
