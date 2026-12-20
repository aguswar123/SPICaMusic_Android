package me.spica27.spicamusic.addons.lgui

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.SmartButton
import androidx.compose.material.icons.filled.Tab
import androidx.compose.material.icons.filled.ToggleOn
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.ViewAgenda
import androidx.compose.material.icons.filled.Waves
import androidx.compose.ui.graphics.vector.ImageVector
import me.spica27.spicamusic.R

/*
 * Liquid glass UI: a list of UI parts that are rebuilt step by step.
 * All glass is drawn with Liquid glass V2 (com.kyant.backdrop). The LiquidGlassUI project is
 * only a design reference. [step] is the patch step in which a part gets its real page.
 */

/** Steps up to this number are built. A part with a lower or equal step has a live page. */
internal const val LguiDoneStep = 4

internal enum class LguiGroup(
    @StringRes val title: Int,
) {
    Controls(R.string.lgui_group_controls),
    Navigation(R.string.lgui_group_navigation),
    Overlays(R.string.lgui_group_overlays),
    Player(R.string.lgui_group_player),
    Pages(R.string.lgui_group_pages),
}

internal enum class LguiPart(
    val group: LguiGroup,
    @StringRes val title: Int,
    @StringRes val desc: Int,
    val icon: ImageVector,
    val step: Int,
) {
    Button(LguiGroup.Controls, R.string.lgui_button, R.string.lgui_button_desc, Icons.Default.SmartButton, 4),
    ButtonGroup(LguiGroup.Controls, R.string.lgui_button_group, R.string.lgui_button_group_desc, Icons.Default.Layers, 4),
    Switch(LguiGroup.Controls, R.string.lgui_switch, R.string.lgui_switch_desc, Icons.Default.ToggleOn, 5),
    Slider(LguiGroup.Controls, R.string.lgui_slider, R.string.lgui_slider_desc, Icons.Default.Tune, 5),

    TabBar(LguiGroup.Navigation, R.string.lgui_tab_bar, R.string.lgui_tab_bar_desc, Icons.Default.Tab, 6),
    MeloXTabBar(LguiGroup.Navigation, R.string.lgui_melox_tab_bar, R.string.lgui_melox_tab_bar_desc, Icons.Default.Tab, 11),

    MorphMenu(LguiGroup.Overlays, R.string.lgui_morph_menu, R.string.lgui_morph_menu_desc, Icons.Default.Menu, 7),
    Popup(LguiGroup.Overlays, R.string.lgui_popup, R.string.lgui_popup_desc, Icons.Default.MoreHoriz, 7),
    Modal(LguiGroup.Overlays, R.string.lgui_modal, R.string.lgui_modal_desc, Icons.Default.ViewAgenda, 8),
    Dialog(LguiGroup.Overlays, R.string.lgui_dialog, R.string.lgui_dialog_desc, Icons.Default.Info, 8),
    DialogTextField(LguiGroup.Overlays, R.string.lgui_dialog_field, R.string.lgui_dialog_field_desc, Icons.Default.Edit, 8),

    Artwork(LguiGroup.Player, R.string.lgui_artwork, R.string.lgui_artwork_desc, Icons.Default.Image, 9),
    MiniPlayer(LguiGroup.Player, R.string.lgui_mini_player, R.string.lgui_mini_player_desc, Icons.Default.MusicNote, 10),
    NowPlaying(LguiGroup.Player, R.string.lgui_now_playing, R.string.lgui_now_playing_desc, Icons.Default.Waves, 12),

    ListRows(LguiGroup.Pages, R.string.lgui_list_rows, R.string.lgui_list_rows_desc, Icons.Default.Checklist, 2),
    PageHeader(LguiGroup.Pages, R.string.lgui_page_header, R.string.lgui_page_header_desc, Icons.Default.Dashboard, 2),
    IconTile(LguiGroup.Pages, R.string.lgui_icon_tile, R.string.lgui_icon_tile_desc, Icons.Default.GridView, 2),
    InteractiveRows(LguiGroup.Pages, R.string.lgui_interactive_rows, R.string.lgui_interactive_rows_desc, Icons.Default.Tune, 3),
    ListeningMode(LguiGroup.Pages, R.string.lgui_listening_mode, R.string.lgui_listening_mode_desc, Icons.Default.Headphones, 3),
    ;

    val ready: Boolean get() = step <= LguiDoneStep

    /** Glass parts are previewed on a colorful picture (a glass stage), not on an iOS page. */
    val glass: Boolean get() = group != LguiGroup.Player && group != LguiGroup.Pages
}
