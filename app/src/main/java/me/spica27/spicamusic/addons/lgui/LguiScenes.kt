package me.spica27.spicamusic.addons.lgui

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material3.Switch
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import me.spica27.spicamusic.R
import me.spica27.spicamusic.addons.lgui.glass.LguiGlassStage
import me.spica27.spicamusic.addons.lgui.ios27.Ios27Frame
import me.spica27.spicamusic.addons.lgui.ios27.appIsDark
import me.spica27.spicamusic.ui.about.AboutItemDivider
import me.spica27.spicamusic.ui.about.AboutRow
import me.spica27.spicamusic.ui.about.AboutScaffold
import me.spica27.spicamusic.ui.about.AboutSectionCard
import me.spica27.spicamusic.ui.navigation.LguiPageRoute
import me.spica27.spicamusic.ui.navigation.LguiRoute
import me.spica27.spicamusic.ui.navigation.LocalBackStack

/** Section shown in the Main screen UI menu. Opens the Liquid glass UI list. */
@Composable
internal fun LguiSettingsCard() {
    val backStack = LocalBackStack.current
    AboutSectionCard(title = stringResource(R.string.lgui_section)) {
        AboutRow(
            title = stringResource(R.string.lgui_title),
            subtitle = stringResource(R.string.lgui_entry_desc),
            icon = Icons.Default.Layers,
            onClick = { backStack.add(LguiRoute) },
        )
    }
}

/** The Liquid glass UI list: every part, grouped. Tap a row to open its page. */
@Composable
fun LguiScreen() {
    val backStack = LocalBackStack.current
    AboutScaffold(title = stringResource(R.string.lgui_title)) {
        item(key = "note") {
            AboutSectionCard(title = stringResource(R.string.lgui_note_header)) {
                AboutRow(
                    title = stringResource(R.string.lgui_note_title),
                    subtitle = stringResource(R.string.lgui_note),
                    icon = Icons.Default.Info,
                )
            }
        }
        LguiGroup.entries.forEach { group ->
            item(key = group.name) {
                AboutSectionCard(title = stringResource(group.title)) {
                    LguiPart.entries.filter { it.group == group }.forEachIndexed { index, part ->
                        if (index > 0) AboutItemDivider()
                        AboutRow(
                            title = stringResource(part.title),
                            subtitle = stringResource(R.string.lgui_tap_to_open),
                            icon = part.icon,
                            onClick = { backStack.add(LguiPageRoute(part.name)) },
                        )
                    }
                }
            }
        }
    }
}

/** One part page. [page] is the name of a [LguiPart]. A live preview once its step is done. */
@Composable
fun LguiPageScreen(page: String) {
    val part = LguiPart.entries.firstOrNull { it.name == page } ?: LguiPart.Button
    val appDark = appIsDark()
    var dark by rememberSaveable { mutableStateOf(appDark) }
    AboutScaffold(title = stringResource(part.title)) {
        item(key = "about") {
            AboutSectionCard(title = stringResource(R.string.lgui_page_about)) {
                AboutRow(
                    title = stringResource(part.title),
                    subtitle = stringResource(part.desc),
                    icon = part.icon,
                )
                AboutItemDivider()
                if (part.ready) {
                    AboutRow(
                        title = stringResource(R.string.lgui_ready),
                        subtitle = stringResource(R.string.lgui_ready_desc),
                        icon = Icons.Default.Info,
                    )
                } else {
                    AboutRow(
                        title = stringResource(R.string.lgui_not_added),
                        subtitle = stringResource(R.string.lgui_planned_step, part.step),
                        icon = Icons.Default.Info,
                    )
                }
            }
        }
        if (part.ready) {
            if (!part.glass) {
                item(key = "mode") {
                    AboutSectionCard(title = stringResource(R.string.lgui_preview_header)) {
                        AboutRow(
                            title = stringResource(R.string.lgui_preview_dark),
                            subtitle = stringResource(R.string.lgui_preview_dark_desc),
                            icon = Icons.Default.DarkMode,
                            onClick = { dark = !dark },
                            trailingContent = { Switch(checked = dark, onCheckedChange = { dark = it }) },
                        )
                    }
                }
            }
            item(key = "preview") {
                if (part.glass) {
                    LguiGlassStage { backdrop -> LguiGlassPreview(part, backdrop) }
                } else {
                    Ios27Frame(dark = dark) { LguiPreviewContent(part) }
                }
            }
        }
    }
}
