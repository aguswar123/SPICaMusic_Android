package me.spica27.spicamusic.addons.artistpage

import me.spica27.spicamusic.addons.library.SongEdgeSettings
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import androidx.compose.ui.unit.Dp
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Slider
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.launch
import me.spica27.spicamusic.R
import me.spica27.spicamusic.addons.albumpage.AlbumPageGroup
import me.spica27.spicamusic.addons.albumpage.AlbumPageOpt
import me.spica27.spicamusic.addons.albumpage.AlbumPageOptRow
import me.spica27.spicamusic.addons.core.collectWarm
import me.spica27.spicamusic.core.preferences.PreferencesManager
import me.spica27.spicamusic.ui.about.AboutRow
import me.spica27.spicamusic.ui.about.AboutScaffold
import me.spica27.spicamusic.ui.about.AboutSectionCard
import me.spica27.spicamusic.ui.navigation.ArtistPageViewRoute
import me.spica27.spicamusic.ui.navigation.LocalBackStack
import org.koin.compose.koinInject

/** The album page options the artist page uses. MoreAlign places its section titles. */
private val ArtistOpts: List<AlbumPageOpt> =
    AlbumPageOpt.entries.filter { opt ->
        opt.group != AlbumPageGroup.Songs &&
            opt != AlbumPageOpt.ArtistSize &&
            opt != AlbumPageOpt.NameGap &&
            opt != AlbumPageOpt.ShowArtist
    }

/** Saved apart from the album page's own values. */
private val AlbumPageOpt.artistKey get() = stringPreferencesKey("artist_page_$name")

private val AlbumPageOpt.artistDefault: Float
    get() = if (this == AlbumPageOpt.BubblePos) 1f else default

/** Labels that would say "Album" on the artist page. */
private val AlbumPageOpt.artistLabel: Int
    get() =
        when (this) {
            AlbumPageOpt.NameSize -> R.string.artist_page_name_size
            AlbumPageOpt.TextAlign -> R.string.artist_page_name_position
            AlbumPageOpt.MoreAlign -> R.string.artist_page_title_position
            else -> label
        }

internal enum class ArtistSection(
    @StringRes val title: Int,
) {
    Songs(R.string.artist_page_songs),
    Albums(R.string.artist_page_albums),
    AppearsOn(R.string.artist_page_appears_on),
    Composed(R.string.artist_page_composed),
    Lyrics(R.string.artist_page_lyrics_by),
    ;

    val key = stringPreferencesKey("artist_page_section_$name")
}

private val ListeningTimeKey = stringPreferencesKey("artist_page_listening_time")

/** The "Show listening time" switch, off by default. */
@Composable
internal fun rememberShowListeningTime(): Boolean {
    val prefs = koinInject<PreferencesManager>()
    val flow = remember { prefs.getFloat(ListeningTimeKey, 0f) }
    return flow.collectWarm("artist_page_listening_time", 0f).value >= 0.5f
}

private val OuterDividersKey = stringPreferencesKey("artist_page_song_outer_lines")

/** The first and last divider switch of the song lists, off by default. */
@Composable
internal fun rememberArtistOuterDividers(): Boolean {
    val prefs = koinInject<PreferencesManager>()
    val flow = remember { prefs.getFloat(OuterDividersKey, 0f) }
    return flow.collectWarm("artist_page_song_outer_lines", 0f).value >= 0.5f
}

private val TitleSpacingKey = stringPreferencesKey("artist_page_title_spacing")
private const val TITLE_SPACING = 20f
private const val TITLE_SPACING_MAX = 48f

/** The space above and under the section titles. */
@Composable
internal fun rememberArtistTitleSpacing(): Dp {
    val prefs = koinInject<PreferencesManager>()
    val flow = remember { prefs.getFloat(TitleSpacingKey, TITLE_SPACING) }
    return flow.collectWarm("artist_page_title_spacing", TITLE_SPACING).value.dp
}

private val AudioIconSizeKey = stringPreferencesKey("artist_page_audio_icon_size")
private val DolbyWeightKey = stringPreferencesKey("artist_page_dolby_weight")

/** Audio logo size in percent; 100 is about the height of the capital letters. */
@Composable
internal fun rememberAudioIconSize(): Float {
    val prefs = koinInject<PreferencesManager>()
    val flow = remember { prefs.getFloat(AudioIconSizeKey, 100f) }
    return flow.collectWarm("artist_page_audio_icon_size", 100f).value
}

/** Weight of the word "Dolby", 0 = the same as the text. */
@Composable
internal fun rememberDolbyWeight(): Float {
    val prefs = koinInject<PreferencesManager>()
    val flow = remember { prefs.getFloat(DolbyWeightKey, 0f) }
    return flow.collectWarm("artist_page_dolby_weight", 0f).value
}

private val LogoOffsetKey = stringPreferencesKey("artist_page_logo_offset")
private val LogoLeftKey = stringPreferencesKey("artist_page_logo_left")

/** How far the audio logo is moved down (negative = up), in dp. */
@Composable
internal fun rememberLogoOffset(): Float {
    val prefs = koinInject<PreferencesManager>()
    val flow = remember { prefs.getFloat(LogoOffsetKey, 0f) }
    return flow.collectWarm("artist_page_logo_offset", 0f).value
}

/** Whether the audio tag comes before the listening time. */
@Composable
internal fun rememberLogoLeft(): Boolean {
    val prefs = koinInject<PreferencesManager>()
    val flow = remember { prefs.getFloat(LogoLeftKey, 0f) }
    return flow.collectWarm("artist_page_logo_left", 0f).value.roundToInt() == ROW_LOGO_LEFT
}

/** Right, left or before the title. */
@Composable
internal fun rememberLogoPosition(): Int {
    val prefs = koinInject<PreferencesManager>()
    val flow = remember { prefs.getFloat(LogoLeftKey, 0f) }
    return flow.collectWarm("artist_page_logo_left", 0f).value.roundToInt()
}

private val LogoOnlyKey = stringPreferencesKey("artist_page_logo_only")

/** Whether the audio tag is its logo alone, without the name. */
@Composable
internal fun rememberLogoOnly(): Boolean {
    val prefs = koinInject<PreferencesManager>()
    val flow = remember { prefs.getFloat(LogoOnlyKey, 0f) }
    return flow.collectWarm("artist_page_logo_only", 0f).value >= 0.5f
}

/** Header values of the artist page, as a full album page map so the shared parts can read it. */
@Composable
internal fun rememberArtistPageValues(): Map<AlbumPageOpt, Float> {
    val prefs = koinInject<PreferencesManager>()
    return AlbumPageOpt.entries.associateWith { opt ->
        if (opt in ArtistOpts) {
            val flow = remember(opt) { prefs.getFloat(opt.artistKey, opt.artistDefault) }
            flow.collectWarm("artist_page_" + opt.name, opt.artistDefault).value
        } else {
            opt.artistDefault
        }
    }
}

/** The sections that are switched on. */
@Composable
internal fun rememberArtistSections(): Set<ArtistSection> {
    val prefs = koinInject<PreferencesManager>()
    return ArtistSection.entries
        .filter { section ->
            val flow = remember(section) { prefs.getFloat(section.key, 1f) }
            flow.collectWarm("artist_page_section_" + section.name, 1f).value >= 0.5f
        }.toSet()
}

/** Card in the Main screen UI menu. Only opens the settings while the new main screen is on. */
@Composable
internal fun ArtistPageEntryCard(enabled: Boolean) {
    val backStack = LocalBackStack.current
    AboutSectionCard(title = stringResource(R.string.artist_page_section)) {
        AboutRow(
            title = stringResource(R.string.artist_page_settings_title),
            subtitle = stringResource(if (enabled) R.string.artist_page_entry_desc else R.string.library_entry_locked),
            icon = Icons.Default.Person,
            modifier = if (enabled) Modifier else Modifier.alpha(0.5f),
            onClick = { if (enabled) backStack.add(ArtistPageViewRoute) },
        )
    }
}

@Composable
fun ArtistPageSettingsScreen() {
    val prefs = koinInject<PreferencesManager>()
    val scope = rememberCoroutineScope()
    val values = rememberArtistPageValues()
    val sections = rememberArtistSections()
    val showListened = rememberShowListeningTime()
    val outerDividers = rememberArtistOuterDividers()
    val titleSpacing = rememberArtistTitleSpacing()
    val audioIconSize = rememberAudioIconSize()
    val dolbyWeight = rememberDolbyWeight()
    val logoOffset = rememberLogoOffset()
    val logoPosition = rememberLogoPosition()
    val logoOnly = rememberLogoOnly()
    AboutScaffold(title = stringResource(R.string.artist_page_settings_title)) {
        item(key = "intro") {
            AboutSectionCard(
                title = stringResource(R.string.artist_page_intro_title),
                subtitle = stringResource(R.string.artist_page_intro_hint),
            ) {
                TextButton(
                    modifier = Modifier.padding(horizontal = 8.dp),
                    onClick = {
                        scope.launch {
                            ArtistOpts.forEach { prefs.setFloat(it.artistKey, it.artistDefault) }
                            ArtistSection.entries.forEach { prefs.setFloat(it.key, 1f) }
                            prefs.setFloat(ListeningTimeKey, 0f)
                            prefs.setFloat(OuterDividersKey, 0f)
                            prefs.setFloat(TitleSpacingKey, TITLE_SPACING)
                            prefs.setFloat(AudioIconSizeKey, 100f)
                            prefs.setFloat(DolbyWeightKey, 0f)
                            prefs.setFloat(LogoOffsetKey, 0f)
                            prefs.setFloat(LogoLeftKey, 0f)
                            prefs.setFloat(LogoOnlyKey, 0f)
                            resetFeaturedLook(prefs, ARTIST_ROWS)
                        }
                    },
                ) {
                    Text(stringResource(R.string.artist_page_reset))
                }
            }
        }
        item(key = "sections") {
            AboutSectionCard(title = stringResource(R.string.artist_page_sections)) {
                Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                    ArtistSection.entries.forEach { section ->
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(stringResource(section.title))
                            Switch(
                                checked = section in sections,
                                onCheckedChange = { on -> scope.launch { prefs.setFloat(section.key, if (on) 1f else 0f) } },
                            )
                        }
                    }
                }
            }
        }
        item(key = "song_glasmio") { SongEdgeSettings() }
        item(key = "song_list") {
            AboutSectionCard(title = stringResource(R.string.artist_page_song_list)) {
                Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                    SongListSwitch(R.string.artist_page_show_listening_time, showListened) { on ->
                        scope.launch { prefs.setFloat(ListeningTimeKey, if (on) 1f else 0f) }
                    }
                    SongListSwitch(R.string.artist_page_outer_dividers, outerDividers) { on ->
                        scope.launch { prefs.setFloat(OuterDividersKey, if (on) 1f else 0f) }
                    }
                    SongListSwitch(R.string.audio_logo_only, logoOnly) { on ->
                        scope.launch { prefs.setFloat(LogoOnlyKey, if (on) 1f else 0f) }
                    }
                    SteppedSlider(
                        saved = audioIconSize,
                        range = 50f..200f,
                        step = 5f,
                        label = { stringResource(R.string.artist_page_audio_icon_size, it.roundToInt()) },
                        onSave = { value -> scope.launch { prefs.setFloat(AudioIconSizeKey, value) } },
                    )
                    // The far left means "same as text", then 100 to 900.
                    SteppedSlider(
                        saved = dolbyWeight,
                        range = 0f..900f,
                        step = 100f,
                        label = {
                            if (it <= 0f) {
                                stringResource(R.string.artist_page_dolby_weight_same)
                            } else {
                                stringResource(R.string.artist_page_dolby_weight, it.roundToInt())
                            }
                        },
                        onSave = { value -> scope.launch { prefs.setFloat(DolbyWeightKey, value) } },
                    )
                    SteppedSlider(
                        saved = logoOffset,
                        range = -6f..6f,
                        step = 0.1f,
                        label = { stringResource(R.string.artist_page_logo_offset, it) },
                        onSave = { value -> scope.launch { prefs.setFloat(LogoOffsetKey, value) } },
                    )
                    Text(stringResource(R.string.artist_page_logo_position))
                    LogoPositionChips(logoPosition) { position -> scope.launch { prefs.setFloat(LogoLeftKey, position.toFloat()) } }
                    FeaturedSettings(ARTIST_ROWS)
                }
            }
        }
        AlbumPageGroup.entries.forEach { group ->
            val opts = ArtistOpts.filter { it.group == group }
            if (opts.isEmpty()) return@forEach
            item(key = group.name) {
                val title =
                    when (group) {
                        AlbumPageGroup.Title -> R.string.artist_page_group_title
                        AlbumPageGroup.MoreFrom -> R.string.artist_page_group_section_titles
                        else -> group.title
                    }
                AboutSectionCard(title = stringResource(title)) {
                    Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                        opts.forEach { opt ->
                            key(opt) {
                                AlbumPageOptRow(
                                    opt = opt,
                                    saved = values.getValue(opt),
                                    onSave = { value -> scope.launch { prefs.setFloat(opt.artistKey, value) } },
                                    label = opt.artistLabel,
                                )
                            }
                        }
                        if (group == AlbumPageGroup.MoreFrom) {
                            TitleSpacingSlider(titleSpacing.value) { value ->
                                scope.launch { prefs.setFloat(TitleSpacingKey, value) }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun SongListSwitch(
    @StringRes label: Int,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(stringResource(label), modifier = Modifier.weight(1f).padding(end = 12.dp))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
internal fun TitleSpacingSlider(
    saved: Float,
    onSave: (Float) -> Unit,
) {
    var value by remember(saved) { mutableFloatStateOf(saved) }
    Column(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Text(stringResource(R.string.artist_page_title_spacing, value.roundToInt()))
        Slider(
            value = value,
            onValueChange = { value = it.roundToInt().toFloat() },
            onValueChangeFinished = { onSave(value) },
            valueRange = 0f..TITLE_SPACING_MAX,
        )
    }
}

@Composable
internal fun SteppedSlider(
    saved: Float,
    range: ClosedFloatingPointRange<Float>,
    step: Float,
    label: @Composable (Float) -> String,
    onSave: (Float) -> Unit,
) {
    var value by remember(saved) { mutableFloatStateOf(saved) }
    Column(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Text(label(value))
        Slider(
            value = value,
            onValueChange = { value = (it / step).roundToInt() * step },
            onValueChangeFinished = { onSave(value) },
            valueRange = range,
        )
    }
}
