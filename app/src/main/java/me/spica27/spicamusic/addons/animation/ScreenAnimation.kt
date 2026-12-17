package me.spica27.spicamusic.addons.animation

import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import me.spica27.spicamusic.addons.core.rememberAddonManager
import me.spica27.spicamusic.addons.mainscreen.MainScreenUiAddon

internal val ScreenAnimKey = stringPreferencesKey("screen_anim_on")

private var lastMainUi = false

/**
 * True while the original page animations (open and close slide, rising items) are switched off.
 * Only with Main screen UI on; without it the app keeps its original behaviour.
 */
@Composable
internal fun rememberPageAnimationsOff(): Boolean {
    val manager = rememberAddonManager()
    val flow = remember(manager) { manager.isActive(MainScreenUiAddon) }
    val mainUi by flow.collectAsStateWithLifecycle(initialValue = lastMainUi)
    lastMainUi = mainUi
    val animations = rememberTabsValue(ScreenAnimKey, 0f) > 0.5f
    return mainUi && !animations
}

/** The next screen simply appears; the one behind never moves. */
internal fun instantTransform(): ContentTransform = EnterTransition.None togetherWith ExitTransition.None
