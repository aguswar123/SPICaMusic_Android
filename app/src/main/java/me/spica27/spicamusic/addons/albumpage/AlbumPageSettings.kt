package me.spica27.spicamusic.addons.albumpage

import androidx.annotation.StringRes
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Album
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.launch
import me.spica27.spicamusic.R
import me.spica27.spicamusic.addons.core.collectWarm
import me.spica27.spicamusic.core.preferences.PreferencesManager
import me.spica27.spicamusic.ui.about.AboutRow
import me.spica27.spicamusic.ui.about.AboutScaffold
import me.spica27.spicamusic.ui.about.AboutSectionCard
import me.spica27.spicamusic.ui.navigation.AlbumPageViewRoute
import me.spica27.spicamusic.ui.navigation.LocalBackStack
import org.koin.compose.koinInject
import kotlin.math.roundToInt

internal enum class AlbumPageKind { Slider, Switch, Choice }

internal enum class AlbumPageGroup(
    @StringRes val title: Int,
) {
    Title(R.string.album_page_group_title),
    Buttons(R.string.album_page_group_buttons),
    Bubbles(R.string.album_page_group_bubbles),
    Haze(R.string.album_page_group_haze),
    Scroll(R.string.album_page_group_scroll),
}

/**
 * Every setting of the new album page. Values are stored as floats ("album_page_<name>").
 * Switches are 0 or 1, choices are the index of the chosen label.
 * The defaults are the ones of the approved design demo.
 */
internal enum class AlbumPageOpt(
    @StringRes val label: Int,
    val group: AlbumPageGroup,
    val kind: AlbumPageKind,
    val min: Float,
    val max: Float,
    val step: Float,
    val default: Float,
    val unit: String = "",
    val choices: List<Int> = emptyList(),
) {
    // Title and artist
    NameSize(R.string.album_page_name_size, AlbumPageGroup.Title, AlbumPageKind.Slider, 16f, 40f, 1f, 26f, "sp"),
    ArtistSize(R.string.album_page_artist_size, AlbumPageGroup.Title, AlbumPageKind.Slider, 11f, 26f, 1f, 16f, "sp"),
    NameGap(R.string.album_page_name_gap, AlbumPageGroup.Title, AlbumPageKind.Slider, 0f, 24f, 1f, 4f, "dp"),
    TextAlign(
        R.string.album_page_text_align,
        AlbumPageGroup.Title,
        AlbumPageKind.Choice,
        0f,
        2f,
        1f,
        1f,
        choices = listOf(R.string.album_page_left, R.string.album_page_middle, R.string.album_page_right),
    ),
    ShowArtist(R.string.album_page_show_artist, AlbumPageGroup.Title, AlbumPageKind.Switch, 0f, 1f, 1f, 1f),
    TitleY(R.string.album_page_title_y, AlbumPageGroup.Title, AlbumPageKind.Slider, -260f, 80f, 1f, 0f, "dp"),

    // Play and Shuffle
    PlayWeight(R.string.album_page_play_weight, AlbumPageGroup.Buttons, AlbumPageKind.Slider, 0.5f, 3f, 0.1f, 1f),
    ButtonHeight(R.string.album_page_button_height, AlbumPageGroup.Buttons, AlbumPageKind.Slider, 36f, 76f, 1f, 52f, "dp"),
    ButtonCorner(R.string.album_page_button_corner, AlbumPageGroup.Buttons, AlbumPageKind.Slider, 0f, 38f, 1f, 16f, "dp"),
    ButtonIcon(R.string.album_page_button_icon, AlbumPageGroup.Buttons, AlbumPageKind.Slider, 14f, 36f, 1f, 22f, "dp"),

    // Info bubbles
    BubblePos(
        R.string.album_page_bubble_pos,
        AlbumPageGroup.Bubbles,
        AlbumPageKind.Choice,
        0f,
        2f,
        1f,
        2f,
        choices = listOf(R.string.album_page_pos_cover, R.string.album_page_pos_above, R.string.album_page_pos_below),
    ),
    BubbleAlign(
        R.string.album_page_bubble_align,
        AlbumPageGroup.Bubbles,
        AlbumPageKind.Choice,
        0f,
        2f,
        1f,
        1f,
        choices = listOf(R.string.album_page_left, R.string.album_page_middle, R.string.album_page_right),
    ),
    BubbleWeight(R.string.album_page_bubble_weight, AlbumPageGroup.Bubbles, AlbumPageKind.Slider, 300f, 800f, 100f, 500f),
    BubbleHeight(R.string.album_page_bubble_height, AlbumPageGroup.Bubbles, AlbumPageKind.Slider, 22f, 44f, 1f, 30f, "dp"),
    BubbleText(R.string.album_page_bubble_text, AlbumPageGroup.Bubbles, AlbumPageKind.Slider, 9f, 18f, 1f, 12f, "sp"),
    BubbleCorner(R.string.album_page_bubble_corner, AlbumPageGroup.Bubbles, AlbumPageKind.Slider, 4f, 22f, 1f, 15f, "dp"),

    // Cover haze (Haze v2 blur on the bottom of the cover)
    HazeOn(R.string.album_page_haze_on, AlbumPageGroup.Haze, AlbumPageKind.Switch, 0f, 1f, 1f, 1f),
    HazeHeight(R.string.album_page_haze_height, AlbumPageGroup.Haze, AlbumPageKind.Slider, 100f, 800f, 10f, 320f, "dp"),
    HazeBlur(R.string.album_page_haze_blur, AlbumPageGroup.Haze, AlbumPageKind.Slider, 0f, 60f, 1f, 24f, "dp"),
    HazeOverlap(R.string.album_page_haze_overlap, AlbumPageGroup.Haze, AlbumPageKind.Slider, 0f, 200f, 5f, 0f, "dp"),
    HazeStrength(R.string.album_page_haze_strength, AlbumPageGroup.Haze, AlbumPageKind.Slider, 0f, 100f, 5f, 100f, "%"),
    HazeSolid(R.string.album_page_haze_solid, AlbumPageGroup.Haze, AlbumPageKind.Slider, 10f, 100f, 5f, 90f, "%"),
    HazeTint(R.string.album_page_haze_tint, AlbumPageGroup.Haze, AlbumPageKind.Slider, 0f, 100f, 5f, 100f, "%"),

    // Scroll
    CoverBlur(R.string.album_page_cover_blur, AlbumPageGroup.Scroll, AlbumPageKind.Slider, 0f, 60f, 1f, 28f, "dp"),
    BlurStart(R.string.album_page_blur_start, AlbumPageGroup.Scroll, AlbumPageKind.Slider, 0f, 100f, 1f, 0f, "%"),
    BlurEnd(R.string.album_page_blur_end, AlbumPageGroup.Scroll, AlbumPageKind.Slider, 1f, 150f, 1f, 70f, "%"),
    CoverZoom(R.string.album_page_cover_zoom, AlbumPageGroup.Scroll, AlbumPageKind.Slider, 0f, 60f, 1f, 22f, "%"),
    ZoomDistance(R.string.album_page_zoom_distance, AlbumPageGroup.Scroll, AlbumPageKind.Slider, 20f, 150f, 5f, 70f, "%"),
    SafeMin(R.string.album_page_safe_min, AlbumPageGroup.Scroll, AlbumPageKind.Slider, 10f, 90f, 1f, 35f, "%"),
    SafeMax(R.string.album_page_safe_max, AlbumPageGroup.Scroll, AlbumPageKind.Slider, 10f, 100f, 1f, 60f, "%"),
    ;

    val key = stringPreferencesKey("album_page_$name")
}

/** Live values of all [AlbumPageOpt]s. Updates the moment a slider is released. */
@Composable
internal fun rememberAlbumPageValues(): Map<AlbumPageOpt, Float> {
    val prefs = koinInject<PreferencesManager>()
    return AlbumPageOpt.entries.associateWith { opt ->
        val flow = remember(opt) { prefs.getFloat(opt.key, opt.default) }
        flow.collectWarm("album_page_" + opt.name, opt.default).value
    }
}

/** Card in the Main screen UI menu. Only opens the settings while the new main screen is on. */
@Composable
internal fun AlbumPageEntryCard(enabled: Boolean) {
    val backStack = LocalBackStack.current
    AboutSectionCard(title = stringResource(R.string.album_page_section)) {
        AboutRow(
            title = stringResource(R.string.album_page_entry_title),
            subtitle = stringResource(if (enabled) R.string.album_page_entry_desc else R.string.library_entry_locked),
            icon = Icons.Default.Album,
            modifier = if (enabled) Modifier else Modifier.alpha(0.5f),
            onClick = { if (enabled) backStack.add(AlbumPageViewRoute) },
        )
    }
}

/** Settings of the new album page. The song list and More from artist use the Songs and Albums settings. */
@Composable
fun AlbumPageSettingsScreen() {
    val prefs = koinInject<PreferencesManager>()
    val scope = rememberCoroutineScope()
    val values = rememberAlbumPageValues()
    AboutScaffold(title = stringResource(R.string.album_page_settings_title)) {
        item(key = "intro") {
            AboutSectionCard(
                title = stringResource(R.string.album_page_intro_title),
                subtitle = stringResource(R.string.album_page_intro_hint),
            ) {
                TextButton(
                    modifier = Modifier.padding(horizontal = 8.dp),
                    onClick = { scope.launch { AlbumPageOpt.entries.forEach { prefs.setFloat(it.key, it.default) } } },
                ) {
                    Text(stringResource(R.string.album_page_reset))
                }
            }
        }
        AlbumPageGroup.entries.forEach { group ->
            item(key = group.name) {
                AboutSectionCard(title = stringResource(group.title)) {
                    Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                        AlbumPageOpt.entries.filter { it.group == group }.forEach { opt ->
                            key(opt) {
                                AlbumPageOptRow(
                                    opt = opt,
                                    saved = values.getValue(opt),
                                    onSave = { value -> scope.launch { prefs.setFloat(opt.key, value) } },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AlbumPageOptRow(
    opt: AlbumPageOpt,
    saved: Float,
    onSave: (Float) -> Unit,
) {
    when (opt.kind) {
        AlbumPageKind.Switch ->
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(stringResource(opt.label))
                Switch(checked = saved >= 0.5f, onCheckedChange = { onSave(if (it) 1f else 0f) })
            }

        AlbumPageKind.Choice ->
            Column(Modifier.padding(vertical = 4.dp)) {
                Text(stringResource(opt.label))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    opt.choices.forEachIndexed { index, res ->
                        FilterChip(
                            selected = saved.roundToInt() == index,
                            onClick = { onSave(index.toFloat()) },
                            label = { Text(stringResource(res)) },
                        )
                    }
                }
            }

        AlbumPageKind.Slider -> {
            var drag by remember(opt) { mutableStateOf<Float?>(null) }
            val value = drag ?: saved
            val shown = if (opt.step < 1f) "%.1f".format(value) else value.roundToInt().toString()
            val unit = if (opt.unit.isEmpty()) "" else " ${opt.unit}"
            Text("${stringResource(opt.label)}: $shown$unit")
            Slider(
                value = value,
                onValueChange = { drag = (it / opt.step).roundToInt() * opt.step },
                valueRange = opt.min..opt.max,
                onValueChangeFinished = {
                    val end = drag
                    if (end != null) {
                        onSave(end)
                        drag = null
                    }
                },
            )
        }
    }
}
