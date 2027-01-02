package me.spica27.spicamusic.addons.amlldb

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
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

/** The "AMLL TTML DB" part of the lyrics source dialog: one row per matching version. */
internal fun LazyListScope.amllDbSection(
    state: AmllDbState,
    selectedRawText: String?,
    onSelect: (LyricSource) -> Unit,
) {
    if (!state.enabled) return
    item(key = "amll_db_header") {
        SectionHeader(
            if (state.sources.isEmpty()) {
                stringResource(R.string.amll_db_section)
            } else {
                stringResource(R.string.amll_db_section_count, state.sources.size)
            },
        )
    }
    items(state.sources, key = { it.stableKey }) { source ->
        SourceRow(
            icon = Icons.Rounded.Language,
            title = source.title,
            subtitle = source.subtitle,
            selected = selectedRawText == source.rawLyrics,
            onClick = { onSelect(source) },
        )
    }
    if (state.loading) {
        item(key = "amll_db_loading") {
            Box(Modifier.fillMaxWidth().padding(vertical = 12.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(Modifier.size(28.dp))
            }
        }
    } else if (state.failed) {
        item(key = "amll_db_failed") { EmptyHint(stringResource(R.string.amll_db_failed)) }
    } else if (state.sources.isEmpty()) {
        item(key = "amll_db_empty") { EmptyHint(stringResource(R.string.amll_db_empty)) }
    }
}
