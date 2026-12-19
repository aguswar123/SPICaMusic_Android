package me.spica27.spicamusic.addons.artistsep

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import me.spica27.spicamusic.R
import me.spica27.spicamusic.addons.core.rememberAddonManager
import me.spica27.spicamusic.feature.library.domain.MusicScanUseCases
import me.spica27.spicamusic.storage.api.ArtistSeparatorConfig
import me.spica27.spicamusic.storage.api.ArtistSeparatorPreferences
import me.spica27.spicamusic.storage.impl.db.AppDatabase
import me.spica27.spicamusic.storage.impl.index.ArtistSplitter
import me.spica27.spicamusic.storage.impl.index.TagJson
import me.spica27.spicamusic.ui.about.AboutRow
import me.spica27.spicamusic.ui.about.AboutScaffold
import me.spica27.spicamusic.ui.about.AboutSectionCard
import me.spica27.spicamusic.ui.navigation.ArtistSeparatorRoute
import me.spica27.spicamusic.ui.navigation.LocalBackStack
import org.koin.compose.koinInject

/** Row shown in the Add-ons list. Opens the Artist Separator screen. */
@Composable
fun ArtistSeparatorEntryRow() {
    val manager = rememberAddonManager()
    val backStack = LocalBackStack.current
    val on by manager.addonSwitch(ArtistSeparatorAddon).collectAsStateWithLifecycle(initialValue = false)
    AboutRow(
        title = stringResource(R.string.artsep_title),
        subtitle = stringResource(if (on) R.string.artsep_entry_on else R.string.artsep_entry_off),
        icon = Icons.Default.Person,
        onClick = { backStack.add(ArtistSeparatorRoute) },
    )
}

private data class TagName(
    val name: String,
    val songs: Int,
)

private data class Candidate(
    val name: String,
    val songs: Int,
    val parts: List<String>,
    val suspicious: Boolean,
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ArtistSeparatorScreen() {
    val prefs = koinInject<ArtistSeparatorPreferences>()
    val db = koinInject<AppDatabase>()
    val scan = koinInject<MusicScanUseCases>()
    val manager = rememberAddonManager()
    val scope = rememberCoroutineScope()

    val config by prefs.config.collectAsStateWithLifecycle(initialValue = ArtistSeparatorConfig())
    val own by manager.addonSwitch(ArtistSeparatorAddon).collectAsStateWithLifecycle(initialValue = false)
    val master by manager.masterEnabled.collectAsStateWithLifecycle(initialValue = false)
    var tags by remember { mutableStateOf<List<TagName>?>(null) }
    var showKept by remember { mutableStateOf(false) }

    // Artists are rebuilt from the saved tags (no file rescan) a moment after any change here.
    LaunchedEffect(prefs) {
        prefs.config.drop(1).collectLatest {
            delay(300)
            withContext(NonCancellable) { runCatching { scan.ensureLibraryUpToDate() } }
        }
    }

    // Raw artist tags that hold exactly one value; these are the names that can be split.
    LaunchedEffect(db) {
        tags =
            withContext(Dispatchers.IO) {
                db
                    .libraryDao()
                    .artistTagCounts()
                    .mapNotNull { row ->
                        TagJson
                            .decode(row.artistTags)
                            .singleOrNull()
                            ?.trim()
                            ?.takeIf { it.isNotEmpty() }
                            ?.let { it to row.songs }
                    }.groupBy({ it.first }, { it.second })
                    .map { (name, counts) -> TagName(name, counts.sum()) }
            }
    }

    val candidates =
        remember(tags, config.separators) {
            tags
                .orEmpty()
                .mapNotNull { row ->
                    val parts = ArtistSplitter.splitWith(row.name, config.separators)
                    if (parts.size > 1) Candidate(row.name, row.songs, parts, ArtistNameHints.looksLikeOneName(row.name)) else null
                }.sortedWith(
                    compareByDescending<Candidate> { it.suspicious }
                        .thenByDescending { it.songs }
                        .thenBy { it.name.lowercase() },
                )
        }
    val kept = candidates.filter { config.isKept(it.name) }
    val toSplit = candidates.filterNot { config.isKept(it.name) }
    val shown = if (showKept) kept else toSplit

    fun changeKeep(
        names: List<String>,
        keep: Boolean,
    ) {
        scope.launch {
            val keys = names.map(ArtistSeparatorConfig::normalize).toSet()
            val now = prefs.current().keepWhole
            prefs.setKeepWhole(if (keep) now + keys else now - keys)
        }
    }

    AboutScaffold(title = stringResource(R.string.artsep_title)) {
        item(key = "switch") {
            AboutSectionCard(
                title = stringResource(R.string.artsep_title),
                subtitle = stringResource(R.string.artsep_desc),
            ) {
                AboutRow(
                    title = stringResource(R.string.artsep_enable),
                    subtitle = if (master) null else stringResource(R.string.artsep_master_off),
                    icon = Icons.Default.Person,
                    onClick = { scope.launch { manager.setEnabled(ArtistSeparatorAddon, !own) } },
                    trailingContent = {
                        Switch(
                            checked = own,
                            onCheckedChange = { scope.launch { manager.setEnabled(ArtistSeparatorAddon, it) } },
                        )
                    },
                )
            }
        }
        item(key = "separators") {
            AboutSectionCard(
                title = stringResource(R.string.artsep_sep_title),
                subtitle = stringResource(R.string.artsep_sep_hint),
            ) {
                FlowRow(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    separatorOptions().forEach { (id, label) ->
                        FilterChip(
                            selected = id in config.separators,
                            onClick = {
                                scope.launch {
                                    val now = prefs.current().separators
                                    prefs.setSeparators(if (id in now) now - id else now + id)
                                }
                            },
                            label = { Text(label) },
                        )
                    }
                }
            }
        }
        item(key = "review") {
            AboutSectionCard(
                title = stringResource(R.string.artsep_review_title),
                subtitle = stringResource(R.string.artsep_review_hint),
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = !showKept,
                            onClick = { showKept = false },
                            label = { Text(stringResource(R.string.artsep_tab_split, toSplit.size)) },
                        )
                        FilterChip(
                            selected = showKept,
                            onClick = { showKept = true },
                            label = { Text(stringResource(R.string.artsep_tab_kept, kept.size)) },
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { changeKeep(candidates.map { it.name }, keep = false) }) {
                            Text(stringResource(R.string.artsep_split_all))
                        }
                        OutlinedButton(onClick = { changeKeep(candidates.map { it.name }, keep = true) }) {
                            Text(stringResource(R.string.artsep_keep_all))
                        }
                    }
                }
            }
        }
        if (shown.isEmpty()) {
            item(key = "empty") {
                Text(
                    text =
                        stringResource(
                            when {
                                tags == null -> R.string.artsep_loading
                                showKept -> R.string.artsep_empty_kept
                                else -> R.string.artsep_empty_split
                            },
                        ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 8.dp),
                )
            }
        } else {
            items(shown, key = { "name_${it.name}" }) { item ->
                CandidateRow(item = item, kept = showKept, onKeptChange = { changeKeep(listOf(item.name), keep = it) })
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
            }
        }
        item(key = "note") {
            Text(
                text = stringResource(R.string.artsep_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 8.dp),
            )
        }
    }
}

@Composable
private fun separatorOptions(): List<Pair<String, String>> =
    listOf(
        ArtistSeparatorConfig.Ids.COMMA to stringResource(R.string.artsep_sep_comma),
        ArtistSeparatorConfig.Ids.SLASH to stringResource(R.string.artsep_sep_slash),
        ArtistSeparatorConfig.Ids.SEMICOLON to stringResource(R.string.artsep_sep_semicolon),
        ArtistSeparatorConfig.Ids.AMPERSAND to stringResource(R.string.artsep_sep_amp),
        ArtistSeparatorConfig.Ids.X to stringResource(R.string.artsep_sep_x),
        ArtistSeparatorConfig.Ids.FEAT to stringResource(R.string.artsep_sep_feat),
    )

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CandidateRow(
    item: Candidate,
    kept: Boolean,
    onKeptChange: (Boolean) -> Unit,
) {
    val songs = LocalContext.current.resources.getQuantityString(R.plurals.artsep_songs, item.songs, item.songs)
    Column(
        modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp, horizontal = 4.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                Text(item.name, style = MaterialTheme.typography.titleSmall)
                Text(
                    songs,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Switch(
                checked = !kept,
                onCheckedChange = { split -> onKeptChange(!split) },
            )
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            val pills = if (kept) listOf(item.name) else item.parts
            pills.forEach { part ->
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color =
                        if (kept) MaterialTheme.colorScheme.surfaceContainerHigh else MaterialTheme.colorScheme.secondaryContainer,
                ) {
                    Text(
                        part,
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                    )
                }
            }
        }
        if (item.suspicious && !kept) {
            Text(
                stringResource(R.string.artsep_warn),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }
    }
}
