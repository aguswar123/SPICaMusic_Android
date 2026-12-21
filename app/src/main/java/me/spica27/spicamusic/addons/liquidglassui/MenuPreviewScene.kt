package me.spica27.spicamusic.addons.liquidglassui

import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.annotation.RequiresApi
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.liquidglass.GlassButton
import dev.liquidglass.GlassGlyphs
import dev.liquidglass.GlassMenuAction
import dev.liquidglass.GlassMorphMenu
import dev.liquidglass.GlassScene
import dev.liquidglass.GlassStandard
import dev.liquidglass.GlassTheme
import dev.liquidglass.currentGlassHighlight
import me.spica27.spicamusic.R
import me.spica27.spicamusic.ui.about.AboutRow
import me.spica27.spicamusic.ui.about.AboutScaffold
import me.spica27.spicamusic.ui.about.AboutSectionCard
import me.spica27.spicamusic.ui.navigation.LocalBackStack

/*
 * Preview 2: the original morph menu (GlassMorphMenu). The button morphs into a glass menu card;
 * "Sort" opens a second level and "Advanced" a third one. Closing it shrinks the card back
 * into the button. Uses the library's own GlassScene, like the goo preview.
 */

@Composable
fun LiquidGlassUiMenuScreen() {
    val backStack = LocalBackStack.current
    PrewarmGlassEffect()
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        MenuPreviewScene(onBack = { backStack.removeLastOrNull() })
    } else {
        AboutScaffold(title = stringResource(R.string.lgu_menu_title)) {
            item(key = "too_old") {
                AboutSectionCard(title = stringResource(R.string.lgu_menu_title)) {
                    AboutRow(
                        title = stringResource(R.string.lgu_android_too_old),
                        icon = Icons.Default.Info,
                    )
                }
            }
        }
    }
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
@Composable
private fun MenuPreviewScene(onBack: () -> Unit) {
    val dark = isSystemInDarkTheme()
    var ios27 by remember { mutableStateOf(false) }
    var longList by remember { mutableStateOf(false) }
    var menuOpen by remember { mutableStateOf(false) }
    var menuMounted by remember { mutableStateOf(false) }
    var anchor by remember { mutableStateOf(Rect.Zero) }
    var sortIndex by remember { mutableIntStateOf(0) }
    var longIndex by remember { mutableIntStateOf(-1) }
    var lastAction by remember { mutableStateOf("") }
    val iconColor = if (dark) Color.White else Color(0xFF1C1C1E)
    val standard = if (ios27) GlassStandard.Ios27 else GlassStandard.Ios26
    val openLabel = stringResource(R.string.lgu_menu_open)

    // The menu is mounted while it opens, stays open and plays the return morph.
    BackHandler(enabled = menuMounted) { menuOpen = false }

    val favorite = stringResource(R.string.lgu_menu_favorite)
    val sort = stringResource(R.string.lgu_menu_sort)
    val share = stringResource(R.string.lgu_menu_share)
    val byName = stringResource(R.string.lgu_menu_by_name)
    val byRecent = stringResource(R.string.lgu_menu_by_recent)
    val advanced = stringResource(R.string.lgu_menu_advanced)
    val ascending = stringResource(R.string.lgu_menu_ascending)
    val descending = stringResource(R.string.lgu_menu_descending)
    val context = LocalContext.current
    val longItems = remember(context) { List(40) { context.getString(R.string.lgu_menu_item, it + 1) } }

    val actions =
        if (longList) {
            longItems.mapIndexed { index, label ->
                GlassMenuAction(
                    text = label,
                    selected = longIndex == index,
                    onClick = {
                        longIndex = index
                        lastAction = label
                    },
                )
            }
        } else {
            listOf(
                GlassMenuAction(
                    text = favorite,
                    vectorGlyph = GlassGlyphs.star,
                    onClick = { lastAction = favorite },
                ),
                GlassMenuAction(
                    text = sort,
                    vectorGlyph = GlassGlyphs.sort,
                    subActions =
                        listOf(
                            GlassMenuAction(
                                text = byName,
                                selected = sortIndex == 0,
                                onClick = {
                                    sortIndex = 0
                                    lastAction = "$sort / $byName"
                                },
                            ),
                            GlassMenuAction(
                                text = byRecent,
                                selected = sortIndex == 1,
                                onClick = {
                                    sortIndex = 1
                                    lastAction = "$sort / $byRecent"
                                },
                            ),
                            GlassMenuAction(
                                text = advanced,
                                subActions =
                                    listOf(
                                        GlassMenuAction(
                                            text = ascending,
                                            selected = sortIndex == 2,
                                            onClick = {
                                                sortIndex = 2
                                                lastAction = "$sort / $advanced / $ascending"
                                            },
                                        ),
                                        GlassMenuAction(
                                            text = descending,
                                            selected = sortIndex == 3,
                                            onClick = {
                                                sortIndex = 3
                                                lastAction = "$sort / $advanced / $descending"
                                            },
                                        ),
                                    ),
                            ),
                        ),
                ),
                GlassMenuAction(
                    text = share,
                    vectorGlyph = GlassGlyphs.send,
                    onClick = { lastAction = share },
                ),
            )
        }

    GlassTheme(darkTheme = dark, standard = standard) {
        GlassScene(
            modifier = Modifier.fillMaxSize(),
            background = { GlassPreviewBackground() },
        ) {
            GlassPreviewBackButton(onBack, iconColor)

            // The real button disappears while the menu card is in its place.
            GlassButton(
                onClick = {
                    menuMounted = true
                    menuOpen = true
                },
                modifier =
                    Modifier
                        .align(Alignment.Center)
                        .width(200.dp)
                        .onGloballyPositioned { anchor = it.boundsInRoot() }
                        .graphicsLayer { alpha = if (menuMounted) 0f else 1f },
                height = 52.dp,
                contentPadding = PaddingValues(horizontal = 16.dp),
            ) {
                Text(openLabel, color = iconColor)
            }

            Column(
                modifier =
                    Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(16.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .background(Color.Black.copy(alpha = 0.4f))
                        .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(stringResource(R.string.lgu_menu_hint), color = Color.White)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(stringResource(R.string.lgu_menu_long), color = Color.White)
                    Switch(checked = longList, onCheckedChange = { longList = it })
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(stringResource(R.string.lgu_goo_ios27), color = Color.White)
                    Switch(checked = ios27, onCheckedChange = { ios27 = it })
                }
                if (lastAction.isNotEmpty()) {
                    Text(stringResource(R.string.lgu_menu_last, lastAction), color = Color.White)
                }
            }

            // Full-scene overlay, so the card morphs out of and back into the button.
            GlassMorphMenu(
                expanded = menuOpen,
                anchor = anchor,
                actions = actions,
                dark = dark,
                onDismiss = { menuOpen = false },
                onReturnComplete = { menuMounted = false },
                maxVisibleItems = if (longList) 7 else null,
                highlightStyle = currentGlassHighlight(),
                sourceSurface =
                    if (standard == GlassStandard.Ios26) ({
                        GlassButton(
                            onClick = {},
                            modifier = Modifier.fillMaxWidth(),
                            height = 52.dp,
                            contentPadding = PaddingValues(horizontal = 16.dp),
                        ) {
                            Text(openLabel, color = iconColor)
                        }
                    }) else null,
                sourceContent = { Text(openLabel, color = iconColor) },
            )
        }
    }
}
