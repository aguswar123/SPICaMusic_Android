package me.spica27.spicamusic.addons.liquidglassui

import android.os.Build
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.BubbleChart
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import me.spica27.spicamusic.R
import me.spica27.spicamusic.ui.about.AboutItemDivider
import me.spica27.spicamusic.ui.about.AboutRow
import me.spica27.spicamusic.ui.about.AboutScaffold
import me.spica27.spicamusic.ui.about.AboutSectionCard
import me.spica27.spicamusic.ui.navigation.LiquidGlassUiGooRoute
import me.spica27.spicamusic.ui.navigation.LiquidGlassUiMenuRoute
import me.spica27.spicamusic.ui.navigation.LiquidGlassUiRoute
import me.spica27.spicamusic.ui.navigation.LocalBackStack

/*
 * Liquid glass UI: the original LiquidGlassUI engine (modules :liquidglass and
 * :liquidglass-ios27), used only for goo buttons and morph menus. It has its own
 * glass and runs beside Liquid glass v2. Menu: Main screen UI -> Liquid glass UI.
 */

/** The library needs Android 13 (API 33). */
val liquidGlassUiSupported: Boolean
    get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

/** Section shown in the Main screen UI menu. Opens the Liquid glass UI list. */
@Composable
internal fun LiquidGlassUiSettingsCard() {
    val backStack = LocalBackStack.current
    AboutSectionCard(title = stringResource(R.string.lgu_section)) {
        AboutRow(
            title = stringResource(R.string.lgu_title),
            subtitle = stringResource(R.string.lgu_entry_desc),
            icon = Icons.Default.AutoAwesome,
            onClick = { backStack.add(LiquidGlassUiRoute) },
        )
    }
}

/** The Liquid glass UI list: one row per preview. */
@Composable
fun LiquidGlassUiScreen() {
    val backStack = LocalBackStack.current
    PrewarmGlassEffect()
    AboutScaffold(title = stringResource(R.string.lgu_title)) {
        item(key = "status") {
            AboutSectionCard(title = stringResource(R.string.lgu_list_header)) {
                AboutRow(
                    title = stringResource(R.string.lgu_goo_title),
                    subtitle = stringResource(R.string.lgu_goo_desc),
                    icon = Icons.Default.BubbleChart,
                    onClick = { backStack.add(LiquidGlassUiGooRoute) },
                )
                AboutItemDivider()
                AboutRow(
                    title = stringResource(R.string.lgu_menu_title),
                    subtitle = stringResource(R.string.lgu_menu_desc),
                    icon = Icons.Default.Menu,
                    onClick = { backStack.add(LiquidGlassUiMenuRoute) },
                )
                AboutItemDivider()
                AboutRow(
                    title =
                        stringResource(
                            if (liquidGlassUiSupported) R.string.lgu_android_ok else R.string.lgu_android_too_old,
                        ),
                    icon = Icons.Default.CheckCircle,
                )
            }
        }
    }
}
