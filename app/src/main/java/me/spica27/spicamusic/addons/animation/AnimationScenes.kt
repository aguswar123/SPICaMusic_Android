package me.spica27.spicamusic.addons.animation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.datastore.preferences.core.Preferences
import kotlinx.coroutines.launch
import me.spica27.spicamusic.R
import me.spica27.spicamusic.addons.player.PlayerDurationRow
import me.spica27.spicamusic.core.preferences.PreferencesManager
import me.spica27.spicamusic.ui.about.AboutItemDivider
import me.spica27.spicamusic.ui.about.AboutRow
import me.spica27.spicamusic.ui.about.AboutScaffold
import me.spica27.spicamusic.ui.about.AboutSectionCard
import me.spica27.spicamusic.ui.navigation.AnimationRoute
import me.spica27.spicamusic.ui.navigation.CircleOpenRoute
import me.spica27.spicamusic.ui.navigation.LocalBackStack
import me.spica27.spicamusic.ui.navigation.OldEngineRoute
import me.spica27.spicamusic.ui.navigation.PageAnimationRoute
import me.spica27.spicamusic.ui.navigation.RowsAnimationRoute
import me.spica27.spicamusic.ui.navigation.TabsAnimationRoute
import org.koin.compose.koinInject
import kotlin.math.roundToInt

/** The "Animation" row on the Main screen UI page. */
@Composable
fun AnimationEntryCard() {
    val backStack = LocalBackStack.current
    AboutSectionCard(title = stringResource(R.string.anim_title)) {
        AboutRow(
            title = stringResource(R.string.anim_title),
            subtitle = stringResource(R.string.anim_desc),
            icon = Icons.Default.Settings,
            onClick = { backStack.add(AnimationRoute) },
        )
    }
}

/** The list of animations. */
@Composable
fun AnimationScreen() {
    val backStack = LocalBackStack.current
    val scope = rememberCoroutineScope()
    val prefs = koinInject<PreferencesManager>()
    val anim = rememberTabsAnimation()

    fun setOn(on: Boolean) {
        scope.launch { prefs.setFloat(TabsOnKey, if (on) 1f else 0f) }
    }

    val rows = rememberRowsAnimation()

    fun setRowsOn(on: Boolean) {
        scope.launch { prefs.setFloat(RowsOnKey, if (on) 1f else 0f) }
    }

    val screenOn = rememberTabsValue(ScreenAnimKey, 0f) > 0.5f

    fun setScreen(on: Boolean) {
        scope.launch { prefs.setFloat(ScreenAnimKey, if (on) 1f else 0f) }
    }

    val oldEngine = rememberOldEngineConfig()

    fun setOldEngine(on: Boolean) {
        scope.launch { prefs.setFloat(OldEngineOnKey, if (on) 1f else 0f) }
    }

    AboutScaffold(title = stringResource(R.string.anim_title)) {
        item(key = "tabs") {
            AboutSectionCard(title = stringResource(R.string.anim_title)) {
                AboutRow(
                    title = stringResource(R.string.anim_tabs),
                    subtitle = stringResource(R.string.anim_tabs_desc),
                    icon = Icons.Default.Settings,
                    onClick = { backStack.add(TabsAnimationRoute) },
                    trailingContent = { Switch(checked = anim.on, onCheckedChange = ::setOn) },
                )
                AboutItemDivider()
                AboutRow(
                    title = stringResource(R.string.anim_screen),
                    subtitle = stringResource(R.string.anim_screen_desc),
                    icon = Icons.Default.Settings,
                    onClick = { setScreen(!screenOn) },
                    trailingContent = { Switch(checked = screenOn, onCheckedChange = ::setScreen) },
                )
                AboutItemDivider()
                AboutRow(
                    title = stringResource(R.string.anim_rows),
                    subtitle = stringResource(R.string.anim_rows_desc),
                    icon = Icons.Default.Settings,
                    onClick = { backStack.add(RowsAnimationRoute) },
                    trailingContent = { Switch(checked = rows.on, onCheckedChange = ::setRowsOn) },
                )
                AboutItemDivider()
                AboutRow(
                    title = stringResource(R.string.old_engine_title),
                    subtitle = stringResource(R.string.old_engine_desc),
                    icon = Icons.Default.Settings,
                    onClick = { backStack.add(OldEngineRoute) },
                    trailingContent = { Switch(checked = oldEngine.on, onCheckedChange = ::setOldEngine) },
                )
                AboutItemDivider()
                AboutRow(
                    title = stringResource(R.string.circle_open_title),
                    subtitle = stringResource(R.string.circle_open_desc),
                    icon = Icons.Default.Settings,
                    onClick = { backStack.add(CircleOpenRoute) },
                    trailingContent = {
                        Switch(
                            checked = oldEngine.circle,
                            onCheckedChange = { on -> scope.launch { prefs.setFloat(CircleOnKey, if (on) 1f else 0f) } },
                        )
                    },
                )
                AboutItemDivider()
                AboutRow(
                    title = stringResource(R.string.page_anim_title),
                    subtitle = stringResource(R.string.page_anim_desc),
                    icon = Icons.Default.Settings,
                    onClick = { backStack.add(PageAnimationRoute) },
                )
                AboutItemDivider()
                PlayerDurationRow()
            }
        }
    }
}

/** Settings of the Tabs Animation. */
@Composable
fun TabsAnimationScreen() {
    val scope = rememberCoroutineScope()
    val prefs = koinInject<PreferencesManager>()
    val anim = rememberTabsAnimation()

    fun save(key: Preferences.Key<String>, value: Float) {
        scope.launch { prefs.setFloat(key, value) }
    }

    AboutScaffold(title = stringResource(R.string.anim_tabs)) {
        item(key = "settings") {
            AboutSectionCard(title = stringResource(R.string.anim_tabs)) {
                AboutRow(
                    title = stringResource(R.string.anim_tabs),
                    subtitle = stringResource(R.string.anim_tabs_desc),
                    icon = Icons.Default.Settings,
                    onClick = { save(TabsOnKey, if (anim.on) 0f else 1f) },
                    trailingContent = {
                        Switch(checked = anim.on, onCheckedChange = { save(TabsOnKey, if (it) 1f else 0f) })
                    },
                )
                AboutItemDivider()
                Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                    Text(stringResource(R.string.anim_style))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(
                            TabsStyleTogether to R.string.anim_style_together,
                            TabsStyleOneByOne to R.string.anim_style_one_by_one,
                        ).forEach { (id, label) ->
                            FilterChip(
                                selected = anim.style == id,
                                onClick = { save(TabsStyleKey, id.toFloat()) },
                                label = { Text(stringResource(label)) },
                            )
                        }
                    }
                    TabsSlider(R.string.anim_blur, anim.blur, 4f..40f, "") { save(TabsBlurKey, it) }
                    TabsSlider(R.string.anim_time, anim.time, 120f..700f, " ms") { save(TabsTimeKey, it) }
                    TabsSlider(R.string.anim_zoom, anim.zoom, 0f..8f, " %") { save(TabsZoomKey, it) }
                }
                AboutItemDivider()
                AboutRow(
                    title = stringResource(R.string.anim_reset),
                    icon = Icons.Default.Settings,
                    onClick = {
                        save(TabsStyleKey, TabsStyleTogether.toFloat())
                        save(TabsBlurKey, TabsDefaultBlur)
                        save(TabsTimeKey, TabsDefaultTime)
                        save(TabsZoomKey, TabsDefaultZoom)
                    },
                )
            }
        }
    }
}

@Composable
private fun TabsSlider(
    label: Int,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    unit: String,
    onDone: (Float) -> Unit,
) {
    var drag by remember(value) { mutableStateOf(value) }
    Text("${stringResource(label)}: ${drag.roundToInt()}$unit")
    Slider(
        value = drag,
        onValueChange = { drag = it.roundToInt().toFloat() },
        valueRange = range,
        onValueChangeFinished = { onDone(drag) },
    )
}
