package me.spica27.spicamusic.addons.topbar

import me.spica27.spicamusic.addons.core.collectWarm
import me.spica27.spicamusic.addons.core.rememberAddonManager
import me.spica27.spicamusic.addons.morph.IconSwap
import me.spica27.spicamusic.addons.morph.MorphAddon
import me.spica27.spicamusic.addons.morph.TopMorphLeftButton
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.core.animateDp
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import android.os.Build
import androidx.compose.foundation.layout.Box
import me.spica27.spicamusic.addons.liquidglass.components.LiquidButton
import me.spica27.spicamusic.addons.mainscreen.GlassOpt
import me.spica27.spicamusic.addons.mainscreen.LocalGlassBackdrop
import me.spica27.spicamusic.addons.mainscreen.rememberGlassValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.filled.Close
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Scanner
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import me.spica27.spicamusic.addons.icons.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import me.spica27.spicamusic.R
import me.spica27.spicamusic.core.preferences.PreferencesManager
import me.spica27.spicamusic.ui.home.HomePage
import me.spica27.spicamusic.ui.home.HomeViewModel
import me.spica27.spicamusic.ui.navigation.LocalBackStack
import me.spica27.spicamusic.ui.navigation.PlaylistCreatorRoute
import me.spica27.spicamusic.ui.navigation.PopupAnchor
import me.spica27.spicamusic.ui.navigation.ScannerRoute
import me.spica27.spicamusic.ui.navigation.SearchRoute
import me.spica27.spicamusic.ui.player.LocalPlayerViewModel
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinActivityViewModel

/** What the middle shows. While searching [text] stays empty, so typing never restarts the swap. */
private data class MidState(
    val text: String,
    val search: Boolean,
)

private class TabDir {
    var last = -1
    var dir = 1
}

private fun iconFor(key: String): ImageVector =
    when (key) {
        "play" -> Icons.Default.PlayArrow
        "sort" -> Icons.AutoMirrored.Filled.Sort
        "add" -> Icons.Default.Add
        "scan" -> Icons.Default.Scanner
        "close" -> Icons.Default.Close
        else -> Icons.Default.Search
    }

/** Swaps [target] with the chosen animation. Pop also blurs the old and new content. */
@Composable
private fun <T> TopSwap(
    target: T,
    style: String,
    dur: Int,
    dir: Int,
    modifier: Modifier = Modifier,
    content: @Composable (T) -> Unit,
) {
    AnimatedContent(
        targetState = target,
        modifier = modifier,
        contentAlignment = Alignment.Center,
        transitionSpec = {
            val f = tween<Float>(dur)
            val ct =
                when (style) {
                    AnimFade -> fadeIn(f) togetherWith fadeOut(f)
                    AnimPop ->
                        (fadeIn(f) + scaleIn(f, initialScale = 0.4f)) togetherWith
                            (fadeOut(f) + scaleOut(f, targetScale = 0.4f))
                    else ->
                        (fadeIn(f) + slideInHorizontally(tween(dur)) { (it * 0.45f * dir).toInt() }) togetherWith
                            (fadeOut(f) + slideOutHorizontally(tween(dur)) { (-it * 0.45f * dir).toInt() })
                }
            ct.using(null)
        },
        label = "topBarSwap",
    ) { state ->
        val blur by transition.animateDp(
            transitionSpec = { tween(dur) },
            label = "topBarBlur",
        ) { if (it == EnterExitState.Visible) 0.dp else 10.dp }
        Box(
            Modifier.then(if (style == AnimPop && blur > 0.dp) Modifier.blur(blur) else Modifier),
            contentAlignment = Alignment.Center,
        ) { content(state) }
    }
}

@Composable
private fun TopCircle(
    size: Dp,
    shape: Shape,
    iconSize: Dp,
    iconKey: String,
    label: String,
    style: String,
    dur: Int,
    dir: Int,
    onClick: (PopupAnchor?) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    var anchor by remember { mutableStateOf<PopupAnchor?>(null) }
    // "Enable liquid glass v2" turns the button into a Liquid button (needs the picture behind it).
    val glassBackdrop = LocalGlassBackdrop.current
    val lgOn = rememberGlassValues(listOf(GlassOpt.Enabled)).getValue(GlassOpt.Enabled) > 0.5f
    if (lgOn && glassBackdrop != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        LiquidButton(
            onClick = { onClick(anchor) },
            backdrop = glassBackdrop,
            modifier = Modifier
                .size(size)
                .onGloballyPositioned { c ->
                    val p = c.positionInWindow()
                    anchor = PopupAnchor(p.x, p.y, c.size.width.toFloat(), c.size.height.toFloat())
                },
            shape = { shape },
            surfaceColor = colors.surfaceContainerHigh,
        ) {
            TopSwap(iconKey, style, dur, dir) { k ->
                Icon(
                    imageVector = iconFor(k),
                    contentDescription = label,
                    tint = colors.onSurface,
                    modifier = Modifier.size(iconSize),
                )
            }
        }
        return
    }
    Box(
        Modifier
            .size(size)
            .shadow(3.dp, shape)
            .clip(shape)
            .background(colors.surfaceContainerHigh)
            .border(1.dp, colors.onSurface.copy(alpha = 0.12f), shape)
            .onGloballyPositioned { c ->
                val p = c.positionInWindow()
                anchor = PopupAnchor(p.x, p.y, c.size.width.toFloat(), c.size.height.toFloat())
            }.clickable(role = Role.Button) { onClick(anchor) },
        contentAlignment = Alignment.Center,
    ) {
        TopSwap(iconKey, style, dur, dir) { k ->
            Icon(
                imageVector = iconFor(k),
                contentDescription = label,
                tint = colors.onSurface,
                modifier = Modifier.size(iconSize),
            )
        }
    }
}

/** The top bar drawn over the pages. Nothing is drawn while the add-on is off. */
@Composable
fun TopBarOverlay(modifier: Modifier = Modifier) {
    val host = LocalTopBarHost.current
    if (!host.active) return
    val prefs = koinInject<PreferencesManager>()
    val v = rememberTopValues()
    val style by prefs.getString(TopAnimKey, AnimSlide).collectWarm(TopAnimKey.name, AnimSlide)
    val home: HomeViewModel = koinActivityViewModel()
    val player = LocalPlayerViewModel.current
    val backStack = LocalBackStack.current
    val page by home.currentPage.collectAsStateWithLifecycle()
    val songs by home.allSongs.collectAsStateWithLifecycle()
    val albums by home.albums.collectAsStateWithLifecycle()
    val artists by home.artists.collectAsStateWithLifecycle()
    val playlists by home.playlists.collectAsStateWithLifecycle()
    val frequent by home.frequentSongs.collectAsStateWithLifecycle()
    val ctrl = host.controls
    val addons = rememberAddonManager()
    val morphFlow = remember(addons) { addons.isActive(MorphAddon) }
    val morphOn by morphFlow.collectWarm("warm_morph", false)
    val colors = MaterialTheme.colorScheme

    val td = remember { TabDir().also { it.last = page.ordinal } }
    if (page.ordinal != td.last) {
        td.dir = if (page.ordinal > td.last) 1 else -1
        td.last = page.ordinal
    }

    val h = v.getValue(TopOpt.Height).dp
    val top = v.getValue(TopOpt.TopGap).dp
    val shape = RoundedCornerShape((10f + (v.getValue(TopOpt.Height) / 2f - 10f) * v.getValue(TopOpt.Round) / 100f).dp)
    val dur = v.getValue(TopOpt.Time).toInt()
    val iconSize = v.getValue(TopOpt.Icon).dp

    val leftKey = when (page) { HomePage.Finder -> "play"; HomePage.Music -> "sort"; HomePage.Library -> "add" }
    val searching = page == HomePage.Music && ctrl.searching
    val rightKey = if (searching) "close" else when (page) { HomePage.Finder, HomePage.Music -> "search"; HomePage.Library -> "scan" }
    val songsLabel = stringResource(R.string.music_tab_songs)
    val albumsLabel = stringResource(R.string.music_tab_albums)
    val artistsLabel = stringResource(R.string.music_tab_artists)
    val middleText =
        when (page) {
            HomePage.Finder -> stringResource(R.string.nav_tab_finder)
            HomePage.Music ->
                when (ctrl.musicView) {
                    1 -> "${albums.size} $albumsLabel"
                    2 -> "${artists.size} $artistsLabel"
                    else -> "${songs.size} $songsLabel"
                }
            HomePage.Library -> stringResource(R.string.tbar_playlists_format, playlists.size)
        }
    val middle = if (searching) MidState("", true) else MidState(middleText, false)
    val hint =
        stringResource(
            when (ctrl.musicView) {
                1 -> R.string.tbar_search_albums
                2 -> R.string.tbar_search_artists
                else -> R.string.tbar_search_songs
            },
        )
    val labels =
        mapOf(
            "close" to stringResource(R.string.close),
            "play" to stringResource(R.string.play_all),
            "sort" to stringResource(R.string.music_sort_cd),
            "search" to stringResource(R.string.search),
            "add" to stringResource(R.string.create_playlist),
            "scan" to stringResource(R.string.scan_music),
        )

    Box(modifier.fillMaxWidth()) {
        Row(
            Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(start = v.getValue(TopOpt.Side).dp, top = top, end = v.getValue(TopOpt.Side).dp)
                .height(h),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(v.getValue(TopOpt.Gap).dp),
        ) {
            val leftAction: (PopupAnchor?) -> Unit = { anchor ->
                when (page) {
                    HomePage.Finder ->
                        frequent.firstOrNull()?.let {
                            player.updatePlaylistWithSongs(songs = frequent, startSong = it, autoStart = true)
                        }
                    HomePage.Music -> {
                        // With the Morph menu, the original dialog is never used.
                        if (anchor != null && ctrl.morphSort == null) ctrl.sortRequest = anchor
                    }
                    HomePage.Library -> backStack.add(PlaylistCreatorRoute)
                }
            }
            if (morphOn) {
                // One Morph button for all tabs, so nothing is swapped during the tab change.
                val leftIcon =
                    when (page) {
                        HomePage.Finder -> R.drawable.ic_addons_top_play
                        HomePage.Music -> R.drawable.ic_addons_top_sort
                        HomePage.Library -> R.drawable.ic_addons_top_add
                    }
                TopMorphLeftButton(
                    spec = if (page == HomePage.Music) ctrl.morphSort else null,
                    iconRes = leftIcon,
                    label = labels.getValue(leftKey),
                    size = h,
                    iconSize = iconSize,
                    swap = IconSwap(style, dur, td.dir),
                    onClick = { leftAction(null) },
                )
            } else {
                TopCircle(h, shape, iconSize, leftKey, labels.getValue(leftKey), style, dur, td.dir, leftAction)
            }
            Box(Modifier.weight(1f).height(h), contentAlignment = Alignment.Center) {
                TopSwap(middle, style, dur, td.dir) { m ->
                    if (m.search) {
                        TopSearchField(ctrl.query, { ctrl.query = it }, hint)
                    } else {
                        Text(
                            text = m.text,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = colors.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
            TopCircle(h, shape, iconSize, rightKey, labels.getValue(rightKey), style, dur, td.dir) {
                when (page) {
                    HomePage.Finder -> backStack.add(SearchRoute)
                    HomePage.Music -> {
                        ctrl.toggleSearch()
                    }
                    HomePage.Library -> backStack.add(ScannerRoute)
                }
            }
        }
    }
}

/** Plain text field in the middle of the bar: no background, only text. */
@Composable
private fun TopSearchField(
    value: String,
    onValueChange: (String) -> Unit,
    hint: String,
) {
    val colors = MaterialTheme.colorScheme
    val focus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(Unit) { focus.requestFocus() }
    val textStyle =
        MaterialTheme.typography.titleMedium.copy(
            color = colors.onSurface,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
        )
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        singleLine = true,
        textStyle = textStyle,
        cursorBrush = SolidColor(colors.primary),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { keyboard?.hide() }),
        modifier = Modifier.fillMaxWidth().focusRequester(focus),
        decorationBox = { inner ->
            Box(contentAlignment = Alignment.Center) {
                if (value.isEmpty()) {
                    Text(text = hint, style = textStyle, color = colors.onSurfaceVariant, maxLines = 1)
                }
                inner()
            }
        },
    )
}

/** Songs / Albums / Artists list that opens from the Music tab of the bottom bar. */
@Composable
fun MusicViewMenu(
    expanded: Boolean,
    onDismiss: () -> Unit,
) {
    val ctrl = LocalTopBarHost.current.controls
    DropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
        listOf(R.string.music_tab_songs, R.string.music_tab_albums, R.string.music_tab_artists)
            .forEachIndexed { i, res ->
                DropdownMenuItem(
                    text = { Text(stringResource(res)) },
                    trailingIcon = if (ctrl.musicView == i) ({ Icon(Icons.Default.Check, contentDescription = null) }) else null,
                    onClick = {
                        ctrl.musicView = i
                        onDismiss()
                    },
                )
            }
    }
}

/** An empty round button of the top bar. The sub pages have no actions on it yet. */
@Composable
private fun TopEmptyCircle(
    size: Dp,
    shape: Shape,
) {
    val colors = MaterialTheme.colorScheme
    val glassBackdrop = LocalGlassBackdrop.current
    val lgOn = rememberGlassValues(listOf(GlassOpt.Enabled)).getValue(GlassOpt.Enabled) > 0.5f
    if (lgOn && glassBackdrop != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        LiquidButton(
            onClick = {},
            backdrop = glassBackdrop,
            modifier = Modifier.size(size),
            shape = { shape },
            surfaceColor = colors.surfaceContainerHigh,
        ) {}
        return
    }
    Box(
        Modifier
            .size(size)
            .shadow(3.dp, shape)
            .clip(shape)
            .background(colors.surfaceContainerHigh)
            .border(1.dp, colors.onSurface.copy(alpha = 0.12f), shape),
    )
}

/** The top bar of the Artist, Album, Favourites, Playlist and Listening Stats pages: title only. */
@Composable
fun SubPageTopBar(
    title: String,
    modifier: Modifier = Modifier,
) {
    val v = rememberTopValues()
    val h = v.getValue(TopOpt.Height).dp
    val shape = RoundedCornerShape((10f + (v.getValue(TopOpt.Height) / 2f - 10f) * v.getValue(TopOpt.Round) / 100f).dp)
    Row(
        modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(start = v.getValue(TopOpt.Side).dp, top = v.getValue(TopOpt.TopGap).dp, end = v.getValue(TopOpt.Side).dp)
            .height(h),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(v.getValue(TopOpt.Gap).dp),
    ) {
        TopEmptyCircle(h, shape)
        Box(Modifier.weight(1f).height(h), contentAlignment = Alignment.Center) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
        }
        TopEmptyCircle(h, shape)
    }
}
