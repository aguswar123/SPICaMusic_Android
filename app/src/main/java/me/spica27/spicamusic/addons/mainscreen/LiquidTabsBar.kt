package me.spica27.spicamusic.addons.mainscreen

import me.spica27.spicamusic.addons.colorfulx.LocalPageTextPalette
import me.spica27.spicamusic.ui.navigation.LocalBackStack
import me.spica27.spicamusic.ui.navigation.HomeRoute
import me.spica27.spicamusic.addons.liquidglass.utils.rememberGlassLook
import me.spica27.spicamusic.addons.core.collectWarm
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import me.spica27.spicamusic.addons.icons.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.draw.paint
import me.spica27.spicamusic.addons.icons.rememberVectorPainter
import androidx.compose.ui.layout.ContentScale
import me.spica27.spicamusic.addons.topbar.LocalTopBarHost
import me.spica27.spicamusic.addons.topbar.MusicViewMenu
import me.spica27.spicamusic.ui.home.HomePage
import me.spica27.spicamusic.ui.home.HomeViewModel
import org.koin.compose.viewmodel.koinActivityViewModel
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kyant.backdrop.Backdrop
import kotlinx.coroutines.launch
import me.spica27.spicamusic.R
import me.spica27.spicamusic.addons.liquidglass.components.LiquidBottomTab
import me.spica27.spicamusic.addons.liquidglass.components.LiquidBottomTabs
import me.spica27.spicamusic.addons.liquidglass.components.LiquidTabsLook
import me.spica27.spicamusic.core.preferences.PreferencesManager
import org.koin.compose.koinInject
import me.spica27.spicamusic.addons.colorfulx.fadeColor
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.ui.graphics.Color

/** The picture behind the bar (set by the Main screen canvas). Null = no glass possible. */
internal val LocalGlassBackdrop = staticCompositionLocalOf<Backdrop?> { null }

private val TabKey = stringPreferencesKey("bottom_bar_tab")
private val TabIds = listOf("discover", "library", "search")

/**
 * Liquid glass version of the three bottom tabs (Discover, Library, Search).
 * Discover and Search have no page yet, so they only move the glass bubble.
 * Library also opens the same plain list (songs, artists, albums) as the normal pill.
 */
@Composable
internal fun LiquidTabsBar(
    backdrop: Backdrop,
    width: Dp,
    barHeight: Dp,
    iconSize: Dp,
    barShape: Shape,
    indicatorShape: Shape,
) {
    val prefs = koinInject<PreferencesManager>()
    val scope = rememberCoroutineScope()
    // Own settings of the tabs (accent, bubble, glow) and the shared Glass look (the bar).
    val v = rememberGlassValues(GlassOpt.entries.filter { it.group == GlassGroup.TabsGroup })
    val g = rememberGlassValues(GlassOpt.entries.filter { it.group.card == GlassCard.Glass })
    fun gv(o: GlassOpt) = g.getValue(o)
    val glowOn = v.getValue(GlassOpt.TabsGlowOn) >= 0.5f
    val glassLook = rememberGlassLook()
    val look =
        LiquidTabsLook(
            blur = gv(GlassOpt.BlurRadius).dp,
            vibrancy = gv(GlassOpt.Vibrancy) >= 0.5f,
            lensHeight = gv(GlassOpt.RefractionHeight).dp,
            lensAmount = gv(GlassOpt.RefractionAmount).dp,
            chromatic = gv(GlassOpt.Chromatic) >= 0.5f,
            highlightAlpha = if (gv(GlassOpt.HighlightOn) >= 0.5f) gv(GlassOpt.HighlightAlpha) / 100f else 0f,
            // Width, blur, angle, falloff and style come from the same Glass look as the mini player.
            barHighlight = glassLook.highlight(),
            useBarHighlight = true,
            shadowAlpha = if (gv(GlassOpt.ShadowOn) >= 0.5f) gv(GlassOpt.ShadowAlpha) / 10f else 0f,
            innerShadowRadius = gv(GlassOpt.InnerShadowRadius).dp,
            innerShadowAlpha = if (gv(GlassOpt.InnerShadowOn) >= 0.5f) gv(GlassOpt.InnerShadowAlpha) / 15f else 0f,
            surfaceAlpha = gv(GlassOpt.SurfaceAlpha) / 100f,
            surfaceColor = MaterialTheme.colorScheme.surface,
            bubbleLensHeight = v.getValue(GlassOpt.TabsBubbleLensHeight).dp,
            bubbleLensAmount = v.getValue(GlassOpt.TabsBubbleLensAmount).dp,
            bubbleTint = v.getValue(GlassOpt.TabsBubbleTint) / 100f,
            shine = v.getValue(GlassOpt.TabsShine) / 100f,
            glowStrength = if (glowOn) v.getValue(GlassOpt.TabsGlowStrength) / 100f else 0f,
            glowSize = v.getValue(GlassOpt.TabsGlowSize) / 100f,
            // Same Render quality and Smooth downscale as the other glass pieces.
            renderScale = gv(GlassOpt.RenderQuality) / 100f,
            smoothDownscale = gv(GlassOpt.SmoothDownscale) >= 0.5f,
        )
    val accentKey = GlassCard.Tabs.accentKey
    val accentId =
        if (accentKey == null) {
            GlassAccentIos
        } else {
            val flow = remember(accentKey) { prefs.getString(accentKey, GlassAccentIos) }
            flow.collectWarm(accentKey.name, GlassAccentIos).value
        }
    // The blue is the tabs' own default accent, written out so a change to or from it can fade.
    val defaultAccent = if (isSystemInDarkTheme()) Color(0xFF0091FF) else Color(0xFF0088FF)
    val accent =
        fadeColor(
            LocalPageTextPalette.current?.first // ColorfulX add-on
                ?: if (accentId == GlassAccentApp) MaterialTheme.colorScheme.primary else defaultAccent,
        )
    // The tabs are the original Discover / Music / Library pages. The page lives in HomeViewModel.
    val homeVm: HomeViewModel = koinActivityViewModel()
    val page by homeVm.currentPage.collectAsStateWithLifecycle()
    // The selected tab is a State, so the bar always sees a tap at once.
    var selectedIndex by remember { mutableIntStateOf(page.ordinal) }
    LaunchedEffect(page) { selectedIndex = page.ordinal }
    var menuOpen by remember { mutableStateOf(false) }
    val backStack = LocalBackStack.current
    val topHost = LocalTopBarHost.current
    val tint = MaterialTheme.colorScheme.onSurface
    val pages = HomePage.entries
    val painters = pages.map { rememberVectorPainter(it.icon) }
    val labels = pages.map { stringResource(it.titleRes) }
    val pressScale = v.getValue(GlassOpt.TabsPressScale) / 100f

    fun select(i: Int) {
        selectedIndex = i
        homeVm.navigateToPage(pages[i])
    }

    Box(Modifier.width(width)) {
        LiquidBottomTabs(
            selectedTabIndex = { selectedIndex },
            onTabSelected = {
                // A page change that is already in effect must not close the open page.
                if (it != homeVm.currentPage.value.ordinal) backStack.returnHome()
                select(it)
            },
            backdrop = backdrop,
            tabsCount = pages.size,
            accentColor = accent,
            barHeight = barHeight,
            indicatorHeight = barHeight - 8.dp,
            innerPadding = 4.dp,
            pressScale = pressScale,
            barShape = barShape,
            indicatorShape = indicatorShape,
            look = look,
            // The Music tab opens the Songs / Albums / Artists list when it is tapped while selected.
            onSelectedTabTap = { i ->
                if (backStack.lastScreenOrNull() !is HomeRoute) {
                    backStack.returnHome()
                } else if (pages[i] == HomePage.Music && topHost.active) {
                    menuOpen = true
                }
            },
            modifier = Modifier.width(width),
        ) {
            painters.forEachIndexed { i, painter ->
                LiquidBottomTab(
                    onClick = {
                        val wasSelected = selectedIndex == i && backStack.lastScreenOrNull() is HomeRoute
                        backStack.returnHome()
                        select(i)
                        if (pages[i] == HomePage.Music && wasSelected && topHost.active) menuOpen = true
                    },
                    modifier = Modifier.semantics { contentDescription = labels[i] },
                ) {
                    Box(
                        Modifier
                            .size(iconSize)
                            .paint(painter, colorFilter = me.spica27.spicamusic.addons.icons.iconColorFilter(painter, tint), contentScale = ContentScale.Fit),
                    )
                }
            }
        }
        // The list sits outside the tabs (their content is drawn twice), under the middle tab.
        Row(Modifier.matchParentSize()) {
            Spacer(Modifier.weight(1f))
            Box(Modifier.weight(1f)) { MusicViewMenu(menuOpen) { menuOpen = false } }
            Spacer(Modifier.weight(1f))
        }
    }
}
