package me.spica27.spicamusic.addons.debug

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import me.spica27.spicamusic.R
import me.spica27.spicamusic.addons.core.rememberAddonManager
import me.spica27.spicamusic.ui.about.AboutItemDivider
import me.spica27.spicamusic.ui.about.AboutRow
import me.spica27.spicamusic.ui.about.AboutScaffold
import me.spica27.spicamusic.ui.about.AboutSectionCard

/** History of the saved recordings. Tap one to read it, copy it or save it to Downloads. */
@Composable
fun DebugHistoryScreen() {
    var open by remember { mutableStateOf<String?>(null) }
    var version by remember { mutableIntStateOf(0) }
    BackHandler(enabled = open != null) { open = null }
    val name = open
    if (name == null) {
        DebugList(version = version, onOpen = { open = it })
    } else {
        DebugViewer(
            name = name,
            onDeleted = {
                open = null
                version++
            },
        )
    }
}

@Composable
private fun DebugList(
    version: Int,
    onOpen: (String) -> Unit,
) {
    val context = LocalContext.current
    val manager = rememberAddonManager()
    val scope = rememberCoroutineScope()
    val on by manager.addonSwitch(DebugAddon).collectAsStateWithLifecycle(initialValue = false)
    val recording by DebugRecorder.recording.collectAsStateWithLifecycle()
    val files by produceState(emptyList<DebugLogInfo>(), version, recording) {
        value = withContext(Dispatchers.IO) { DebugStore.list(context) }
    }

    AboutScaffold(title = stringResource(R.string.dbg_history_title)) {
        item(key = "switch") {
            AboutSectionCard(title = stringResource(R.string.dbg_title)) {
                AboutRow(
                    title = stringResource(R.string.dbg_enable),
                    subtitle = stringResource(R.string.dbg_enable_desc),
                    icon = Icons.Default.FiberManualRecord,
                    onClick = { scope.launch { manager.setEnabled(DebugAddon, !on) } },
                    trailingContent = {
                        Switch(checked = on, onCheckedChange = { scope.launch { manager.setEnabled(DebugAddon, it) } })
                    },
                )
            }
        }
        item(key = "files") {
            AboutSectionCard(title = stringResource(R.string.dbg_history_header)) {
                if (files.isEmpty()) {
                    AboutRow(title = stringResource(R.string.dbg_empty), icon = Icons.Default.BugReport)
                } else {
                    files.forEachIndexed { index, file ->
                        if (index > 0) AboutItemDivider()
                        AboutRow(
                            title = file.label,
                            subtitle = file.sizeText,
                            icon = Icons.Default.BugReport,
                            onClick = { onOpen(file.name) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DebugViewer(
    name: String,
    onDeleted: () -> Unit,
) {
    val context = LocalContext.current
    val text by produceState<String?>(null, name) {
        value = withContext(Dispatchers.IO) { DebugStore.read(context, name) }
    }
    val lines = remember(text) { text?.lines().orEmpty() }
    val scope = rememberCoroutineScope()

    AboutScaffold(title = name) {
        item(key = "actions") {
            AboutSectionCard(title = stringResource(R.string.dbg_actions)) {
                AboutRow(
                    title = stringResource(R.string.dbg_copy),
                    icon = Icons.Default.ContentCopy,
                    onClick = { text?.let { copyLog(context, it) } },
                )
                AboutItemDivider()
                AboutRow(
                    title = stringResource(R.string.dbg_save),
                    icon = Icons.Default.Save,
                    onClick = {
                        scope.launch {
                            val ok = withContext(Dispatchers.IO) { DebugStore.saveToDownloads(context, name) }
                            toast(context, if (ok) R.string.dbg_save_done else R.string.dbg_save_failed)
                        }
                    },
                )
                AboutItemDivider()
                AboutRow(
                    title = stringResource(R.string.dbg_delete),
                    icon = Icons.Default.Delete,
                    onClick = {
                        DebugStore.delete(context, name)
                        onDeleted()
                    },
                )
            }
        }
        if (text == null) {
            item(key = "loading") {
                Text(stringResource(R.string.dbg_loading), Modifier.padding(16.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            items(lines.size) { i ->
                Text(
                    text = lines[i],
                    modifier = Modifier.padding(horizontal = 16.dp),
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.sp,
                    lineHeight = 14.sp,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }
}

private const val CLIP_LIMIT = 400_000
private const val CLIP_HEAD = 30_000

/** Copies the log. A very large log is cut in the middle, because the clipboard has a size limit. */
private fun copyLog(
    context: Context,
    full: String,
) {
    val cut = full.length > CLIP_LIMIT
    val text =
        if (cut) {
            full.take(CLIP_HEAD) + "\n[... middle cut for the clipboard, use Save to Downloads for the full log ...]\n" +
                full.takeLast(CLIP_LIMIT - CLIP_HEAD)
        } else {
            full
        }
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    clipboard.setPrimaryClip(ClipData.newPlainText("debug log", text))
    toast(context, if (cut) R.string.dbg_copy_cut else R.string.dbg_copy_done)
}

private fun toast(
    context: Context,
    res: Int,
) {
    Toast.makeText(context.applicationContext, res, Toast.LENGTH_LONG).show()
}
