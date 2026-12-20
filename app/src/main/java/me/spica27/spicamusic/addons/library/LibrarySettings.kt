package me.spica27.spicamusic.addons.library

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.datastore.preferences.core.stringPreferencesKey
import me.spica27.spicamusic.addons.core.collectWarm
import me.spica27.spicamusic.addons.debug.DebugLog
import me.spica27.spicamusic.R
import me.spica27.spicamusic.core.preferences.PreferencesManager
import org.koin.compose.koinInject

/** How a [SongsOpt] is shown in the settings: slider, on/off switch, or a choice (stored as 0, 1, ...). */
internal enum class SongsKind { Slider, Switch, Choice }

/** Settings cards of the Songs view. [Existing] keeps the original title. */
internal enum class SongsGroup(
    @StringRes val title: Int?,
) {
    Layout(R.string.songs_group_layout),
    Existing(null),
    Duration(R.string.songs_group_duration),
    OneRow(R.string.songs_group_one_row),
    Dots(R.string.songs_group_dots),
    Dividers(R.string.songs_group_dividers),
    ;

    /** A group is greyed out while the option it depends on is off. */
    fun enabled(v: Map<SongsOpt, Float>): Boolean =
        when (this) {
            Duration -> v.getValue(SongsOpt.ShowDuration) >= 0.5f
            OneRow -> v.getValue(SongsOpt.RowLayout) >= 0.5f
            Dividers -> v.getValue(SongsOpt.ShowDividers) >= 0.5f
            else -> true
        }
}

/**
 * Every value the Songs list of the Music tab can be tuned with. Defaults are the original look.
 * Stored as floats, key `songs_view_<id>`. Switches are 0/1, choices are 0, 1, ...
 */
internal enum class SongsOpt(
    id: String,
    @StringRes val label: Int,
    val min: Float,
    val max: Float,
    val default: Float,
    val step: Float,
    val unit: String,
    val group: SongsGroup = SongsGroup.Existing,
    val kind: SongsKind = SongsKind.Slider,
    val choices: List<Int> = emptyList(),
) {
    RowLayout(
        "row_layout", R.string.songs_opt_row_layout, 0f, 1f, 0f, 1f, "",
        SongsGroup.Layout, SongsKind.Choice, listOf(R.string.songs_choice_two_rows, R.string.songs_choice_one_row),
    ),
    ShowDuration("show_duration", R.string.songs_opt_show_duration, 0f, 1f, 0f, 1f, "", SongsGroup.Layout, SongsKind.Switch),
    ShowDividers("show_dividers", R.string.songs_opt_show_dividers, 0f, 1f, 0f, 1f, "", SongsGroup.Layout, SongsKind.Switch),
    DotsDirection(
        "dots_direction", R.string.songs_opt_dots_direction, 0f, 1f, 0f, 1f, "",
        SongsGroup.Layout, SongsKind.Choice, listOf(R.string.songs_choice_vertical, R.string.songs_choice_horizontal),
    ),

    AlbumSize("album_size", R.string.songs_opt_album_size, 36f, 80f, 48f, 1f, "dp"),
    Outline("outline", R.string.songs_opt_outline, 0f, 4f, 0f, 0.5f, "dp"),
    OutlineAlpha("outline_alpha", R.string.songs_opt_outline_alpha, 0f, 100f, 100f, 5f, "%"),
    Corner("corner", R.string.songs_opt_corner, 0f, 50f, 12f, 1f, "dp"),
    Padding("padding", R.string.songs_opt_padding, 0f, 24f, 16f, 1f, "dp"),
    TitleSize("title_size", R.string.songs_opt_title_size, 12f, 24f, 16f, 1f, "sp"),
    ArtistSize("artist_size", R.string.songs_opt_artist_size, 10f, 20f, 12f, 1f, "sp"),
    TextFromAlbum("text_from_album", R.string.songs_opt_text_from_album, -8f, 32f, 12f, 1f, "dp"),
    TextGap("text_gap", R.string.songs_opt_text_gap, -12f, 16f, 0f, 1f, "dp"),
    Spacing("spacing", R.string.songs_opt_spacing, 0f, 32f, 16f, 1f, "dp"),
    TextShiftY("text_shift_y", R.string.songs_opt_text_shift_y, -12f, 12f, 0f, 0.5f, "dp"),

    DurationWidth("duration_width", R.string.songs_opt_duration_width, 32f, 72f, 56f, 1f, "dp", SongsGroup.Duration),
    DurationSize("duration_size", R.string.songs_opt_duration_size, 9f, 16f, 12f, 1f, "sp", SongsGroup.Duration),
    DurationAlpha("duration_alpha", R.string.songs_opt_duration_alpha, 20f, 100f, 60f, 5f, "%", SongsGroup.Duration),
    DurationGap("duration_gap", R.string.songs_opt_duration_gap, 0f, 24f, 8f, 1f, "dp", SongsGroup.Duration),

    RowGap("row_gap", R.string.songs_opt_row_gap, 2f, 24f, 8f, 1f, "dp", SongsGroup.OneRow),
    ArtistAlpha("artist_alpha", R.string.songs_opt_artist_alpha, 30f, 100f, 70f, 5f, "%", SongsGroup.OneRow),

    DotSize("dot_size", R.string.songs_opt_dot_size, 1f, 8f, 4f, 0.5f, "dp", SongsGroup.Dots),
    DotSpace("dot_space", R.string.songs_opt_dot_space, 0f, 12f, 2f, 0.5f, "dp", SongsGroup.Dots),
    DotShift("dot_shift", R.string.songs_opt_dot_shift, -8f, 32f, 6f, 0.5f, "dp", SongsGroup.Dots),

    LineThickness("line_thickness", R.string.songs_opt_line_thickness, 0.5f, 3f, 0.5f, 0.5f, "dp", SongsGroup.Dividers),
    LineAlpha("line_alpha", R.string.songs_opt_line_alpha, 5f, 60f, 16f, 1f, "%", SongsGroup.Dividers),
    LineInset("line_inset", R.string.songs_opt_line_inset, 0f, 40f, 16f, 1f, "dp", SongsGroup.Dividers),
    ;

    val key = stringPreferencesKey("songs_view_$id")
}

/** Live values of all [SongsOpt]s. Updates the moment a slider is released. */
@Composable
internal fun rememberSongsValues(): Map<SongsOpt, Float> {
    val prefs = koinInject<PreferencesManager>()
    val values =
        SongsOpt.entries.associateWith { opt ->
            val flow = remember(opt) { prefs.getFloat(opt.key, opt.default) }
            flow.collectWarm("lib_" + opt.key.name, opt.default).value
        }
    DebugLog.state("songs_values", values.values.joinToString(","))
    return values
}
