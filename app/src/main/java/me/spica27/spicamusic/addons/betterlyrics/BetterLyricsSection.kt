package me.spica27.spicamusic.addons.betterlyrics

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import me.spica27.spicamusic.R
import me.spica27.spicamusic.common.entity.LyricSource
import me.spica27.spicamusic.ui.widget.EmptyHint
import me.spica27.spicamusic.ui.widget.SectionHeader
import me.spica27.spicamusic.ui.widget.SourceRow

/** A one-result part of the lyrics source dialog (Better Lyrics, LyricsPlus). */
internal fun LazyListScope.betterLyricsSection(
    state: BetterLyricsState,
    selectedRawText: String?,
    onSelect: (LyricSource) -> Unit,
    @StringRes titleRes: Int = R.string.better_lyrics_title,
    @StringRes emptyRes: Int = R.string.better_lyrics_empty,
    @StringRes failedRes: Int = R.string.better_lyrics_failed,
) {
    if (!state.enabled) return
    item(key = "header_$titleRes") { SectionHeader(stringResource(titleRes)) }
    item(key = "body_$titleRes") {
        val source = state.source
        when {
            source != null ->
                SourceRow(
                    icon = Icons.Rounded.Language,
                    title = source.title,
                    subtitle = source.subtitle,
                    selected = selectedRawText == source.rawLyrics,
                    onClick = { onSelect(source) },
                )
            state.loading ->
                Box(Modifier.fillMaxWidth().padding(vertical = 12.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(Modifier.size(28.dp))
                }
            state.failed -> EmptyHint(stringResource(failedRes))
            else -> EmptyHint(stringResource(emptyRes))
        }
    }
}
