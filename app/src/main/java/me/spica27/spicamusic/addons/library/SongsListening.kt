package me.spica27.spicamusic.addons.library

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import me.spica27.spicamusic.R
import me.spica27.spicamusic.addons.artistpage.ArtistAudioTag
import me.spica27.spicamusic.addons.artistpage.ArtistPageIndex
import me.spica27.spicamusic.addons.artistpage.AudioLineLook
import me.spica27.spicamusic.addons.artistpage.SongListSwitch
import me.spica27.spicamusic.addons.artistpage.SteppedSlider
import me.spica27.spicamusic.addons.artistpage.audioTagOf
import me.spica27.spicamusic.addons.core.collectWarm
import me.spica27.spicamusic.addons.fonts.RoleStyle
import me.spica27.spicamusic.addons.fonts.textColor
import me.spica27.spicamusic.addons.fonts.textShadow
import me.spica27.spicamusic.common.entity.Song
import me.spica27.spicamusic.core.preferences.PreferencesManager
import me.spica27.spicamusic.feature.library.domain.PlayHistoryUseCases
import me.spica27.spicamusic.ui.about.AboutSectionCard
import org.koin.compose.koinInject
import androidx.compose.ui.graphics.graphicsLayer

/* The second row of the Songs list: listening time and quality tag, saved apart from the artist and album pages. */

// Values of the logo position setting.
private const val LOGO_RIGHT = 0
private const val LOGO_LEFT = 1
private const val LOGO_BEFORE_TITLE = 2

private val ShowKey = stringPreferencesKey("songs_list_listening_time")
private val IconSizeKey = stringPreferencesKey("songs_list_audio_icon_size")
private val DolbyWeightKey = stringPreferencesKey("songs_list_dolby_weight")
private val LogoOffsetKey = stringPreferencesKey("songs_list_logo_offset")
private val LogoLeftKey = stringPreferencesKey("songs_list_logo_left")
private val LogoOnlyKey = stringPreferencesKey("songs_list_logo_only")
private val SwapFontsKey = stringPreferencesKey("songs_list_swap_fonts")
private val AtmosWeightKey = stringPreferencesKey("songs_list_atmos_weight")
private val TitleSpacesKey = stringPreferencesKey("songs_list_title_spaces")
private val TagSpacesKey = stringPreferencesKey("songs_list_tag_spaces")
private val TitleShiftKey = stringPreferencesKey("songs_list_title_offset")
private val ArtistShiftKey = stringPreferencesKey("songs_list_artist_offset")
private val TimeShiftKey = stringPreferencesKey("songs_list_time_offset")
private val TagShiftKey = stringPreferencesKey("songs_list_tag_offset")
private val TitleDotKey = stringPreferencesKey("songs_list_title_dot")

@Composable
private fun warm(
    key: Preferences.Key<String>,
    default: Float,
): Float {
    val prefs = koinInject<PreferencesManager>()
    val flow = remember(key) { prefs.getFloat(key, default) }
    return flow.collectWarm(key.name, default).value
}

@Composable
private fun rememberShow() = warm(ShowKey, 0f) >= 0.5f

@Composable
private fun rememberLook() =
    AudioLineLook(
        iconSize = warm(IconSizeKey, 100f),
        dolbyWeight = warm(DolbyWeightKey, 0f),
        logoOffset = warm(LogoOffsetKey, 0f),
        logoLeft = warm(LogoLeftKey, 0f).roundToInt() == LOGO_LEFT,
        logoOnly = warm(LogoOnlyKey, 0f) >= 0.5f,
        atmosWeight = warm(AtmosWeightKey, 0f),
    )

/** What the second row needs: time listened per song and how the tag looks. */
@Immutable
internal data class SongsListening(
    val times: Map<Long, Long>,
    val look: AudioLineLook,
    /** Left takes the artist's text style and right the title's, instead of the other way round. */
    val swapFonts: Boolean,
    /** Spaces between title and artist. */
    val titleSpaces: Int,
    /** Spaces between listening time and tag. */
    val tagSpaces: Int,
    /** A dot in the middle of the spaces between title and artist. */
    val titleDot: Boolean,
    /** The logo alone goes left of the title instead of on the second row. */
    val logoAtTitle: Boolean,
    /** False when the listening time is off and only the logo before the title is wanted. */
    val showTime: Boolean,
    /** Up (negative) or down (positive), in dp. */
    val timeShift: Float,
    val tagShift: Float,
)

/** Up/down of the title and the artist, used with and without the second row. */
@Composable
internal fun rememberSongsTitleShift(): Float = warm(TitleShiftKey, 0f)

@Composable
internal fun rememberSongsArtistShift(): Float = warm(ArtistShiftKey, 0f)

/**
 * null while the switch is off, or until the times are loaded. The times are read again when
 * [playing] changes, so a song that just ended gets its new time.
 */
@Composable
internal fun rememberSongsListening(playing: Any? = null): SongsListening? {
    val showTime = rememberShow()
    val logoAtTitle = warm(LogoLeftKey, 0f).roundToInt() == LOGO_BEFORE_TITLE
    // The logo before the title works without the listening time.
    if (!showTime && !logoAtTitle) return null
    var times: Map<Long, Long>? = emptyMap()
    if (showTime) {
        val history = koinInject<PlayHistoryUseCases>()
        val loadedTimes by produceState(ArtistPageIndex.listened, history, playing) {
            // Read again shortly after: the play that just ended may be saved a moment after the song changes.
            repeat(2) { round ->
                if (round > 0) delay(2_000)
                val loaded = history.getTopSongsByDuration(Int.MAX_VALUE).associate { it.songId to it.totalDuration }
                ArtistPageIndex.listened = loaded
                value = loaded
            }
        }
        times = loadedTimes
    }
    val look = rememberLook()
    val swapFonts = warm(SwapFontsKey, 0f) >= 0.5f
    val titleSpaces = warm(TitleSpacesKey, 1f).roundToInt()
    val tagSpaces = warm(TagSpacesKey, 1f).roundToInt()
    val titleDot = warm(TitleDotKey, 0f) >= 0.5f
    val timeShift = warm(TimeShiftKey, 0f)
    val tagShift = warm(TagShiftKey, 0f)
    return times?.let { SongsListening(it, look, swapFonts, titleSpaces, tagSpaces, titleDot, logoAtTitle, showTime, timeShift, tagShift) }
}

internal suspend fun resetSongsListening(prefs: PreferencesManager) {
    prefs.setFloat(ShowKey, 0f)
    prefs.setFloat(IconSizeKey, 100f)
    prefs.setFloat(DolbyWeightKey, 0f)
    prefs.setFloat(LogoOffsetKey, 0f)
    prefs.setFloat(LogoLeftKey, 0f)
    prefs.setFloat(LogoOnlyKey, 0f)
    prefs.setFloat(SwapFontsKey, 0f)
    prefs.setFloat(AtmosWeightKey, 0f)
    prefs.setFloat(TitleSpacesKey, 1f)
    prefs.setFloat(TagSpacesKey, 1f)
    prefs.setFloat(TitleShiftKey, 0f)
    prefs.setFloat(ArtistShiftKey, 0f)
    prefs.setFloat(TimeShiftKey, 0f)
    prefs.setFloat(TagShiftKey, 0f)
    prefs.setFloat(TitleDotKey, 0f)
}

/** The first row while the second row is on. */
@Composable
internal fun SongsTitleRow(
    style: SongsStyle,
    song: Song,
    titleColor: Color,
    row: SongsListening,
) {
    SongsTitleTag(style = style, song = song, titleColor = titleColor, row = row) {
        SongsOneLineText(style = style, song = song, titleColor = titleColor, spaces = row.titleSpaces, dot = row.titleDot)
    }
}

/** [title] with the logo on its left when that position is chosen and the song has a tag. */
@Composable
internal fun SongsTitleTag(
    style: SongsStyle?,
    song: Song,
    titleColor: Color,
    row: SongsListening?,
    title: @Composable () -> Unit,
) {
    val tag = remember(song) { audioTagOf(song) }
    if (style == null || row == null || !row.logoAtTitle || tag == null) {
        title()
        return
    }
    val titleStyle = style.titleStyle(MaterialTheme.typography.bodyLarge)
    Row(verticalAlignment = Alignment.CenterVertically) {
        Row(
            modifier = Modifier.graphicsLayer { translationY = row.tagShift.dp.toPx() },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ArtistAudioTag(
                tag = tag,
                textStyle = titleStyle,
                font = style.titleFont,
                color = style.titleFont.textColor(null, titleColor, titleColor, MaterialTheme.colorScheme.primary),
                look = row.look.copy(logoOnly = true),
            )
        }
        Text(text = " ".repeat(row.titleSpaces), style = titleStyle, maxLines = 1)
        Box(Modifier.weight(1f)) { title() }
    }
}

/** One side of the second row: a text style of the first row, with its font settings and color. */
private class SideText(
    val style: TextStyle,
    val font: RoleStyle?,
    val color: Color,
)

/**
 * "15 min listened [logo] Lossless" with one space between. As on the first row, the left item
 * takes the title's text style and the right item the artist's, whichever item is on that side.
 */
@Composable
internal fun SongsListeningLine(
    song: Song,
    listening: String,
    style: SongsStyle,
    titleColor: Color,
    row: SongsListening,
) {
    val colors = MaterialTheme.colorScheme
    val first =
        SideText(
            style = style.titleStyle(MaterialTheme.typography.bodyLarge).copy(shadow = style.titleFont.textShadow()),
            font = style.titleFont,
            color = style.titleFont.textColor(null, titleColor, titleColor, colors.primary),
        )
    val second =
        SideText(
            style = style.artistStyle(MaterialTheme.typography.bodySmall).copy(shadow = style.artistFont.textShadow()),
            font = style.artistFont,
            color =
                style.artistFont.textColor(
                    title = style.titleFont,
                    current = colors.onSurfaceVariant.copy(alpha = style.artistAlpha),
                    base = titleColor,
                    accent = colors.primary,
                ),
        )
    val left = if (row.swapFonts) second else first
    val right = if (row.swapFonts) first else second
    val tag = remember(song) { audioTagOf(song) }
    val look = row.look

    @Composable
    fun time(
        side: SideText,
        text: String,
        modifier: Modifier,
    ) {
        Text(
            text = text,
            style = side.style,
            color = side.color,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = modifier,
        )
    }
    val spaces = " ".repeat(row.tagSpaces)
    // Moves only the drawing, so the row height stays the same.
    val timeMove = Modifier.graphicsLayer { translationY = row.timeShift.dp.toPx() }

    @Composable
    fun logo(side: SideText) {
        Row(
            modifier = Modifier.graphicsLayer { translationY = row.tagShift.dp.toPx() },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (tag != null) ArtistAudioTag(tag = tag, textStyle = side.style, font = side.font, color = side.color, look = look)
        }
    }
    Row(modifier = style.artistModifier(), verticalAlignment = Alignment.CenterVertically) {
        when {
            tag == null || row.logoAtTitle -> time(left, listening, Modifier.weight(1f, fill = false).then(timeMove))
            look.logoLeft -> {
                logo(left)
                // A logo alone is not text: the time keeps the style it has on songs without a tag.
                time(if (look.logoOnly) left else right, spaces + listening, Modifier.weight(1f, fill = false).then(timeMove))
            }
            else -> {
                time(left, listening, Modifier.weight(1f, fill = false).then(timeMove))
                Text(text = spaces, style = right.style, maxLines = 1)
                logo(right)
            }
        }
    }
}

/** The settings card on Songs view settings. */
@Composable
internal fun SongsListeningSettings() {
    val prefs = koinInject<PreferencesManager>()
    val scope = rememberCoroutineScope()
    val show = rememberShow()
    val look = rememberLook()
    val swapFonts = warm(SwapFontsKey, 0f) >= 0.5f
    val titleSpaces = warm(TitleSpacesKey, 1f)
    val tagSpaces = warm(TagSpacesKey, 1f)
    val titleDot = warm(TitleDotKey, 0f) >= 0.5f
    val shifts =
        listOf(
            Triple(TitleShiftKey, R.string.songs_listening_title_offset, warm(TitleShiftKey, 0f)),
            Triple(ArtistShiftKey, R.string.songs_listening_artist_offset, warm(ArtistShiftKey, 0f)),
            Triple(TimeShiftKey, R.string.songs_listening_time_offset, warm(TimeShiftKey, 0f)),
            Triple(TagShiftKey, R.string.songs_listening_tag_offset, warm(TagShiftKey, 0f)),
        )
    val atmosWeight = look.atmosWeight
    val logoPosition = warm(LogoLeftKey, 0f).roundToInt()

    fun save(
        key: Preferences.Key<String>,
        value: Float,
    ) {
        scope.launch { prefs.setFloat(key, value) }
    }
    AboutSectionCard(title = stringResource(R.string.songs_listening_title)) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
            SongListSwitch(R.string.artist_page_show_listening_time, show) { save(ShowKey, if (it) 1f else 0f) }
            SongListSwitch(R.string.audio_logo_only, look.logoOnly) { save(LogoOnlyKey, if (it) 1f else 0f) }
            SongListSwitch(R.string.songs_listening_swap_fonts, swapFonts) { save(SwapFontsKey, if (it) 1f else 0f) }
            SteppedSlider(
                saved = look.iconSize,
                range = 50f..200f,
                step = 5f,
                label = { stringResource(R.string.artist_page_audio_icon_size, it.roundToInt()) },
                onSave = { save(IconSizeKey, it) },
            )
            SteppedSlider(
                saved = look.dolbyWeight,
                range = 0f..900f,
                step = 100f,
                label = {
                    if (it <= 0f) {
                        stringResource(R.string.artist_page_dolby_weight_same)
                    } else {
                        stringResource(R.string.artist_page_dolby_weight, it.roundToInt())
                    }
                },
                onSave = { save(DolbyWeightKey, it) },
            )
            SteppedSlider(
                saved = atmosWeight,
                range = 0f..900f,
                step = 100f,
                label = {
                    if (it <= 0f) {
                        stringResource(R.string.songs_listening_atmos_weight_same)
                    } else {
                        stringResource(R.string.songs_listening_atmos_weight, it.roundToInt())
                    }
                },
                onSave = { save(AtmosWeightKey, it) },
            )
            SongListSwitch(R.string.songs_listening_title_dot, titleDot) { save(TitleDotKey, if (it) 1f else 0f) }
            SteppedSlider(
                saved = titleSpaces,
                range = 1f..3f,
                step = 1f,
                label = { stringResource(R.string.songs_listening_title_spaces, it.roundToInt()) },
                onSave = { save(TitleSpacesKey, it) },
            )
            SteppedSlider(
                saved = tagSpaces,
                range = 1f..3f,
                step = 1f,
                label = { stringResource(R.string.songs_listening_tag_spaces, it.roundToInt()) },
                onSave = { save(TagSpacesKey, it) },
            )
            shifts.forEach { (key, name, value) ->
                SteppedSlider(
                    saved = value,
                    range = -6f..6f,
                    step = 0.1f,
                    label = { stringResource(name, it) },
                    onSave = { save(key, it) },
                )
            }
            SteppedSlider(
                saved = look.logoOffset,
                range = -6f..6f,
                step = 0.1f,
                label = { stringResource(R.string.artist_page_logo_offset, it) },
                onSave = { save(LogoOffsetKey, it) },
            )
            Text(stringResource(R.string.artist_page_logo_position))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(
                    LOGO_RIGHT to R.string.artist_page_logo_right,
                    LOGO_LEFT to R.string.artist_page_logo_left,
                    LOGO_BEFORE_TITLE to R.string.songs_listening_logo_before_title,
                ).forEach { (position, name) ->
                    FilterChip(
                        selected = logoPosition == position,
                        onClick = { save(LogoLeftKey, position.toFloat()) },
                        label = { Text(stringResource(name)) },
                    )
                }
            }
        }
    }
}
