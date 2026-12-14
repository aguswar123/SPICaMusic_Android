package me.spica27.spicamusic.addons.mainscreen

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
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
import me.spica27.spicamusic.addons.morph.engine.records.GlassMenuItemRecord
import me.spica27.spicamusic.core.preferences.PreferencesManager
import org.koin.compose.koinInject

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
    libraryItems: List<GlassMenuItemRecord>,
    onLibrarySelect: (String) -> Unit,
) {
    val prefs = koinInject<PreferencesManager>()
    val scope = rememberCoroutineScope()
    // Own settings of the tabs (accent, bubble, glow) and the shared Glass look (the bar).
    val v = rememberGlassValues(GlassOpt.entries.filter { it.group == GlassGroup.TabsGroup })
    val g = rememberGlassValues(GlassOpt.entries.filter { it.group.card == GlassCard.Glass })
    fun gv(o: GlassOpt) = g.getValue(o)
    val glowOn = v.getValue(GlassOpt.TabsGlowOn) >= 0.5f
    val look =
        LiquidTabsLook(
            blur = gv(GlassOpt.BlurRadius).dp,
            vibrancy = gv(GlassOpt.Vibrancy) >= 0.5f,
            lensHeight = gv(GlassOpt.RefractionHeight).dp,
            lensAmount = gv(GlassOpt.RefractionAmount).dp,
            chromatic = gv(GlassOpt.Chromatic) >= 0.5f,
            highlightAlpha = if (gv(GlassOpt.HighlightOn) >= 0.5f) gv(GlassOpt.HighlightAlpha) / 100f else 0f,
            shadowAlpha = if (gv(GlassOpt.ShadowOn) >= 0.5f) gv(GlassOpt.ShadowAlpha) / 10f else 0f,
            innerShadowRadius = gv(GlassOpt.InnerShadowRadius).dp,
            innerShadowAlpha = if (gv(GlassOpt.InnerShadowOn) >= 0.5f) gv(GlassOpt.InnerShadowAlpha) / 15f else 0f,
            surfaceAlpha = gv(GlassOpt.SurfaceAlpha) / 100f,
            bubbleLensHeight = v.getValue(GlassOpt.TabsBubbleLensHeight).dp,
            bubbleLensAmount = v.getValue(GlassOpt.TabsBubbleLensAmount).dp,
            bubbleTint = v.getValue(GlassOpt.TabsBubbleTint) / 100f,
            shine = v.getValue(GlassOpt.TabsShine) / 100f,
            glowStrength = if (glowOn) v.getValue(GlassOpt.TabsGlowStrength) / 100f else 0f,
            glowSize = v.getValue(GlassOpt.TabsGlowSize) / 100f,
        )
    val accentKey = GlassCard.Tabs.accentKey
    val accentId =
        if (accentKey == null) {
            GlassAccentIos
        } else {
            val flow = remember(accentKey) { prefs.getString(accentKey, GlassAccentIos) }
            flow.collectAsStateWithLifecycle(initialValue = GlassAccentIos).value
        }
    val accent = if (accentId == GlassAccentApp) MaterialTheme.colorScheme.primary else null
    val saved by prefs.getString(TabKey, TabIds[0]).collectAsStateWithLifecycle(initialValue = TabIds[0])
    // The selected tab is a State, so the bar always sees a tap at once.
    var selectedIndex by remember { mutableIntStateOf(0) }
    LaunchedEffect(saved) { selectedIndex = TabIds.indexOf(saved).coerceAtLeast(0) }
    var menuOpen by remember { mutableStateOf(false) }
    val tint = MaterialTheme.colorScheme.onSurface
    val icons = listOf(R.drawable.ic_bbar_home, R.drawable.ic_bbar_library, R.drawable.ic_bbar_search)
    val labels =
        listOf(
            stringResource(R.string.bbar_discover),
            stringResource(R.string.bbar_library),
            stringResource(R.string.bbar_search),
        )
    val pressScale = v.getValue(GlassOpt.TabsPressScale) / 100f

    fun select(i: Int) {
        selectedIndex = i
        scope.launch { prefs.setString(TabKey, TabIds[i]) }
    }

    Box(Modifier.width(width)) {
        LiquidBottomTabs(
            selectedTabIndex = { selectedIndex },
            onTabSelected = { select(it) },
            backdrop = backdrop,
            tabsCount = 3,
            accentColor = accent,
            barHeight = barHeight,
            indicatorHeight = barHeight - 8.dp,
            innerPadding = 4.dp,
            pressScale = pressScale,
            barShape = barShape,
            indicatorShape = indicatorShape,
            look = look,
            onSelectedTabTap = { i -> if (i == 1) menuOpen = true },
            modifier = Modifier.width(width),
        ) {
            icons.forEachIndexed { i, icon ->
                LiquidBottomTab(
                    onClick = {
                        // The list opens only when Library is already the selected tab.
                        val wasSelected = selectedIndex == i
                        select(i)
                        if (i == 1 && wasSelected) menuOpen = true
                    },
                    modifier = Modifier.semantics { contentDescription = labels[i] },
                ) {
                    Box(
                        Modifier
                            .size(iconSize)
                            .paint(painterResource(icon), colorFilter = ColorFilter.tint(tint)),
                    )
                }
            }
        }
        // The list sits outside the tabs (their content is drawn twice). It is anchored under the middle third.
        Row(Modifier.matchParentSize()) {
            Spacer(Modifier.weight(1f))
            Box(Modifier.weight(1f)) {
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    libraryItems.forEach { item ->
                        DropdownMenuItem(
                            text = { Text(item.title) },
                            trailingIcon = if (item.checked == true) ({ Icon(Icons.Default.Check, contentDescription = null) }) else null,
                            onClick = {
                                menuOpen = false
                                onLibrarySelect(item.id)
                            },
                        )
                    }
                }
            }
            Spacer(Modifier.weight(1f))
        }
    }
}
