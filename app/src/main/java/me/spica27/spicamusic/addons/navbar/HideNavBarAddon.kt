package me.spica27.spicamusic.addons.navbar

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import me.spica27.spicamusic.R
import me.spica27.spicamusic.addons.core.Addon
import me.spica27.spicamusic.addons.core.rememberAddonManager

/** Hides the Android navigation bar (the status bar stays). Switch is in Settings -> Add-ons. */
object HideNavBarAddon : Addon {
    override val id = "hide_nav_bar"
    override val titleRes = R.string.hide_nav_title
    override val descriptionRes = R.string.hide_nav_desc
}

private tailrec fun Context.findActivity(): Activity? =
    when (this) {
        is Activity -> this
        is ContextWrapper -> baseContext.findActivity()
        else -> null
    }

/**
 * Hook for MainActivity. Hides only the navigation bar while the add-on is active and shows it
 * again when it is switched off. A swipe from the bottom edge shows it for a moment.
 */
@Composable
fun HideNavBarEffect() {
    val manager = rememberAddonManager()
    val flow = remember(manager) { manager.isActive(HideNavBarAddon) }
    val active by flow.collectAsStateWithLifecycle(initialValue = false)
    val view = LocalView.current
    val owner = LocalLifecycleOwner.current

    DisposableEffect(active, view, owner) {
        val window = view.context.findActivity()?.window
        if (!active || window == null) {
            onDispose { }
        } else {
            val controller = WindowCompat.getInsetsController(window, view)
            fun hide() {
                controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                controller.hide(WindowInsetsCompat.Type.navigationBars())
            }
            hide()
            // Some devices bring the bar back after a dialog or after the app was in the background.
            val observer =
                LifecycleEventObserver { _, event ->
                    if (event == Lifecycle.Event.ON_RESUME) hide()
                }
            owner.lifecycle.addObserver(observer)
            onDispose {
                owner.lifecycle.removeObserver(observer)
                controller.show(WindowInsetsCompat.Type.navigationBars())
            }
        }
    }
}
