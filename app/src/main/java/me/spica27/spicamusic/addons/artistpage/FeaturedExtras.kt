package me.spica27.spicamusic.addons.artistpage

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.launch
import me.spica27.spicamusic.R
import me.spica27.spicamusic.addons.core.collectWarm
import me.spica27.spicamusic.addons.fonts.textColor
import me.spica27.spicamusic.addons.fonts.textShadow
import me.spica27.spicamusic.addons.library.SongsStyle
import me.spica27.spicamusic.common.entity.Song
import me.spica27.spicamusic.core.preferences.PreferencesManager
import org.koin.compose.koinInject
import kotlin.math.roundToInt
import androidx.compose.ui.graphics.graphicsLayer

/* Settings shared by the artist and album song rows, saved apart for each page ([page] is the key prefix). */

internal const val ARTIST_ROWS = "artist_page"
internal const val ALBUM_ROWS = "album_page"

// Values of the logo position setting.
internal const val ROW_LOGO_RIGHT = 0
internal const val ROW_LOGO_LEFT = 1
internal const val ROW_LOGO_BEFORE_TITLE = 2

private fun dotKey(page: String) = stringPreferencesKey("${page}_title_dot")

private fun matchTitleKey(page: String) = stringPreferencesKey("${page}_featured_match_title")

private fun spacesKey(page: String) = stringPreferencesKey("${page}_title_spaces")

// Up (negative) or down (positive) of one item: title, artist, time or tag.
private fun offsetKey(
    page: String,
    item: String,
) = stringPreferencesKey("${page}_${item}_offset")

@Composable
private fun rememberOffset(
    page: String,
    item: String,
): Float {
    val prefs = koinInject<PreferencesManager>()
    val flow = remember(page, item) { prefs.getFloat(offsetKey(page, item), 0f) }
    return flow.collectWarm(offsetKey(page, item).name, 0f).value
}

/** What goes between the title and the featured artists. */
@Immutable
internal data class FeaturedLook(
    val dot: Boolean,
    val spaces: Int,
    val titleShift: Float,
    val featuredShift: Float,
    val timeShift: Float,
    val tagShift: Float,
    // The featured artists look exactly like the title: font, size and color.
    val matchTitle: Boolean,
)

@Composable
internal fun rememberFeaturedLook(page: String): FeaturedLook {
    val prefs = koinInject<PreferencesManager>()
    val dotFlow = remember(page) { prefs.getFloat(dotKey(page), 1f) }
    val spacesFlow = remember(page) { prefs.getFloat(spacesKey(page), 1f) }
    val dot = dotFlow.collectWarm(dotKey(page).name, 1f).value >= 0.5f
    val spaces = spacesFlow.collectWarm(spacesKey(page).name, 1f).value.roundToInt()
    val matchFlow = remember(page) { prefs.getFloat(matchTitleKey(page), 1f) }
    val matchTitle = matchFlow.collectWarm(matchTitleKey(page).name, 1f).value >= 0.5f
    return FeaturedLook(
        dot,
        spaces,
        rememberOffset(page, "title"),
        rememberOffset(page, "artist"),
        rememberOffset(page, "time"),
        rememberOffset(page, "tag"),
        matchTitle,
    )
}

internal suspend fun resetFeaturedLook(
    prefs: PreferencesManager,
    page: String,
) {
    prefs.setFloat(dotKey(page), 1f)
    prefs.setFloat(spacesKey(page), 1f)
    prefs.setFloat(matchTitleKey(page), 1f)
    listOf("title", "artist", "time", "tag").forEach { prefs.setFloat(offsetKey(page, it), 0f) }
}

/** The dot switch and the spaces slider. */
@Composable
internal fun FeaturedSettings(page: String) {
    val prefs = koinInject<PreferencesManager>()
    val scope = rememberCoroutineScope()
    val look = rememberFeaturedLook(page)
    SongListSwitch(R.string.featured_match_title, look.matchTitle) { on ->
        scope.launch { prefs.setFloat(matchTitleKey(page), if (on) 1f else 0f) }
    }
    SongListSwitch(R.string.featured_dot, look.dot) { on ->
        scope.launch { prefs.setFloat(dotKey(page), if (on) 1f else 0f) }
    }
    SteppedSlider(
        saved = look.spaces.toFloat(),
        range = 1f..3f,
        step = 1f,
        label = { stringResource(R.string.featured_spaces, it.roundToInt()) },
        onSave = { value -> scope.launch { prefs.setFloat(spacesKey(page), value) } },
    )
    listOf(
        Triple("title", R.string.songs_listening_title_offset, look.titleShift),
        Triple("artist", R.string.songs_listening_artist_offset, look.featuredShift),
        Triple("time", R.string.songs_listening_time_offset, look.timeShift),
        Triple("tag", R.string.songs_listening_tag_offset, look.tagShift),
    ).forEach { (item, name, value) ->
        SteppedSlider(
            saved = value,
            range = -6f..6f,
            step = 0.1f,
            label = { stringResource(name, it) },
            onSave = { saved -> scope.launch { prefs.setFloat(offsetKey(page, item), saved) } },
        )
    }
}

@Composable
internal fun LogoPositionChips(
    position: Int,
    onSelect: (Int) -> Unit,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(
            ROW_LOGO_RIGHT to R.string.artist_page_logo_right,
            ROW_LOGO_LEFT to R.string.artist_page_logo_left,
            ROW_LOGO_BEFORE_TITLE to R.string.songs_listening_logo_before_title,
        ).forEach { (value, name) ->
            FilterChip(
                selected = position == value,
                onClick = { onSelect(value) },
                label = { Text(stringResource(name)) },
            )
        }
    }
}

/** The first row, with the tag's logo left of the title when [look] is not null and the song has a tag. */
@Composable
internal fun TitleWithLogo(
    song: Song,
    style: SongsStyle,
    titleColor: Color,
    spaces: Int,
    look: AudioLineLook?,
    title: @Composable () -> Unit,
) {
    val tag = remember(song) { audioTagOf(song) }
    if (look == null || tag == null) {
        title()
        return
    }
    val titleStyle = style.titleStyle(MaterialTheme.typography.bodyLarge).copy(shadow = style.titleFont.textShadow())
    Row(verticalAlignment = Alignment.CenterVertically) {
        Row(
            modifier = Modifier.graphicsLayer { translationY = look.tagShift.dp.toPx() },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ArtistAudioTag(
                tag = tag,
                textStyle = titleStyle,
                font = style.titleFont,
                color = style.titleFont.textColor(null, titleColor, titleColor, MaterialTheme.colorScheme.primary),
                look = look.copy(logoOnly = true),
            )
        }
        Text(text = " ".repeat(spaces), style = titleStyle, maxLines = 1)
        Box(Modifier.weight(1f)) { title() }
    }
}
