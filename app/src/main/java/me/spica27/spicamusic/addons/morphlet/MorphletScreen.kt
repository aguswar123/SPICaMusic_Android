/*
 * Kotlin / Compose port of Morphlet (https://github.com/rit3zh/morphlet).
 * Copyright (c) 2026 rit3zh. MIT License, see NOTICE.md.
 */
package me.spica27.spicamusic.addons.morphlet

import androidx.annotation.StringRes
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import me.spica27.spicamusic.R
import me.spica27.spicamusic.addons.core.Addon
import me.spica27.spicamusic.addons.core.rememberAddonManager
import me.spica27.spicamusic.core.preferences.PreferencesManager
import me.spica27.spicamusic.ui.about.AboutRow
import me.spica27.spicamusic.ui.about.AboutScaffold
import me.spica27.spicamusic.ui.about.AboutSectionCard
import me.spica27.spicamusic.ui.navigation.LocalBackStack
import me.spica27.spicamusic.ui.navigation.MorphletRoute
import org.koin.compose.koinInject

/**
 * Morphlet trays. It has its own screen, so it is not in AddonRegistry.all.
 * The switch does not change the app yet; the demo works with it on or off.
 */
object MorphletAddon : Addon {
    override val id = "morphlet"
    override val titleRes = R.string.morphlet_title
    override val descriptionRes = R.string.morphlet_desc
}

/** Row shown in the Add-ons list. */
@Composable
fun MorphletEntryRow() {
    val manager = rememberAddonManager()
    val backStack = LocalBackStack.current
    val on by manager.addonSwitch(MorphletAddon).collectAsStateWithLifecycle(initialValue = false)
    AboutRow(
        title = stringResource(R.string.morphlet_title),
        subtitle = stringResource(if (on) R.string.morphlet_entry_on else R.string.morphlet_entry_off),
        icon = Icons.Default.Extension,
        onClick = { backStack.add(MorphletRoute) },
    )
}

@Composable
fun MorphletScreen() {
    val manager = rememberAddonManager()
    val prefs = koinInject<PreferencesManager>()
    val scope = rememberCoroutineScope()
    val own by manager.addonSwitch(MorphletAddon).collectAsStateWithLifecycle(initialValue = false)
    val master by manager.masterEnabled.collectAsStateWithLifecycle(initialValue = false)
    val presetFlow = remember(prefs) { prefs.getString(MorphletPresetKey, MorphletPreset.Default.id) }
    val presetId by presetFlow.collectAsStateWithLifecycle(initialValue = MorphletPreset.Default.id)
    val preset = MorphletPreset.of(presetId)
    var demoOpen by remember { mutableStateOf(false) }
    // Test switches for the demo only; they are not saved.
    var longContent by remember { mutableStateOf(false) }
    var dismissible by remember { mutableStateOf(true) }
    var fadeOnDrag by remember { mutableStateOf(true) }
    var transition by remember { mutableStateOf(MorphletTransition.Morph) }
    var page by remember { mutableStateOf(MorphletWalletPage.Menu) }

    AboutScaffold(title = stringResource(R.string.morphlet_title)) {
        item(key = "switch") {
            AboutSectionCard(
                title = stringResource(R.string.morphlet_title),
                subtitle = stringResource(R.string.morphlet_desc),
            ) {
                AboutRow(
                    title = stringResource(R.string.morphlet_enable),
                    subtitle = if (master) null else stringResource(R.string.morphlet_master_off),
                    icon = Icons.Default.Extension,
                    onClick = { scope.launch { manager.setEnabled(MorphletAddon, !own) } },
                    trailingContent = {
                        Switch(
                            checked = own,
                            onCheckedChange = { scope.launch { manager.setEnabled(MorphletAddon, it) } },
                        )
                    },
                )
            }
        }
        item(key = "demo") {
            AboutSectionCard(
                title = stringResource(R.string.morphlet_demo_title),
                subtitle = stringResource(R.string.morphlet_demo_hint),
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(stringResource(R.string.morphlet_preset))
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        MorphletPreset.entries.forEach { item ->
                            FilterChip(
                                selected = item == preset,
                                onClick = { scope.launch { prefs.setString(MorphletPresetKey, item.id) } },
                                label = { Text(stringResource(item.label)) },
                            )
                        }
                    }
                    Text(stringResource(R.string.morphlet_transition))
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        MorphletTransition.entries.forEach { item ->
                            FilterChip(
                                selected = item == transition,
                                onClick = { transition = item },
                                label = { Text(stringResource(item.label())) },
                            )
                        }
                    }
                    DemoSwitch(R.string.morphlet_demo_long, longContent) { longContent = it }
                    DemoSwitch(R.string.morphlet_demo_dismissible, dismissible) { dismissible = it }
                    DemoSwitch(R.string.morphlet_demo_fade, fadeOnDrag) { fadeOnDrag = it }
                    Button(
                        onClick = {
                            page = MorphletWalletPage.Menu
                            demoOpen = true
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(stringResource(R.string.morphlet_demo_button))
                    }
                }
            }
        }
    }

    val animation = remember(preset) { preset.animation() }
    MorphletTray(
        open = demoOpen,
        onDismissRequest = { demoOpen = false },
        animation = animation,
        title = stringResource(R.string.morphlet_tray_title),
        dismissible = dismissible,
        fadeOnDrag = fadeOnDrag,
    ) {
        MorphletPages(
            page = page,
            transition = transition,
            animation = animation,
            isBack = { _, to -> to == MorphletWalletPage.Menu },
        ) { item ->
            MorphletWalletContent(
                page = item,
                longContent = longContent,
                onPage = { page = it },
                onClose = { demoOpen = false },
            )
        }
    }
}

@StringRes
private fun MorphletTransition.label(): Int =
    when (this) {
        MorphletTransition.Morph -> R.string.morphlet_transition_morph
        MorphletTransition.Slide -> R.string.morphlet_transition_slide
        MorphletTransition.Fade -> R.string.morphlet_transition_fade
        MorphletTransition.Scale -> R.string.morphlet_transition_scale
    }

@Composable
private fun DemoSwitch(
    @StringRes label: Int,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(stringResource(label))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
