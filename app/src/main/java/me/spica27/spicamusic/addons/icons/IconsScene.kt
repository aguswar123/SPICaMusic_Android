package me.spica27.spicamusic.addons.icons

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import me.spica27.spicamusic.R
import me.spica27.spicamusic.addons.core.Addon
import me.spica27.spicamusic.addons.core.rememberAddonManager
import me.spica27.spicamusic.core.preferences.PreferencesManager
import me.spica27.spicamusic.ui.about.AboutItemDivider
import me.spica27.spicamusic.ui.about.AboutRow
import me.spica27.spicamusic.ui.about.AboutScaffold
import me.spica27.spicamusic.ui.about.AboutSectionCard
import me.spica27.spicamusic.ui.navigation.IconsRoute
import me.spica27.spicamusic.ui.navigation.LocalBackStack
import org.koin.compose.koinInject
import androidx.compose.material3.Icon as M3Icon

/** Custom icons: pick your own PNG for the icons of the app. Listed in the Main screen UI menu. */
object IconsAddon : Addon {
    override val id = "custom_icons"
    override val titleRes = R.string.icons_title
    override val descriptionRes = R.string.icons_desc
    override val defaultEnabled = false
}

/** Row in the Main screen UI menu: switch, and a tap opens the list. */
@Composable
fun IconsEntryCard() {
    val manager = rememberAddonManager()
    val scope = rememberCoroutineScope()
    val backStack = LocalBackStack.current
    val on by manager.addonSwitch(IconsAddon).collectAsStateWithLifecycle(initialValue = false)
    AboutSectionCard(title = stringResource(R.string.icons_group)) {
        AboutRow(
            title = stringResource(R.string.icons_title),
            subtitle = stringResource(R.string.icons_desc),
            icon = Icons.Default.Edit,
            onClick = { backStack.add(IconsRoute) },
            trailingContent = {
                Switch(checked = on, onCheckedChange = { scope.launch { manager.setEnabled(IconsAddon, it) } })
            },
        )
    }
}

@Composable
fun IconsScreen() {
    val context = LocalContext.current
    IconsState.start(context)
    val manager = rememberAddonManager()
    val prefs = koinInject<PreferencesManager>()
    val scope = rememberCoroutineScope()
    val on by manager.addonSwitch(IconsAddon).collectAsStateWithLifecycle(initialValue = false)
    val tint by prefs.getBoolean(IconsTintKey, true).collectAsStateWithLifecycle(initialValue = true)
    var query by remember { mutableStateOf("") }
    var onlyCustom by remember { mutableStateOf(false) }
    var pending by remember { mutableStateOf<String?>(null) }

    fun toast(
        @StringRes res: Int,
    ) = Toast.makeText(context, res, Toast.LENGTH_SHORT).show()

    val picker =
        rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
            val id = pending
            pending = null
            if (uri != null && id != null) {
                val out = IconFiles.save(context, id, uri)
                when (out.result) {
                    SaveResult.OK -> {
                        out.bitmap?.let { IconsState.bitmaps[id] = it }
                        toast(R.string.icons_changed)
                    }
                    SaveResult.NOT_SQUARE -> toast(R.string.icons_not_square)
                    SaveResult.FAILED -> toast(R.string.icons_failed)
                }
            }
        }

    val q = query.trim().lowercase()
    val shown =
        IconRegistry.filter {
            (q.isEmpty() || it.label.lowercase().contains(q)) && (!onlyCustom || IconsState.bitmaps.containsKey(it.id))
        }
    val customCount = IconRegistry.count { IconsState.bitmaps.containsKey(it.id) }

    AboutScaffold(title = stringResource(R.string.icons_title)) {
        item(key = "switches") {
            AboutSectionCard(title = stringResource(R.string.icons_group)) {
                AboutRow(
                    title = stringResource(R.string.icons_title),
                    subtitle = stringResource(R.string.icons_switch_desc),
                    icon = Icons.Default.Edit,
                    onClick = { scope.launch { manager.setEnabled(IconsAddon, !on) } },
                    trailingContent = {
                        Switch(checked = on, onCheckedChange = { scope.launch { manager.setEnabled(IconsAddon, it) } })
                    },
                )
                AboutItemDivider()
                AboutRow(
                    title = stringResource(R.string.icons_tint),
                    subtitle = stringResource(R.string.icons_tint_desc),
                    icon = Icons.Default.Edit,
                    onClick = { scope.launch { prefs.setBoolean(IconsTintKey, !tint) } },
                    trailingContent = {
                        Switch(checked = tint, onCheckedChange = { scope.launch { prefs.setBoolean(IconsTintKey, it) } })
                    },
                )
            }
        }
        item(key = "tools") {
            Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    singleLine = true,
                    label = { Text(stringResource(R.string.icons_search)) },
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    FilterChip(
                        selected = onlyCustom,
                        onClick = { onlyCustom = !onlyCustom },
                        label = { Text(stringResource(R.string.icons_customized)) },
                    )
                    Text(
                        stringResource(R.string.icons_count, customCount, IconRegistry.size),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text(
                    stringResource(R.string.icons_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (shown.isEmpty()) {
            item(key = "empty") {
                Text(
                    stringResource(R.string.icons_empty),
                    modifier = Modifier.padding(16.dp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        IconGroup.entries.forEach { group ->
            val list = shown.filter { it.group == group }
            if (list.isNotEmpty()) {
                item(key = group.name) {
                    AboutSectionCard(title = stringResource(group.title)) {
                        list.forEach { entry ->
                            IconRow(
                                entry = entry,
                                tint = tint,
                                onChange = {
                                    pending = entry.id
                                    picker.launch("image/png")
                                },
                                onReset = {
                                    IconFiles.delete(context, entry.id)
                                    IconsState.bitmaps.remove(entry.id)
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun IconRow(
    entry: IconEntry,
    tint: Boolean,
    onChange: () -> Unit,
    onReset: () -> Unit,
) {
    val bmp = IconsState.bitmaps[entry.id]
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center,
        ) {
            val vector = entry.vector
            if (bmp != null) {
                M3Icon(
                    painter = remember(bmp) { CustomIconPainter(bmp) },
                    contentDescription = null,
                    // Keeps the shape of an audio logo that is not square.
                    modifier = Modifier.size(width = 28.dp, height = 28.dp * (bmp.height.toFloat() / bmp.width).coerceAtMost(1.4f)),
                    tint = if (tint) LocalContentColor.current else Color.Unspecified,
                )
            } else if (vector != null) {
                M3Icon(imageVector = vector, contentDescription = null, modifier = Modifier.size(28.dp))
            } else {
                M3Icon(
                    painter = androidx.compose.ui.res.painterResource(entry.res),
                    contentDescription = null,
                    modifier = Modifier.size(28.dp),
                )
            }
        }
        Column(Modifier.weight(1f)) {
            Text(entry.label, style = MaterialTheme.typography.bodyMedium)
            Text(
                stringResource(if (bmp != null) R.string.icons_custom_png else R.string.icons_original),
                style = MaterialTheme.typography.labelSmall,
                color = if (bmp != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        TextButton(onClick = onChange) { Text(stringResource(R.string.icons_change)) }
        if (bmp != null) TextButton(onClick = onReset) { Text(stringResource(R.string.icons_reset)) }
    }
}
