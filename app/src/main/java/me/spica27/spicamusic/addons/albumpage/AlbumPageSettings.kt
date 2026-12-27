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
import androidx.compose.ui.unit.Dp
import me.spica27.spicamusic.addons.artistpage.TitleSpacingSlider

internal enum class AlbumPageKind { Slider, Switch, Choice }

internal enum class AlbumPageGroup(
    @StringRes val title: Int,
) {
    TopBar(R.string.album_page_group_topbar),
    Title(R.string.album_page_group_title),
    Songs(R.string.album_page_group_songs),
    Buttons(R.string.album_page_group_buttons),
    Bubbles(R.string.album_page_group_bubbles),
    InfoLine(R.string.album_info_group),
    MoreFrom(R.string.album_more_group),
    CoverBlur(R.string.album_page_group_coverblur),
    ScrollAnim(R.string.album_page_group_scroll),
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
    ButtonStyle(
        R.string.album_button_style,
        AlbumPageGroup.Buttons,
        AlbumPageKind.Choice,
        0f,
        1f,
        1f,
        1f,
        choices = listOf(R.string.album_bubble_style_classic, R.string.album_bubble_style_glass),
    ),
    PlayWeight(R.string.album_page_play_weight, AlbumPageGroup.Buttons, AlbumPageKind.Slider, 0.5f, 3f, 0.1f, 1f),
    ButtonHeight(R.string.album_page_button_height, AlbumPageGroup.Buttons, AlbumPageKind.Slider, 36f, 76f, 1f, 52f, "dp"),
    ButtonCorner(R.string.album_page_button_corner, AlbumPageGroup.Buttons, AlbumPageKind.Slider, 0f, 38f, 1f, 16f, "dp"),
    ButtonIcon(R.string.album_page_button_icon, AlbumPageGroup.Buttons, AlbumPageKind.Slider, 14f, 36f, 1f, 22f, "dp"),
    ButtonGap(R.string.album_button_gap, AlbumPageGroup.Buttons, AlbumPageKind.Slider, 0f, 32f, 1f, 10f, "dp"),

    // Liquid glass buttons (only used by the "Liquid glass" button style)
    ButtonBlur(R.string.album_bubble_blur, AlbumPageGroup.Buttons, AlbumPageKind.Slider, 0f, 30f, 0.5f, 8f, "dp"),
    ButtonRefractHeight(R.string.album_bubble_refract_height, AlbumPageGroup.Buttons, AlbumPageKind.Slider, 0f, 24f, 1f, 8f, "dp"),
    ButtonRefractAmount(R.string.album_bubble_refract_amount, AlbumPageGroup.Buttons, AlbumPageKind.Slider, 0f, 40f, 1f, 12f, "dp"),
    ButtonTintMode(
        R.string.album_bubble_tint_mode,
        AlbumPageGroup.Buttons,
        AlbumPageKind.Choice,
        0f,
        2f,
        1f,
        0f,
        choices =
            listOf(
                R.string.album_bubble_tint_auto,
                R.string.album_bubble_tint_light,
                R.string.album_bubble_tint_dark,
            ),
    ),
    ButtonTint(R.string.album_bubble_tint, AlbumPageGroup.Buttons, AlbumPageKind.Slider, 0f, 100f, 1f, 40f, "%"),
    ButtonEdgeWidth(R.string.album_bubble_edge_width, AlbumPageGroup.Buttons, AlbumPageKind.Slider, 0.5f, 4f, 0.1f, 1f, "dp"),
    ButtonWhite(R.string.album_bubble_white, AlbumPageGroup.Buttons, AlbumPageKind.Slider, 0f, 100f, 1f, 100f, "%"),
    ButtonAngle(R.string.album_bubble_angle, AlbumPageGroup.Buttons, AlbumPageKind.Slider, 0f, 360f, 5f, 0f, "°"),
    ButtonFalloff(R.string.album_bubble_falloff, AlbumPageGroup.Buttons, AlbumPageKind.Slider, 0f, 300f, 5f, 100f, "%"),
    ButtonTop(R.string.album_bubble_top, AlbumPageGroup.Buttons, AlbumPageKind.Slider, 50f, 200f, 5f, 100f, "%"),
    ButtonBottom(R.string.album_bubble_bottom, AlbumPageGroup.Buttons, AlbumPageKind.Slider, 50f, 200f, 5f, 130f, "%"),
    ButtonShade(R.string.album_bubble_shade, AlbumPageGroup.Buttons, AlbumPageKind.Slider, 0f, 100f, 1f, 10f, "%"),
    ButtonOutlineWidth(R.string.album_bubble_outline_width, AlbumPageGroup.Buttons, AlbumPageKind.Slider, 0f, 2f, 0.25f, 0.5f, "dp"),
    ButtonOutline(R.string.album_bubble_outline, AlbumPageGroup.Buttons, AlbumPageKind.Slider, 0f, 100f, 1f, 35f, "%"),
    ButtonDarkAngle(R.string.album_bubble_dark_angle, AlbumPageGroup.Buttons, AlbumPageKind.Slider, 0f, 360f, 5f, 90f, "°"),
    ButtonDarkFalloff(R.string.album_bubble_dark_falloff, AlbumPageGroup.Buttons, AlbumPageKind.Slider, 0f, 300f, 5f, 100f, "%"),

    // Info bubbles
    // "More from" heading
    MoreAlign(
        R.string.album_more_align,
        AlbumPageGroup.MoreFrom,
        AlbumPageKind.Choice,
        0f,
        2f,
        1f,
        0f,
        choices = listOf(R.string.album_page_left, R.string.album_page_middle, R.string.album_page_right),
    ),

    GenreMax(R.string.album_info_genre_max, AlbumPageGroup.Bubbles, AlbumPageKind.Slider, 1f, 5f, 1f, 3f),

    // The "Artist · Songs · Minutes · Year" line below the buttons
    InfoShow(R.string.album_info_show, AlbumPageGroup.InfoLine, AlbumPageKind.Switch, 0f, 1f, 1f, 1f),
    InfoCaps(R.string.album_info_caps, AlbumPageGroup.InfoLine, AlbumPageKind.Switch, 0f, 1f, 1f, 0f),
    InfoSize(R.string.album_info_size, AlbumPageGroup.InfoLine, AlbumPageKind.Slider, 9f, 18f, 1f, 12f, "sp"),
    InfoWeight(R.string.album_info_weight, AlbumPageGroup.InfoLine, AlbumPageKind.Slider, 300f, 800f, 100f, 500f),
    InfoOpacity(R.string.album_info_opacity, AlbumPageGroup.InfoLine, AlbumPageKind.Slider, 20f, 100f, 1f, 100f, "%"),
    InfoSpacing(R.string.album_info_spacing, AlbumPageGroup.InfoLine, AlbumPageKind.Slider, 0f, 4f, 0.5f, 0.5f, "sp"),
    InfoTop(R.string.album_info_top, AlbumPageGroup.InfoLine, AlbumPageKind.Slider, 0f, 40f, 1f, 16f, "dp"),
    InfoBottom(R.string.album_info_bottom, AlbumPageGroup.InfoLine, AlbumPageKind.Slider, 0f, 40f, 1f, 14f, "dp"),

    BubbleStyle(
        R.string.album_bubble_style,
        AlbumPageGroup.Bubbles,
        AlbumPageKind.Choice,
        0f,
        1f,
        1f,
        1f,
        choices = listOf(R.string.album_bubble_style_classic, R.string.album_bubble_style_glass),
    ),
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
    BubbleHeight(R.string.album_page_bubble_height, AlbumPageGroup.Bubbles, AlbumPageKind.Slider, 12f, 44f, 1f, 30f, "dp"),
    BubbleSide(R.string.album_bubble_side, AlbumPageGroup.Bubbles, AlbumPageKind.Slider, -12f, 40f, 1f, 13f, "dp"),
    BubbleGap(R.string.album_bubble_gap, AlbumPageGroup.Bubbles, AlbumPageKind.Slider, 0f, 32f, 1f, 8f, "dp"),
    BubbleText(R.string.album_page_bubble_text, AlbumPageGroup.Bubbles, AlbumPageKind.Slider, 9f, 18f, 1f, 12f, "sp"),
    BubbleCorner(R.string.album_page_bubble_corner, AlbumPageGroup.Bubbles, AlbumPageKind.Slider, 4f, 22f, 1f, 15f, "dp"),

    // Liquid glass bubbles (only used by the "Liquid glass" bubble style)
    BubbleBlur(R.string.album_bubble_blur, AlbumPageGroup.Bubbles, AlbumPageKind.Slider, 0f, 30f, 0.5f, 8f, "dp"),
    BubbleRefractHeight(R.string.album_bubble_refract_height, AlbumPageGroup.Bubbles, AlbumPageKind.Slider, 0f, 24f, 1f, 8f, "dp"),
    BubbleRefractAmount(R.string.album_bubble_refract_amount, AlbumPageGroup.Bubbles, AlbumPageKind.Slider, 0f, 40f, 1f, 12f, "dp"),
    BubbleTintMode(
        R.string.album_bubble_tint_mode,
        AlbumPageGroup.Bubbles,
        AlbumPageKind.Choice,
        0f,
        2f,
        1f,
        0f,
        choices =
            listOf(
                R.string.album_bubble_tint_auto,
                R.string.album_bubble_tint_light,
                R.string.album_bubble_tint_dark,
            ),
    ),
    BubbleTint(R.string.album_bubble_tint, AlbumPageGroup.Bubbles, AlbumPageKind.Slider, 0f, 100f, 1f, 40f, "%"),
    BubbleEdgeWidth(R.string.album_bubble_edge_width, AlbumPageGroup.Bubbles, AlbumPageKind.Slider, 0.5f, 4f, 0.1f, 1f, "dp"),
    BubbleWhite(R.string.album_bubble_white, AlbumPageGroup.Bubbles, AlbumPageKind.Slider, 0f, 100f, 1f, 100f, "%"),
    BubbleAngle(R.string.album_bubble_angle, AlbumPageGroup.Bubbles, AlbumPageKind.Slider, 0f, 360f, 5f, 0f, "°"),
    BubbleFalloff(R.string.album_bubble_falloff, AlbumPageGroup.Bubbles, AlbumPageKind.Slider, 0f, 300f, 5f, 100f, "%"),
    BubbleTop(R.string.album_bubble_top, AlbumPageGroup.Bubbles, AlbumPageKind.Slider, 50f, 200f, 5f, 100f, "%"),
    BubbleBottom(R.string.album_bubble_bottom, AlbumPageGroup.Bubbles, AlbumPageKind.Slider, 50f, 200f, 5f, 130f, "%"),
    BubbleShade(R.string.album_bubble_shade, AlbumPageGroup.Bubbles, AlbumPageKind.Slider, 0f, 100f, 1f, 10f, "%"),
    BubbleOutlineWidth(R.string.album_bubble_outline_width, AlbumPageGroup.Bubbles, AlbumPageKind.Slider, 0f, 2f, 0.25f, 0.5f, "dp"),
    BubbleOutline(R.string.album_bubble_outline, AlbumPageGroup.Bubbles, AlbumPageKind.Slider, 0f, 100f, 1f, 35f, "%"),
    BubbleDarkAngle(R.string.album_bubble_dark_angle, AlbumPageGroup.Bubbles, AlbumPageKind.Slider, 0f, 360f, 5f, 90f, "°"),
    BubbleDarkFalloff(R.string.album_bubble_dark_falloff, AlbumPageGroup.Bubbles, AlbumPageKind.Slider, 0f, 300f, 5f, 100f, "%"),

    // Cover blur (one still blurred picture over the bottom of the cover and the background under it)
    CoverBlurOn(R.string.album_page_coverblur_on, AlbumPageGroup.CoverBlur, AlbumPageKind.Switch, 0f, 1f, 1f, 1f),
    CoverBlurTop(R.string.album_page_coverblur_top, AlbumPageGroup.CoverBlur, AlbumPageKind.Slider, 0f, 1000f, 10f, 300f, "dp"),
    CoverBlurDown(R.string.album_page_coverblur_down, AlbumPageGroup.CoverBlur, AlbumPageKind.Slider, 0f, 1000f, 10f, 700f, "dp"),
    CoverBlurAmount(R.string.album_page_coverblur_amount, AlbumPageGroup.CoverBlur, AlbumPageKind.Slider, 0f, 60f, 1f, 30f, "dp"),
    CoverBlurTint(R.string.album_page_coverblur_tint, AlbumPageGroup.CoverBlur, AlbumPageKind.Slider, 0f, 100f, 1f, 0f, "%"),
    CoverBlurNoise(R.string.album_page_coverblur_noise, AlbumPageGroup.CoverBlur, AlbumPageKind.Slider, 0f, 40f, 1f, 0f, "%"),
    CoverBlurProgressive(R.string.album_page_coverblur_progressive, AlbumPageGroup.CoverBlur, AlbumPageKind.Switch, 0f, 1f, 1f, 1f),
    CoverBlurStart(R.string.album_page_coverblur_start, AlbumPageGroup.CoverBlur, AlbumPageKind.Slider, 0f, 100f, 1f, 0f, "%"),
    CoverBlurEnd(R.string.album_page_coverblur_end, AlbumPageGroup.CoverBlur, AlbumPageKind.Slider, 0f, 100f, 1f, 100f, "%"),

    // Song list (everything else follows the Songs view)
    SongSpacing(R.string.album_page_song_spacing, AlbumPageGroup.Songs, AlbumPageKind.Slider, -40f, 40f, 1f, 0f, "dp"),
    SongOuterDividers(R.string.album_page_song_outer_lines, AlbumPageGroup.Songs, AlbumPageKind.Switch, 0f, 1f, 1f, 0f),

    TrackShow(R.string.album_track_show, AlbumPageGroup.Songs, AlbumPageKind.Switch, 0f, 1f, 1f, 1f),
    TrackGap(R.string.album_track_gap, AlbumPageGroup.Songs, AlbumPageKind.Slider, 0f, 40f, 1f, 12f, "dp"),

    // Top bar
    TopBarOn(R.string.album_page_topbar_on, AlbumPageGroup.TopBar, AlbumPageKind.Switch, 0f, 1f, 1f, 1f),
    TopBarHeight(R.string.album_page_topbar_height, AlbumPageGroup.TopBar, AlbumPageKind.Slider, 40f, 120f, 2f, 64f, "dp"),
    TopBarOffset(R.string.album_page_topbar_offset, AlbumPageGroup.TopBar, AlbumPageKind.Slider, -60f, 60f, 1f, 0f, "dp"),
    TopBarLeft(R.string.album_page_topbar_left, AlbumPageGroup.TopBar, AlbumPageKind.Slider, 0f, 100f, 1f, 24f, "dp"),
    TopBarRight(R.string.album_page_topbar_right, AlbumPageGroup.TopBar, AlbumPageKind.Slider, 0f, 100f, 1f, 24f, "dp"),
    TopBarTextSize(R.string.album_page_topbar_size, AlbumPageGroup.TopBar, AlbumPageKind.Slider, 12f, 30f, 1f, 20f, "sp"),
    TopBarResizeFrom(R.string.album_page_topbar_resize, AlbumPageGroup.TopBar, AlbumPageKind.Slider, 50f, 98f, 1f, 90f, "%"),
    TopBarGuide(R.string.album_page_topbar_guide, AlbumPageGroup.TopBar, AlbumPageKind.Switch, 0f, 1f, 1f, 0f),

    // Scroll animation of the cover
    ScrollAnimOn(R.string.album_page_scroll_on, AlbumPageGroup.ScrollAnim, AlbumPageKind.Switch, 0f, 1f, 1f, 1f),
    ScrollZoom(R.string.album_page_scroll_zoom, AlbumPageGroup.ScrollAnim, AlbumPageKind.Slider, 0f, 50f, 1f, 22f, "%"),
    ScrollParallax(R.string.album_page_scroll_parallax, AlbumPageGroup.ScrollAnim, AlbumPageKind.Slider, 0f, 50f, 1f, 20f, "%"),
    ScrollBlur(R.string.album_page_scroll_blur, AlbumPageGroup.ScrollAnim, AlbumPageKind.Slider, 0f, 100f, 1f, 30f, "px"),
    ScrollFade(R.string.album_page_scroll_fade, AlbumPageGroup.ScrollAnim, AlbumPageKind.Slider, 0f, 60f, 1f, 25f, "%"),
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
                    onClick = {
                        scope.launch {
                            AlbumPageOpt.entries.forEach { prefs.setFloat(it.key, it.default) }
                            resetAlbumListening(prefs)
                            prefs.setFloat(AlbumTitleSpacingKey, ALBUM_TITLE_SPACING)
                        }
                    },
                ) {
                    Text(stringResource(R.string.album_page_reset))
                }
            }
        }
        item(key = "listening") { AlbumListeningSettings() }
        AlbumPageGroup.entries.forEach { group ->
            item(key = group.name) {
                val title =
                    if (group == AlbumPageGroup.MoreFrom) R.string.artist_page_group_section_titles else group.title
                AboutSectionCard(title = stringResource(title)) {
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
                        if (group == AlbumPageGroup.MoreFrom) AlbumTitleSpacingSetting()
                    }
                }
            }
        }
    }
}

@Composable
internal fun AlbumPageOptRow(
    opt: AlbumPageOpt,
    saved: Float,
    onSave: (Float) -> Unit,
    @StringRes label: Int = opt.label,
) {
    when (opt.kind) {
        AlbumPageKind.Switch ->
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(stringResource(label))
                Switch(checked = saved >= 0.5f, onCheckedChange = { onSave(if (it) 1f else 0f) })
            }

        AlbumPageKind.Choice ->
            Column(Modifier.padding(vertical = 4.dp)) {
                Text(stringResource(label))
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
            val shown =
                when {
                    opt.step == 0.25f -> "%.2f".format(value)
                    opt.step < 1f -> "%.1f".format(value)
                    else -> value.roundToInt().toString()
                }
            val unit = if (opt.unit.isEmpty()) "" else " ${opt.unit}"
            Text("${stringResource(label)}: $shown$unit")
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

private val AlbumTitleSpacingKey = stringPreferencesKey("album_page_title_spacing")
private const val ALBUM_TITLE_SPACING = 20f

/** The space above and under the "More from" title. */
@Composable
private fun albumTitleSpacingValue(): Float {
    val prefs = koinInject<PreferencesManager>()
    val flow = remember { prefs.getFloat(AlbumTitleSpacingKey, ALBUM_TITLE_SPACING) }
    return flow.collectWarm("album_page_title_spacing", ALBUM_TITLE_SPACING).value
}

@Composable
internal fun rememberAlbumTitleSpacing(): Dp = albumTitleSpacingValue().dp

@Composable
private fun AlbumTitleSpacingSetting() {
    val prefs = koinInject<PreferencesManager>()
    val scope = rememberCoroutineScope()
    TitleSpacingSlider(albumTitleSpacingValue()) { value ->
        scope.launch { prefs.setFloat(AlbumTitleSpacingKey, value) }
    }
}
