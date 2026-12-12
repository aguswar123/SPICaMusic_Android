package me.spica27.spicamusic.addons.mainscreen

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.LensBlur
import androidx.compose.material.icons.filled.SmartButton
import androidx.compose.material.icons.filled.Tab
import androidx.compose.material.icons.filled.ToggleOn
import androidx.compose.material.icons.filled.Tune
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import me.spica27.spicamusic.R
import me.spica27.spicamusic.ui.about.AboutItemDivider
import me.spica27.spicamusic.ui.about.AboutRow
import me.spica27.spicamusic.ui.about.AboutScaffold
import me.spica27.spicamusic.ui.about.AboutSectionCard
import me.spica27.spicamusic.ui.navigation.LiquidGlassV2PageRoute
import me.spica27.spicamusic.ui.navigation.LiquidGlassV2Route
import me.spica27.spicamusic.ui.navigation.LocalBackStack

/*
 * Liquid glass v2 (the Backdrop library). Separate from the original "Liquid glass"
 * switch in Settings. Menu: Main screen UI -> Liquid glass v2 -> one page per part.
 */

private fun GlassCard.icon() =
    when (this) {
        GlassCard.Glass -> Icons.Default.LensBlur
        GlassCard.Button -> Icons.Default.SmartButton
        GlassCard.Toggle -> Icons.Default.ToggleOn
        GlassCard.Slider -> Icons.Default.Tune
        GlassCard.Tabs -> Icons.Default.Tab
        GlassCard.Morph -> Icons.Default.AutoAwesome
    }

/** Section shown in the Main screen UI menu. Opens the Liquid glass v2 list. */
@Composable
internal fun LiquidGlassSettingsCard() {
    val backStack = LocalBackStack.current
    AboutSectionCard(title = stringResource(R.string.lg_section)) {
        AboutRow(
            title = stringResource(R.string.lg_title),
            subtitle = stringResource(R.string.lg_entry_desc),
            icon = Icons.Default.LensBlur,
            onClick = { backStack.add(LiquidGlassV2Route) },
        )
    }
}

/** The Liquid glass v2 list: tap a row to open its settings. */
@Composable
fun LiquidGlassV2Screen() {
    val backStack = LocalBackStack.current
    AboutScaffold(title = stringResource(R.string.lg_title)) {
        item(key = "parts") {
            AboutSectionCard(title = stringResource(R.string.lg_list_header)) {
                GlassCard.entries.forEachIndexed { index, card ->
                    if (index > 0) AboutItemDivider()
                    AboutRow(
                        title = stringResource(card.title),
                        subtitle = stringResource(R.string.lg_tap_to_open),
                        icon = card.icon(),
                        onClick = { backStack.add(LiquidGlassV2PageRoute(card.name)) },
                    )
                }
            }
        }
    }
}

/** One settings page. [page] is the name of a [GlassCard]. */
@Composable
fun LiquidGlassV2PageScreen(page: String) {
    val card = GlassCard.entries.firstOrNull { it.name == page } ?: GlassCard.Glass
    val values = rememberGlassValues(GlassOpt.entries.filter { it.group.card == card })
    val style = rememberGlassHighlightStyle()
    AboutScaffold(title = stringResource(card.title)) {
        item(key = "settings") { GlassCardSection(card, values, style) }
    }
}
