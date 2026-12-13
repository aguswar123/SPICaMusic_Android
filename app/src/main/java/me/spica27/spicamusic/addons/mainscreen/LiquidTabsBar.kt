package me.spica27.spicamusic.addons.mainscreen

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.matchParentSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.draw.paint
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kyant.backdrop.Backdrop
import kotlinx.coroutines.launch
import me.spica27.spicamusic.R
import me.spica27.spicamusic.addons.liquidglass.components.LiquidBottomTab
import me.spica27.spicamusic.addons.liquidglass.components.LiquidBottomTabs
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
    libraryItems: List<GlassMenuItemRecord>,
    onLibrarySelect: (String) -> Unit,
) {
    val prefs = koinInject<PreferencesManager>()
    val scope = rememberCoroutineScope()
    val v = rememberGlassValues(GlassOpt.entries.filter { it.group == GlassGroup.TabsGroup })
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
    val index = TabIds.indexOf(saved).coerceAtLeast(0)
    var menuOpen by remember { mutableStateOf(false) }
    val tint = MaterialTheme.colorScheme.onSurface
    val icons = listOf(R.drawable.ic_bbar_home, R.drawable.ic_bbar_library, R.drawable.ic_bbar_search)
    val labels =
        listOf(
            stringResource(R.string.bbar_discover),
            stringResource(R.string.bbar_library),
            stringResource(R.string.bbar_search),
        )

    fun select(i: Int) {
        scope.launch { prefs.setString(TabKey, TabIds[i]) }
    }

    Box(Modifier.width(width)) {
        LiquidBottomTabs(
            selectedTabIndex = { index },
            onTabSelected = { select(it) },
            backdrop = backdrop,
            tabsCount = 3,
            accentColor = accent,
            barHeight = v.getValue(GlassOpt.TabsBarHeight).dp,
            indicatorHeight = v.getValue(GlassOpt.TabsIndicatorHeight).dp,
            innerPadding = v.getValue(GlassOpt.TabsPadding).dp,
            containerAlpha = v.getValue(GlassOpt.TabsContainerAlpha) / 100f,
            blurRadius = v.getValue(GlassOpt.TabsBlur).dp,
            refractionHeight = v.getValue(GlassOpt.TabsRefractionHeight).dp,
            refractionAmount = v.getValue(GlassOpt.TabsRefractionAmount).dp,
            pressScale = v.getValue(GlassOpt.TabsPressScale) / 100f,
            modifier = Modifier.width(width),
        ) {
            icons.forEachIndexed { i, icon ->
                LiquidBottomTab(
                    onClick = {
                        select(i)
                        if (i == 1) menuOpen = true
                    },
                ) {
                    Box(
                        Modifier
                            .size(28.dp)
                            .paint(painterResource(icon), colorFilter = ColorFilter.tint(tint)),
                    )
                    BasicText(labels[i], style = TextStyle(color = tint, fontSize = 12.sp))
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
