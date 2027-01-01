// SPDX-License-Identifier: AGPL-3.0-or-later
package me.spica27.spicamusic.addons.player

import me.spica27.spicamusic.addons.colorfulx.LocalPlayerInk
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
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
import kotlin.math.PI
import kotlin.math.sin
import kotlinx.coroutines.launch
import me.spica27.spicamusic.R
import me.spica27.spicamusic.addons.materialglass.GlassShape
import me.spica27.spicamusic.addons.materialglass.traceOutline
import me.spica27.spicamusic.core.preferences.PreferencesManager
import me.spica27.spicamusic.storage.api.ISongRepository
import me.spica27.spicamusic.ui.navigation.LocalBackStack
import me.spica27.spicamusic.ui.navigation.LyricsSourceRoute
import me.spica27.spicamusic.ui.navigation.PlaylistPickerRoute
import me.spica27.spicamusic.ui.player.LocalPlayerViewModel
import me.spica27.spicamusic.ui.player.LyricsViewModel
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinActivityViewModel

/**
 * The menu button on its flat circle. Between the title row and the place above the progress bar
 * it flows like a drop: one outline, worked out only while it moves.
 */
@Composable
internal fun CodaFlowingMore(
    from: Pair<Dp, Dp>,
    to: Pair<Dp, Dp>,
    progress: Float,
    alpha: Float,
    modifier: Modifier = Modifier,
) {
    val t = progress.coerceIn(0f, 1f)
    val x = from.first + (to.first - from.first) * t
    val y = from.second + (to.second - from.second) * t
    val size = 44.dp - 8.dp * t
    val ink = LocalPlayerInk.current
    Box(Modifier.fillMaxSize()) {
        if (t > 0.01f && t < 0.99f) {
            Canvas(Modifier.fillMaxSize()) {
                fun circle(
                    cx: Float,
                    cy: Float,
                    r: Float,
                    merge: Float,
                ) = GlassShape(Rect(Offset(cx - r, cy - r), Offset(cx + r, cy + r)), r, merge)
                val stretch = 36.dp.toPx() * sin(PI.toFloat() * t)
                val shapes =
                    listOf(
                        circle(from.first.toPx(), from.second.toPx(), 22.dp.toPx() * (1f - t), stretch),
                        circle(x.toPx(), y.toPx(), size.toPx() / 2f, stretch),
                    )
                drawPath(traceOutline(shapes, 2.dp.toPx()), ink.copy(alpha = 0.22f * alpha))
            }
        }
        CodaMoreButton(
            modifier.offset(x - size / 2, y - size / 2),
            size = size,
            // At rest the circle is the button's own.
            circle = t <= 0.01f || t >= 0.99f,
            alpha = alpha,
        )
    }
}

/** The menu button, its fan of choices and the settings sheet they open. */
@Composable
internal fun CodaMoreButton(
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    circle: Boolean = false,
    alpha: Float = 1f,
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
    Box(
        modifier
            .size(size)
            .graphicsLayer { this.alpha = alpha }
            .clip(CircleShape)
            .background(LocalPlayerInk.current.copy(alpha = if (circle) opacity else 0f))
            .clickable(onClickLabel = description) { open = true },
        contentAlignment = Alignment.Center,
    ) {
        me.spica27.spicamusic.addons.icons.Icon(Icons.Filled.MoreHoriz, description, Modifier.size(24.dp), LocalPlayerInk.current)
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

private class CodaEntry(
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
