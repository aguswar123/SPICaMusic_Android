package me.spica27.spicamusic.addons.fonts

import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.background
import androidx.compose.material3.FilterChip
import kotlinx.coroutines.CoroutineScope
import androidx.annotation.StringRes
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlin.math.roundToInt
import kotlinx.coroutines.launch
import me.spica27.spicamusic.R
import me.spica27.spicamusic.addons.core.rememberAddonManager
import me.spica27.spicamusic.core.preferences.PreferencesManager
import me.spica27.spicamusic.ui.about.AboutItemDivider
import me.spica27.spicamusic.ui.about.AboutRow
import me.spica27.spicamusic.ui.about.AboutScaffold
import me.spica27.spicamusic.ui.about.AboutSectionCard
import me.spica27.spicamusic.ui.navigation.FontsRoute
import me.spica27.spicamusic.ui.navigation.LocalBackStack
import org.koin.compose.koinInject

/** Row shown in the Add-ons list. Opens the Fonts screen. */
@Composable
fun FontsEntryRow() {
    val manager = rememberAddonManager()
    val backStack = LocalBackStack.current
    val on by manager.addonSwitch(FontsAddon).collectAsStateWithLifecycle(initialValue = false)
    AboutRow(
        title = stringResource(R.string.fonts_title),
        subtitle = stringResource(if (on) R.string.fonts_entry_on else R.string.fonts_entry_off),
        icon = Icons.Default.TextFields,
        onClick = { backStack.add(FontsRoute) },
    )
}

@Composable
fun FontsScreen() {
    val context = LocalContext.current
    val manager = rememberAddonManager()
    val prefs = koinInject<PreferencesManager>()
    val scope = rememberCoroutineScope()
    val on by manager.addonSwitch(FontsAddon).collectAsStateWithLifecycle(initialValue = false)
    val flow = remember(prefs, manager) { fontsSnapshotFlow(prefs, manager) }
    val snapshot by flow.collectAsStateWithLifecycle(initialValue = FontsRuntime.last)
    val s = snapshot
    var error by remember { mutableStateOf<Int?>(null) }
    var renaming by remember { mutableStateOf<UserFont?>(null) }
    var making by remember { mutableStateOf<String?>(null) }
    val picker =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) scope.launch { error = UserFonts.add(context, prefs, uri) }
        }
    val baseTypography = remember { Typography() }

    AboutScaffold(title = stringResource(R.string.fonts_title)) {
        item(key = "switch") {
            AboutSectionCard(title = stringResource(R.string.fonts_title)) {
                AboutRow(
                    title = stringResource(R.string.fonts_switch),
                    subtitle = stringResource(R.string.fonts_desc),
                    icon = Icons.Default.TextFields,
                    onClick = { scope.launch { manager.setEnabled(FontsAddon, !on) } },
                    trailingContent = {
                        Switch(checked = on, onCheckedChange = { scope.launch { manager.setEnabled(FontsAddon, it) } })
                    },
                )
            }
        }
        if (s == null) return@AboutScaffold
        item(key = "size_all") {
            AboutSectionCard(title = stringResource(R.string.fonts_size_all_title), subtitle = stringResource(R.string.fonts_size_all_hint)) {
                Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                    FontSlider(
                        label = stringResource(R.string.fonts_size_all),
                        saved = s.sizeAll,
                        min = 50f,
                        max = 150f,
                        unit = "%",
                    ) { value -> scope.launch { prefs.setFloat(FontsKeys.sizeAll, value) } }
                }
            }
        }
        item(key = "presets") {
            AboutSectionCard(title = stringResource(R.string.fonts_presets)) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Button(
                        onClick = { scope.launch { applyPreset(prefs, system = false) } },
                        modifier = Modifier.weight(1f),
                    ) { Text(stringResource(R.string.fonts_preset_aether)) }
                    OutlinedButton(
                        onClick = { scope.launch { applyPreset(prefs, system = true) } },
                        modifier = Modifier.weight(1f),
                    ) { Text(stringResource(R.string.fonts_preset_system)) }
                }
            }
        }

        val fonts = allFonts(context, s.user)
        val roleStyles = buildRoleStyles(context, s)
        (AudioRoles + (FontRole.entries - AudioRoles.toSet())).forEach { role ->
            if (role == AudioRoles.first()) item(key = "group_audio") { FontGroupTitle(R.string.fonts_group_audio) }
            if (role == FontRole.Page) item(key = "group_app") { FontGroupTitle(R.string.fonts_group_app) }
            if (role == FontRole.AlbumTitle) item(key = "group_album") { FontGroupTitle(R.string.fonts_group_album) }
            if (role == FontRole.Lyrics) item(key = "group_lyrics") { FontGroupTitle(R.string.amll_font_group) }
            item(key = "role_${role.id}") {
                val cfg = s.roles.getValue(role)
                val def = fonts.firstOrNull { it.id == cfg.fontId } ?: fonts.firstOrNull { it.id == role.defFont } ?: SystemFont
                AboutSectionCard(title = stringResource(role.title), subtitle = stringResource(role.applies)) {
                    Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                        Text(
                            text = stringResource(role.sample),
                            style =
                                sampleBase(role, baseTypography)
                                    .withRole(roleStyles.getValue(role))
                                    .copy(shadow = roleStyles.getValue(role).textShadow()),
                            color =
                                roleStyles.getValue(role).textColor(
                                    title = roleStyles.getValue(FontRole.SongTitle),
                                    current = MaterialTheme.colorScheme.onSurface,
                                    base = MaterialTheme.colorScheme.onSurface,
                                    accent = MaterialTheme.colorScheme.primary,
                                ),
                            modifier = Modifier.padding(bottom = 8.dp),
                        )
                        FontPicker(selected = def, fonts = fonts) { id -> scope.launch { prefs.setString(FontsKeys.font(role), id) } }
                        WeightSteps(
                            saved = cfg.weight,
                            steps = def.weightSteps,
                        ) { value -> scope.launch { prefs.setFloat(FontsKeys.weight(role), value) } }
                        if (!def.isSystem && !def.variable && !def.multiFile) {
                            Text(
                                text = stringResource(if (def.canMakeWeights) R.string.fonts_make_hint else R.string.fonts_single_weight_hint),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (role != FontRole.Lyrics) {
                            FontSlider(
                                label = stringResource(R.string.fonts_size),
                                saved = cfg.size,
                                min = 50f,
                                max = 150f,
                                unit = "%",
                            ) { value -> scope.launch { prefs.setFloat(FontsKeys.size(role), value) } }
                        }
                        s.looks[role]?.let { look -> LookSettings(role, look, s.looks, prefs, scope) }
                    }
                }
            }
        }

        item(key = "fonts") {
            val roleNames = FontRole.entries.associateWith { stringResource(it.title) }
            AboutSectionCard(title = stringResource(R.string.fonts_list_title), subtitle = stringResource(R.string.fonts_list_hint)) {
                Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Button(onClick = { picker.launch(arrayOf("*/*")) }, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.fonts_add))
                    }
                    error?.let {
                        Text(
                            text = stringResource(it),
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    fonts.forEach { font ->
                        val users = FontRole.entries.filter { s.roles.getValue(it).fontId == font.id }
                        val kind =
                            when {
                                font.isSystem -> stringResource(R.string.fonts_kind_system)
                                font.multiFile -> stringResource(R.string.fonts_kind_files, font.weightSteps.size)
                                font.synth -> stringResource(R.string.fonts_kind_synth, font.wMin.roundToInt(), font.wMax.roundToInt())
                                font.variable -> stringResource(R.string.fonts_kind_variable, font.wMin.roundToInt(), font.wMax.roundToInt())
                                else -> stringResource(R.string.fonts_kind_single)
                            }
                        Column {
                            Text(
                                text = "Aa  ${font.name}",
                                style = TextStyle(fontFamily = familyOf(font, 400), fontSize = MaterialTheme.typography.titleLarge.fontSize),
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = if (font.descRes != null) stringResource(font.descRes) else stringResource(R.string.fonts_desc_user),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = kind,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text =
                                    stringResource(
                                        R.string.fonts_used_for,
                                        if (users.isEmpty()) stringResource(R.string.fonts_not_used) else users.joinToString(", ") { roleNames.getValue(it) },
                                    ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            val user = s.user.firstOrNull { it.id == font.id }
                            if (user != null && font.canMakeWeights) {
                                Button(
                                    onClick = {
                                        scope.launch {
                                            making = user.id
                                            error = UserFonts.makeWeights(context, prefs, user)
                                            making = null
                                        }
                                    },
                                    enabled = making == null,
                                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                                ) {
                                    Text(stringResource(if (making == user.id) R.string.fonts_making else R.string.fonts_make_weights))
                                }
                            }
                            if (user != null) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    TextButton(onClick = { renaming = user }) { Text(stringResource(R.string.fonts_rename)) }
                                    TextButton(onClick = { scope.launch { UserFonts.remove(context, prefs, user) } }) {
                                        Text(stringResource(R.string.fonts_remove))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    renaming?.let { font ->
        var name by remember(font.id) { mutableStateOf(font.name) }
        AlertDialog(
            onDismissRequest = { renaming = null },
            title = { Text(stringResource(R.string.fonts_rename)) },
            text = { OutlinedTextField(value = name, onValueChange = { name = it }, singleLine = true) },
            confirmButton = {
                TextButton(
                    onClick = {
                        scope.launch { UserFonts.rename(prefs, font, name) }
                        renaming = null
                    },
                ) { Text(stringResource(R.string.fonts_save)) }
            },
            dismissButton = { TextButton(onClick = { renaming = null }) { Text(stringResource(R.string.fonts_cancel)) } },
        )
    }
}

private suspend fun applyPreset(
    prefs: PreferencesManager,
    system: Boolean,
) {
    FontRole.entries.forEach { role ->
        prefs.setString(FontsKeys.font(role), if (system) FontIds.System else role.defFont)
        prefs.setFloat(FontsKeys.weight(role), role.defWeight)
        prefs.setFloat(FontsKeys.size(role), 100f)
        if (role in AudioRoles) LookOpt.entries.forEach { prefs.setFloat(it.key(role), it.defaultFor(role)) }
    }
}

@Composable
private fun FontGroupTitle(
    @StringRes title: Int,
) {
    Text(
        text = stringResource(title),
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
    )
}

/** Colour, opacity and shadow of one audio text. */
@Composable
private fun LookSettings(
    role: FontRole,
    look: TextLook,
    all: Map<FontRole, TextLook>,
    prefs: PreferencesManager,
    scope: CoroutineScope,
) {
    fun save(
        opt: LookOpt,
        value: Float,
    ) {
        scope.launch { prefs.setFloat(opt.key(role), value) }
    }

    @Composable
    fun slider(
        @StringRes label: Int,
        opt: LookOpt,
        max: Float,
        unit: String,
    ) {
        FontSlider(label = stringResource(label), saved = look.value(opt), min = 0f, max = max, unit = unit) { save(opt, it) }
    }

    Text(stringResource(R.string.fonts_look_colour), modifier = Modifier.padding(top = 8.dp))
    val choices =
        listOf(
            LookColour.Current to R.string.fonts_look_current,
            LookColour.SameAsTitle to R.string.fonts_look_same,
            LookColour.Accent to R.string.fonts_look_accent,
            LookColour.Custom to R.string.fonts_look_custom,
        ).filter { role != FontRole.SongTitle || it.first != LookColour.SameAsTitle }
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        choices.forEach { (mode, label) ->
            FilterChip(
                selected = look.colour == mode,
                onClick = {
                    save(LookOpt.Colour, mode.toFloat())
                    // An exact match first; the opacity can be lowered afterwards.
                    if (mode == LookColour.SameAsTitle) {
                        all[FontRole.SongTitle]?.let { save(LookOpt.Opacity, it.value(LookOpt.Opacity)) }
                    }
                },
                label = { Text(stringResource(label)) },
            )
        }
    }
    if (look.colour == LookColour.Custom) {
        Box(Modifier.fillMaxWidth().height(24.dp).background(look.custom, RoundedCornerShape(8.dp)))
        slider(R.string.fonts_look_hue, LookOpt.Hue, 360f, "")
        slider(R.string.fonts_look_saturation, LookOpt.Saturation, 100f, "%")
        slider(R.string.fonts_look_brightness, LookOpt.Brightness, 100f, "%")
    }
    slider(R.string.fonts_look_opacity, LookOpt.Opacity, 100f, "%")
    slider(R.string.fonts_look_shadow, LookOpt.Shadow, 100f, "%")
    slider(R.string.fonts_look_blur, LookOpt.Blur, 8f, "dp")
    slider(R.string.fonts_look_distance, LookOpt.Distance, 8f, "dp")
    TextButton(
        onClick = {
            scope.launch {
                AudioRoles.forEach { other ->
                    listOf(LookOpt.Shadow, LookOpt.Blur, LookOpt.Distance).forEach { prefs.setFloat(it.key(other), look.value(it)) }
                }
            }
        },
    ) { Text(stringResource(R.string.fonts_look_shadow_all)) }
}

/** A text style of the original theme that is about as big as the role usually is. */
private fun sampleBase(
    role: FontRole,
    t: Typography,
): TextStyle =
    when (role) {
        FontRole.Page -> t.displaySmall
        FontRole.Head -> t.headlineSmall
        FontRole.Title -> t.titleMedium
        FontRole.Body -> t.bodyLarge
        FontRole.Small -> t.bodySmall
        FontRole.Label -> t.labelLarge
        FontRole.SongTitle -> t.bodyLarge
        FontRole.SongArtist -> t.bodySmall
        FontRole.SongDuration -> t.bodySmall
        FontRole.AlbumTitle -> t.headlineSmall
        FontRole.AlbumInfo -> t.bodyMedium
        FontRole.Lyrics -> t.headlineMedium
    }

@Composable
private fun FontPicker(
    selected: FontDef,
    fonts: List<FontDef>,
    onPick: (String) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    Box(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        OutlinedButton(onClick = { open = true }, modifier = Modifier.fillMaxWidth()) { Text(selected.name) }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            fonts.forEach { font ->
                DropdownMenuItem(
                    text = { Text(font.name) },
                    onClick = {
                        open = false
                        onPick(font.id)
                    },
                )
            }
        }
    }
}

private val WeightNames =
    listOf(
        R.string.fonts_w_100,
        R.string.fonts_w_200,
        R.string.fonts_w_300,
        R.string.fonts_w_400,
        R.string.fonts_w_500,
        R.string.fonts_w_600,
        R.string.fonts_w_700,
        R.string.fonts_w_800,
        R.string.fonts_w_900,
    )

/**
 * The weight as named steps: Thin, Extra light, Light, Regular, Medium, Semi bold, Bold, Extra bold,
 * Black (100 to 900). Only the steps the font really has are shown. Saved when the finger is lifted.
 */
@Composable
private fun WeightSteps(
    saved: Float,
    steps: List<Int>,
    onCommit: (Float) -> Unit,
) {
    val list = steps.ifEmpty { listOf(400) }
    val first = (list.first() / 100).coerceIn(1, 9)
    val last = (list.last() / 100).coerceIn(first, 9)
    val savedStep = (saved / 100f).roundToInt().coerceIn(first, last)
    var shown by remember(savedStep, first, last) { mutableIntStateOf(savedStep) }
    var changed by remember(savedStep, first, last) { mutableStateOf(false) }
    Text("${stringResource(R.string.fonts_weight)}: ${stringResource(WeightNames[shown - 1])} (${shown * 100})")
    if (last > first) {
        Slider(
            value = shown.toFloat(),
            onValueChange = {
                shown = it.roundToInt().coerceIn(first, last)
                changed = true
            },
            valueRange = first.toFloat()..last.toFloat(),
            steps = last - first - 1,
            onValueChangeFinished = {
                if (changed) {
                    changed = false
                    onCommit(shown * 100f)
                }
            },
        )
    }
}

/** Smooth slider (whole numbers). The value is saved when the finger is lifted. */
@Composable
private fun FontSlider(
    label: String,
    saved: Float,
    min: Float,
    max: Float,
    unit: String,
    onCommit: (Float) -> Unit,
) {
    // The shown value stays where the finger left it until the saved value arrives. (Clearing it at
    // once made the slider jump back for a moment, because saving a font change redraws the whole app.)
    var shown by remember(saved) { mutableFloatStateOf(saved) }
    var changed by remember(saved) { mutableStateOf(false) }
    val value = shown.coerceIn(min, max)
    Text("$label: ${value.roundToInt()}${if (unit.isEmpty()) "" else " $unit"}")
    Slider(
        value = value,
        onValueChange = {
            shown = it.roundToInt().toFloat()
            changed = true
        },
        valueRange = min..max,
        onValueChangeFinished = {
            if (changed) {
                changed = false
                onCommit(shown)
            }
        },
    )
}
