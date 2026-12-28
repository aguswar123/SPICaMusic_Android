package me.spica27.spicamusic.ui

import me.spica27.spicamusic.addons.colorfulx.homeLookEntries
import me.spica27.spicamusic.addons.animation.rememberPageAnimation
import me.spica27.spicamusic.addons.animation.rememberOldEngine
import me.spica27.spicamusic.addons.library.NormalCornersSync
import me.spica27.spicamusic.ui.navigation.HomeRoute
import androidx.compose.foundation.layout.Box
import me.spica27.spicamusic.addons.mainscreen.AddonAppChrome
import me.spica27.spicamusic.addons.liquidglass.utils.GlasmioGlassSync
import me.spica27.spicamusic.addons.animation.LocalEntranceOff
import me.spica27.spicamusic.addons.animation.instantTransform
import me.spica27.spicamusic.addons.animation.rememberPageAnimationsOff
import me.spica27.spicamusic.addons.debug.DebugRecorderOverlay
import me.spica27.spicamusic.addons.morphlet.MorphletHost
import android.app.Activity
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import com.skydoves.landscapist.core.Landscapist
import com.skydoves.landscapist.image.LocalLandscapist
import dev.chrisbanes.haze.rememberHazeState
import me.spica27.spicamusic.common.entity.ThemeColorStyle
import me.spica27.spicamusic.core.preferences.PreferencesManager
import me.spica27.spicamusic.ui.adaptive.LocalPaneInfo
import me.spica27.spicamusic.ui.adaptive.LocalShellInsets
import me.spica27.spicamusic.ui.adaptive.LocalWindowLayout
import me.spica27.spicamusic.ui.adaptive.PaneInfo
import me.spica27.spicamusic.ui.adaptive.ShellInsets
import me.spica27.spicamusic.ui.adaptive.rememberWindowLayout
import me.spica27.spicamusic.ui.glass.LiquidGlassConfig
import me.spica27.spicamusic.ui.glass.LocalDialogHazeState
import me.spica27.spicamusic.ui.glass.LocalLiquidGlassConfig
import me.spica27.spicamusic.ui.glass.liquidGlassSource
import me.spica27.spicamusic.ui.navigation.LocalBackStack
import me.spica27.spicamusic.ui.navigation.MotionDialogSceneStrategy
import me.spica27.spicamusic.ui.navigation.Route
import me.spica27.spicamusic.ui.navigation.ScreenRoute
import me.spica27.spicamusic.ui.navigation.appEntryProvider
import me.spica27.spicamusic.ui.navigation.rememberAppNavigator
import me.spica27.spicamusic.ui.player.LocalPlayerViewModel
import me.spica27.spicamusic.ui.player.PlayerViewModel
import me.spica27.spicamusic.ui.theme.SPICaMusicTheme
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinActivityViewModel

@Composable
fun AppScaffold() {
    val preferencesManager = koinInject<PreferencesManager>()

    val isDarkMode by
        preferencesManager
            .getBoolean(PreferencesManager.Keys.DARK_MODE)
            .collectAsStateWithLifecycle(false)

    val liquidGlassEnabled by
        preferencesManager
            .getBoolean(PreferencesManager.Keys.LIQUID_GLASS_ENABLED, false)
            .collectAsStateWithLifecycle(false)

    val themeColorStyleValue by
        preferencesManager
            .getString(PreferencesManager.Keys.THEME_COLOR_STYLE, ThemeColorStyle.Textured.value)
            .collectAsStateWithLifecycle(ThemeColorStyle.Textured.value)

    val playerViewModel: PlayerViewModel = koinActivityViewModel()
    val color by playerViewModel.playerThemeColor.collectAsStateWithLifecycle()
    val keepScreenOn by
        preferencesManager
            .getBoolean(PreferencesManager.Keys.KEEP_SCREEN_ON)
            .collectAsStateWithLifecycle(false)
    val isPlaying by playerViewModel.isPlaying.collectAsStateWithLifecycle()

    KeepScreenOnEffect(enabled = keepScreenOn && isPlaying)

    val view = LocalView.current
    LaunchedEffect(isDarkMode) {
        val window = (view.context as Activity).window
        WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = !isDarkMode
        WindowCompat.getInsetsController(window, view).isAppearanceLightNavigationBars = !isDarkMode
    }

    val navigator = rememberAppNavigator()
    val dialogStrategy = remember { MotionDialogSceneStrategy<Route>() }
    val sceneStrategies = remember(dialogStrategy) { listOf(dialogStrategy) }
    val saveableStateDecorator = rememberSaveableStateHolderNavEntryDecorator<Route>()
    val viewModelStoreDecorator = rememberViewModelStoreNavEntryDecorator<Route>()
    val entryDecorators =
        remember(saveableStateDecorator, viewModelStoreDecorator) {
            listOf(saveableStateDecorator, viewModelStoreDecorator)
        }
    val entryProvider = appEntryProvider()
    // Add-on hook: the old open/close page animation.
    val (oldEngine, oldEngineActive, oldEngineConfig) = rememberOldEngine()
    val pageProvider = remember(oldEngine, entryProvider) { oldEngine.wrap(homeLookEntries(entryProvider)) } // add-on hook
    val pageAnimation = rememberPageAnimation() // add-on hook: user settings
    val dialogHazeState = rememberHazeState()

    val windowLayout = rememberWindowLayout()

    val animationsOff = rememberPageAnimationsOff()

    SPICaMusicTheme(
        darkTheme = isDarkMode,
        themeColor = color,
        themeColorStyle = ThemeColorStyle.fromString(themeColorStyleValue),
    ) {
        CompositionLocalProvider(
            LocalLiquidGlassConfig provides LiquidGlassConfig(enabled = liquidGlassEnabled),
            LocalDialogHazeState provides dialogHazeState,
            LocalPlayerViewModel provides playerViewModel,
            LocalBackStack provides navigator,
            LocalLandscapist provides Landscapist.getInstance(),
            LocalWindowLayout provides windowLayout,
            LocalShellInsets provides ShellInsets(),
            LocalPaneInfo provides PaneInfo(),
            LocalEntranceOff provides animationsOff,
        ) {
            // Add-on hook: sees every tap, including on the bars, for the circle animation.
            Box(Modifier.fillMaxSize().then(oldEngine.tapTracker)) {
                // 页面层单独提供模糊源，避免对话框采样到自身。
                // Add-on hook: the permanent bottom bar and mini player sit above all pages.
                GlasmioGlassSync() // add-on hook
                AddonAppChrome(Modifier.fillMaxSize().liquidGlassSource(dialogHazeState)) {
                    SharedTransitionLayout {
                        // Add-on hook: with the default page animations off, screens change instantly.
                        // There must be only one NavDisplay: a second one would register the same pages twice.
                        // Add-on hook: tells the engine which page is on top.
                        oldEngine.update(
                            oldEngineActive,
                            oldEngineConfig,
                            navigator.entries.lastOrNull { it is ScreenRoute },
                            navigator.entries.count { it is ScreenRoute },
                        )
                        NormalCornersSync() // add-on hook
                        Box(Modifier.fillMaxSize()) {
                            // Add-on hook: the home page stays alive under the other pages.
                            oldEngine.HostedHome(navigator.entries.lastOrNull { it is ScreenRoute } is HomeRoute)
                            NavDisplay(
                                modifier = Modifier.fillMaxSize(),
                                backStack = navigator.entries,
                                onBack = { navigator.removeLastOrNull() },
                                entryDecorators = entryDecorators,
                                sceneStrategies = sceneStrategies,
                                entryProvider = pageProvider,
                                transitionSpec = {
                                    oldEngine.forward() ?: if (animationsOff) instantTransform() else pageAnimation.open()
                                },
                                popTransitionSpec = {
                                    oldEngine.back() ?: if (animationsOff) instantTransform() else pageAnimation.close()
                                },
                                predictivePopTransitionSpec = {
                                    oldEngine.predictiveBack() ?: if (animationsOff) instantTransform() else pageAnimation.close()
                                },
                                sharedTransitionScope = this@SharedTransitionLayout,
                            )
                        }
                    }
                }
            }
            MorphletHost() // add-on hook: trays above all pages and bars
            DebugRecorderOverlay() // add-on hook: floating debug record button
        }
    }
}

@Composable
private fun KeepScreenOnEffect(enabled: Boolean) {
    val view = LocalView.current

    DisposableEffect(view, enabled) {
        val previous = view.keepScreenOn
        view.keepScreenOn = enabled

        onDispose {
            view.keepScreenOn = previous
        }
    }
}
