package me.spica27.spicamusic.addons.colordodge

import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import me.spica27.spicamusic.R
import me.spica27.spicamusic.addons.core.rememberAddonManager
import me.spica27.spicamusic.core.preferences.PreferencesManager
import me.spica27.spicamusic.ui.about.AboutRow
import me.spica27.spicamusic.ui.about.AboutScaffold
import me.spica27.spicamusic.ui.about.AboutSectionCard
import me.spica27.spicamusic.ui.navigation.ColorDodgeRoute
import me.spica27.spicamusic.ui.navigation.LocalBackStack
import org.koin.compose.koinInject

/** Row shown in the Add-ons list. Opens the Color Dodge screen. */
@Composable
fun ColorDodgeEntryRow() {
    val manager = rememberAddonManager()
    val backStack = LocalBackStack.current
    val on by manager.addonSwitch(ColorDodgeAddon).collectAsStateWithLifecycle(initialValue = false)
    AboutRow(
        title = stringResource(R.string.cdodge_title),
        subtitle = stringResource(if (on) R.string.cdodge_entry_on else R.string.cdodge_entry_off),
        icon = Icons.Default.Palette,
        onClick = { backStack.add(ColorDodgeRoute) },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ColorDodgeScreen() {
    val context = LocalContext.current
    val prefs = koinInject<PreferencesManager>()
    val store = remember(prefs) { ColorDodgeStore(prefs) }
    val manager = rememberAddonManager()
    val scope = rememberCoroutineScope()
    val own by manager.addonSwitch(ColorDodgeAddon).collectAsStateWithLifecycle(initialValue = false)
    val master by manager.masterEnabled.collectAsStateWithLifecycle(initialValue = false)
    val saved by store.flow.collectAsStateWithLifecycle(initialValue = ColorDodgeSettings())

    // The text box keeps its own copy so typing is smooth; it is saved on every change.
    var text by remember { mutableStateOf("") }
    var loaded by remember { mutableStateOf(false) }
    LaunchedEffect(store) {
        text = store.flow.first().text
        loaded = true
    }
    var drag by remember { mutableStateOf<Float?>(null) }
    var picked by remember { mutableStateOf<ImageBitmap?>(null) }
    val picker =
        rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
            if (uri != null) {
                scope.launch { picked = withContext(Dispatchers.IO) { loadImage(context, uri) } }
            }
        }

    val s =
        saved.copy(
            text = if (loaded) text else saved.text,
            opacity = drag ?: saved.opacity,
        )

    AboutScaffold(title = stringResource(R.string.cdodge_settings)) {
        item(key = "switch") {
            AboutSectionCard(
                title = stringResource(R.string.cdodge_title),
                subtitle = stringResource(R.string.cdodge_desc),
            ) {
                AboutRow(
                    title = stringResource(R.string.cdodge_enable),
                    subtitle = if (master) null else stringResource(R.string.cdodge_master_off),
                    icon = Icons.Default.Palette,
                    onClick = { scope.launch { manager.setEnabled(ColorDodgeAddon, !own) } },
                    trailingContent = {
                        Switch(
                            checked = own,
                            onCheckedChange = { scope.launch { manager.setEnabled(ColorDodgeAddon, it) } },
                        )
                    },
                )
            }
        }
        item(key = "preview") {
            AboutSectionCard(
                title = stringResource(R.string.cdodge_preview),
                subtitle = stringResource(R.string.cdodge_preview_hint),
            ) {
                Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                    Stage(s = s, image = picked)
                }
            }
        }
        item(key = "text") {
            AboutSectionCard(title = stringResource(R.string.cdodge_text)) {
                OutlinedTextField(
                    value = s.text,
                    onValueChange = {
                        text = it
                        scope.launch { store.setText(it) }
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                )
            }
        }
        item(key = "blend") {
            AboutSectionCard(
                title = stringResource(R.string.cdodge_blend),
                subtitle = stringResource(R.string.cdodge_blend_hint),
            ) {
                ChipRow(
                    items = CdBlend.entries.map { it to it.label },
                    selected = s.blend,
                    onPick = { scope.launch { store.setBlend(it) } },
                )
            }
        }
        item(key = "font") {
            AboutSectionCard(title = stringResource(R.string.cdodge_font)) {
                ChipRow(
                    items = CdFont.entries.map { it to it.label },
                    selected = s.font,
                    onPick = { scope.launch { store.setFont(it) } },
                )
            }
        }
        item(key = "fill") {
            AboutSectionCard(title = stringResource(R.string.cdodge_fill)) {
                ChipRow(
                    items = CdFill.entries.map { it to it.label },
                    selected = s.fill,
                    onPick = { scope.launch { store.setFill(it) } },
                )
            }
        }
        item(key = "opacity") {
            AboutSectionCard(title = stringResource(R.string.cdodge_opacity)) {
                Text(
                    text = stringResource(R.string.cdodge_opacity_value, (s.opacity * 100).roundToInt()),
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
                Slider(
                    value = s.opacity,
                    onValueChange = { drag = it },
                    valueRange = 0.2f..1f,
                    onValueChangeFinished = {
                        val end = drag
                        if (end != null) {
                            scope.launch {
                                store.setOpacity(end)
                                drag = null
                            }
                        }
                    },
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
            }
        }
        item(key = "backdrop") {
            AboutSectionCard(
                title = stringResource(R.string.cdodge_backdrop),
                subtitle = stringResource(R.string.cdodge_backdrop_hint),
            ) {
                ChipRow(
                    items = CdBackdrop.entries.map { it to it.label },
                    selected = if (picked == null) s.backdrop else null,
                    onPick = {
                        picked = null
                        scope.launch { store.setBackdrop(it) }
                    },
                )
                FlowRow(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(onClick = { picker.launch("image/*") }) {
                        Text(stringResource(R.string.cdodge_upload))
                    }
                    if (picked != null) {
                        OutlinedButton(onClick = { picked = null }) {
                            Text(stringResource(R.string.cdodge_remove_image))
                        }
                    }
                }
            }
        }
        item(key = "reset") {
            AboutSectionCard(
                title = stringResource(R.string.cdodge_note_title),
                subtitle = stringResource(R.string.cdodge_note),
            ) {
                OutlinedButton(
                    onClick = {
                        picked = null
                        text = ColorDodgeSettings().text
                        scope.launch { store.reset() }
                    },
                    modifier = Modifier.padding(horizontal = 16.dp),
                ) {
                    Text(stringResource(R.string.cdodge_reset))
                }
            }
        }
    }
}

/** The preview poster. It is one offscreen layer, so the text blends only with this backdrop. */
@Composable
private fun Stage(
    s: ColorDodgeSettings,
    image: ImageBitmap?,
) {
    Box(
        modifier =
            Modifier
                .fillMaxWidth()
                .height(300.dp)
                .graphicsLayer {
                    shape = RoundedCornerShape(24.dp)
                    clip = true
                    compositingStrategy = CompositingStrategy.Offscreen
                }.drawBehind { if (image == null) drawCdBackdrop(s.backdrop) },
        contentAlignment = Alignment.CenterStart,
    ) {
        if (image != null) {
            Image(
                bitmap = image,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize(),
            )
        }
        ColorDodgeText(
            text = s.text.ifEmpty { " " },
            settings = s,
            modifier = Modifier.padding(horizontal = 22.dp),
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun <T> ChipRow(
    items: List<Pair<T, Int>>,
    selected: T?,
    onPick: (T) -> Unit,
) {
    FlowRow(
        modifier = Modifier.padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items.forEach { (item, label) ->
            FilterChip(
                selected = item == selected,
                onClick = { onPick(item) },
                label = { Text(stringResource(label)) },
            )
        }
    }
}

/** Reads a picked photo, shrunk so it never uses much memory. Returns null if it cannot be read. */
private fun loadImage(
    context: Context,
    uri: Uri,
): ImageBitmap? =
    runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        var sample = 1
        while (bounds.outWidth / sample > 1600 || bounds.outHeight / sample > 1600) sample *= 2
        val real = BitmapFactory.Options().apply { inSampleSize = sample }
        context.contentResolver
            .openInputStream(uri)
            ?.use { BitmapFactory.decodeStream(it, null, real) }
            ?.asImageBitmap()
    }.getOrNull()
