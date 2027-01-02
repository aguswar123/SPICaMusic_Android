// SPDX-License-Identifier: AGPL-3.0-or-later
package me.spica27.spicamusic.addons.player

import me.spica27.spicamusic.addons.colorfulx.LocalPlayerInk
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import me.spica27.spicamusic.R
import me.spica27.spicamusic.core.preferences.PreferencesManager
import me.spica27.spicamusic.storage.api.ISongRepository
import me.spica27.spicamusic.ui.navigation.LocalBackStack
import me.spica27.spicamusic.ui.navigation.LyricsSourceRoute
import me.spica27.spicamusic.ui.navigation.PlaylistPickerRoute
import me.spica27.spicamusic.ui.player.LocalPlayerViewModel
import me.spica27.spicamusic.ui.player.LyricsViewModel
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinActivityViewModel
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned

/** The menu button, its fan of choices and the settings sheet they open. */
@Composable
internal fun CodaMoreButton(
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    iconSize: Dp = 24.dp,
    fab: CodaFab? = null,
) {
    var open by remember { mutableStateOf(false) }
    var settings by remember { mutableStateOf(false) }
    val player = LocalPlayerViewModel.current
    val item by player.currentMediaItem.collectAsStateWithLifecycle()
    val backStack = LocalBackStack.current
    val songs = koinInject<ISongRepository>()
    val prefs = koinInject<PreferencesManager>()
    val scope = rememberCoroutineScope()
    val lyrics: LyricsViewModel = koinActivityViewModel()
    val state by lyrics.uiState.collectAsStateWithLifecycle()
    val opacity = rememberCoda(CodaCircle) / 100f
    val translated = !rememberCodaFlag(CodaNoTranslationKey)
    val romanized = !rememberCodaFlag(CodaNoRomanKey)
    val shown by animateFloatAsState(if (open) 1f else 0f, spring(0.75f, 420f), label = "codaMenu")
    if (settings) CodaSettingsSheet { settings = false }
    val description = stringResource(R.string.coda_more)
    val items = state.displayed?.items.orEmpty()
    val playlistText = stringResource(R.string.coda_add_to_playlist)
    val sourceText = stringResource(R.string.coda_lyrics_source)
    val settingsText = stringResource(R.string.coda_menu_settings)
    val translationText = stringResource(R.string.coda_translation)
    val transliterationText = stringResource(R.string.coda_transliteration)
    val entries =
        buildList<CodaEntry> {
            add(
                CodaEntry(Icons.AutoMirrored.Rounded.PlaylistAdd, playlistText) {
                    val id = item?.mediaId?.toLongOrNull()
                    if (id != null) {
                        scope.launch {
                            songs.getSongByMediaStoreId(id)?.let { backStack.add(PlaylistPickerRoute(song = it)) }
                        }
                    }
                },
            )
            add(
                CodaEntry(Icons.Rounded.Lyrics, sourceText) {
                    lyrics.openPanel()
                    backStack.add(LyricsSourceRoute)
                },
            )
            add(CodaEntry(Icons.Rounded.Settings, settingsText) { settings = true })
            // Only for a song that has the text; ticked while it is shown.
            if (items.any { it.hasTranslation() }) {
                add(
                    CodaEntry(null, translationText, translated) {
                        scope.launch { prefs.setInt(CodaNoTranslationKey, if (translated) 1 else 0) }
                    },
                )
            }
            if (items.any { it.hasRomanization() }) {
                add(
                    CodaEntry(null, transliterationText, romanized) {
                        scope.launch { prefs.setInt(CodaNoRomanKey, if (romanized) 1 else 0) }
                    },
                )
            }
        }
    val glass = fab?.glass
    if (glass != null) SideEffect { fab?.entries = entries }
    val taken = glass != null && fab?.showing == true
    Box(
        modifier
            .size(size)
            .onGloballyPositioned { if (glass != null) fab?.anchor = it.boundsInRoot() }
            .then(
                when {
                    taken -> Modifier
                    glass != null -> Modifier.codaGlass(glass, CircleShape)
                    else -> Modifier.clip(CircleShape).background(LocalPlayerInk.current.copy(alpha = opacity))
                },
            ).clip(CircleShape)
            .clickable(onClickLabel = description) { if (glass != null) fab?.open = true else open = true }
            // The glass menu draws the button while it is out.
            .graphicsLayer { alpha = if (taken) 0f else 1f },
        contentAlignment = Alignment.Center,
    ) {
        me.spica27.spicamusic.addons.icons.Icon(Icons.Filled.MoreHoriz, description, Modifier.size(iconSize), LocalPlayerInk.current)
        if (open || shown > 0.01f) {
            val gap = with(LocalDensity.current) { 10.dp.roundToPx() }
            var above by remember { mutableStateOf(true) }
            val place =
                remember(gap) {
                    object : PopupPositionProvider {
                        override fun calculatePosition(
                            anchorBounds: IntRect,
                            windowSize: IntSize,
                            layoutDirection: LayoutDirection,
                            popupContentSize: IntSize,
                        ): IntOffset {
                            above = anchorBounds.top > windowSize.height / 2
                            val top = if (above) anchorBounds.top - gap - popupContentSize.height else anchorBounds.bottom + gap
                            return IntOffset((anchorBounds.right - popupContentSize.width).coerceAtLeast(0), top)
                        }
                    }
                }
            Popup(place, onDismissRequest = { open = false }, properties = PopupProperties(focusable = true)) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp), horizontalAlignment = Alignment.End) {
                    entries.forEachIndexed { i, entry ->
                        // The one nearest the button comes first.
                        val order = if (above) entries.lastIndex - i else i
                        CodaPill(entry, (shown * 1.4f - order * 0.08f).coerceIn(0f, 1f), above) {
                            open = false
                            entry.action()
                        }
                    }
                }
            }
        }
    }
}

internal class CodaEntry(
    val icon: ImageVector?,
    val text: String,
    val checked: Boolean = false,
    val action: () -> Unit,
)

/** A flat pill: no glass and no blur. */
@Composable
private fun CodaPill(
    entry: CodaEntry,
    amount: Float,
    above: Boolean,
    onClick: () -> Unit,
) {
    Row(
        Modifier
            .graphicsLayer {
                alpha = amount
                scaleX = 0.6f + 0.4f * amount
                scaleY = 0.6f + 0.4f * amount
                transformOrigin = TransformOrigin(1f, if (above) 1f else 0f)
            }.height(48.dp)
            .clip(CircleShape)
            .background(Color(0xF22C2C30))
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        val icon = entry.icon ?: Icons.Rounded.Check.takeIf { entry.checked }
        if (icon != null) Icon(icon, null, Modifier.size(20.dp), Color.White) else Box(Modifier.size(20.dp))
        Text(entry.text, color = Color.White, fontSize = 15.sp)
    }
}
