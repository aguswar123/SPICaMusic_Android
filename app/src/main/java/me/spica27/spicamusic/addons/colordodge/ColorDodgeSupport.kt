package me.spica27.spicamusic.addons.colordodge

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material3.Switch
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.res.stringResource
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import me.spica27.spicamusic.R
import me.spica27.spicamusic.addons.core.collectWarm
import me.spica27.spicamusic.addons.core.rememberAddonManager
import me.spica27.spicamusic.core.preferences.PreferencesManager
import me.spica27.spicamusic.ui.about.AboutItemDivider
import me.spica27.spicamusic.ui.about.AboutRow
import me.spica27.spicamusic.ui.about.AboutScaffold
import me.spica27.spicamusic.ui.about.AboutSectionCard
import org.koin.compose.koinInject

/** Places in the app that can use the Color Dodge look. One switch each. */
object ColorDodgeSupport {
    val TopBarKey = booleanPreferencesKey("colordodge_support_topbar")
    val AlbumTitleKey = booleanPreferencesKey("colordodge_support_album_title")
    val ArtistLogoKey = booleanPreferencesKey("colordodge_support_artist_logo")
    val BubbleTextKey = booleanPreferencesKey("colordodge_support_bubble_text")
}

/** [on] is true only when add-ons, Color Dodge and the "Top bar" support switch are all on. */
data class ColorDodgeTop(
    val on: Boolean,
    val settings: ColorDodgeSettings,
)

/** What the top bar reads. Updates live, and starts with the last known value. */
@Composable
fun rememberColorDodgeTop(): ColorDodgeTop {
    val prefs = koinInject<PreferencesManager>()
    val manager = rememberAddonManager()
    val flow =
        remember(prefs, manager) {
            val store = ColorDodgeStore(prefs)
            combine(
                manager.isActive(ColorDodgeAddon),
                prefs.getBoolean(ColorDodgeSupport.TopBarKey, false),
                store.flow,
            ) { active, support, settings -> ColorDodgeTop(active && support, settings) }
        }
    val state by flow.collectWarm("colordodge_top", ColorDodgeTop(false, ColorDodgeSettings()))
    return state
}

/** The settings for the album page title, or null while its support switch (or an add-on) is off. */
@Composable
internal fun rememberColorDodgeAlbumTitle(): ColorDodgeSettings? = rememberColorDodgeFor(ColorDodgeSupport.AlbumTitleKey)

/** The same for the artist name logo. */
@Composable
internal fun rememberColorDodgeArtistLogo(): ColorDodgeSettings? = rememberColorDodgeFor(ColorDodgeSupport.ArtistLogoKey)

/** The same for the text in the album and artist page bubbles. */
@Composable
internal fun rememberColorDodgeBubbleText(): ColorDodgeSettings? = rememberColorDodgeFor(ColorDodgeSupport.BubbleTextKey)

@Composable
private fun rememberColorDodgeFor(key: Preferences.Key<Boolean>): ColorDodgeSettings? {
    val prefs = koinInject<PreferencesManager>()
    val manager = rememberAddonManager()
    val flow =
        remember(prefs, manager, key) {
            combine(
                manager.isActive(ColorDodgeAddon),
                prefs.getBoolean(key, false),
                ColorDodgeStore(prefs).flow,
            ) { active, support, settings -> ColorDodgeTop(active && support, settings) }
        }
    val state by flow.collectWarm(key.name, ColorDodgeTop(false, ColorDodgeSettings()))
    return state.settings.takeIf { state.on }
}

@Composable
fun ColorDodgeSupportScreen() {
    val prefs = koinInject<PreferencesManager>()
    val manager = rememberAddonManager()
    val scope = rememberCoroutineScope()
    val on by prefs.getBoolean(ColorDodgeSupport.TopBarKey, false).collectAsStateWithLifecycle(initialValue = false)
    val albumTitle by prefs.getBoolean(ColorDodgeSupport.AlbumTitleKey, false).collectAsStateWithLifecycle(initialValue = false)
    val artistLogo by prefs.getBoolean(ColorDodgeSupport.ArtistLogoKey, false).collectAsStateWithLifecycle(initialValue = false)
    val bubbleText by prefs.getBoolean(ColorDodgeSupport.BubbleTextKey, false).collectAsStateWithLifecycle(initialValue = false)
    val own by manager.addonSwitch(ColorDodgeAddon).collectAsStateWithLifecycle(initialValue = false)
    val master by manager.masterEnabled.collectAsStateWithLifecycle(initialValue = false)

    AboutScaffold(title = stringResource(R.string.cdodge_support)) {
        item(key = "list") {
            AboutSectionCard(
                title = stringResource(R.string.cdodge_support),
                subtitle = stringResource(R.string.cdodge_support_desc),
            ) {
                AboutRow(
                    title = stringResource(R.string.cdodge_support_topbar),
                    subtitle =
                        stringResource(
                            if (own && master) R.string.cdodge_support_topbar_desc else R.string.cdodge_support_needs_on,
                        ),
                    icon = Icons.Default.Menu,
                    onClick = { scope.launch { prefs.setBoolean(ColorDodgeSupport.TopBarKey, !on) } },
                    trailingContent = {
                        Switch(
                            checked = on,
                            onCheckedChange = { scope.launch { prefs.setBoolean(ColorDodgeSupport.TopBarKey, it) } },
                        )
                    },
                )
                AboutItemDivider()
                AboutRow(
                    title = stringResource(R.string.cdodge_support_album_title),
                    subtitle =
                        stringResource(
                            if (own && master) R.string.cdodge_support_album_title_desc else R.string.cdodge_support_needs_on,
                        ),
                    icon = Icons.Default.Album,
                    onClick = { scope.launch { prefs.setBoolean(ColorDodgeSupport.AlbumTitleKey, !albumTitle) } },
                    trailingContent = {
                        Switch(
                            checked = albumTitle,
                            onCheckedChange = { scope.launch { prefs.setBoolean(ColorDodgeSupport.AlbumTitleKey, it) } },
                        )
                    },
                )
                listOf(
                    Triple(ColorDodgeSupport.ArtistLogoKey, artistLogo, R.string.cdodge_support_artist_logo),
                    Triple(ColorDodgeSupport.BubbleTextKey, bubbleText, R.string.cdodge_support_bubble_text),
                ).forEach { (key, checked, title) ->
                    AboutItemDivider()
                    AboutRow(
                        title = stringResource(title),
                        subtitle =
                            stringResource(
                                if (own && master) R.string.cdodge_support_blend_desc else R.string.cdodge_support_needs_on,
                            ),
                        icon = Icons.Default.Palette,
                        onClick = { scope.launch { prefs.setBoolean(key, !checked) } },
                        trailingContent = {
                            Switch(
                                checked = checked,
                                onCheckedChange = { scope.launch { prefs.setBoolean(key, it) } },
                            )
                        },
                    )
                }
            }
        }
    }
}
