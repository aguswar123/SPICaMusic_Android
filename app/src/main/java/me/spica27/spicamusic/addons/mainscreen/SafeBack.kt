package me.spica27.spicamusic.addons.mainscreen

import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember

/**
 * A back action that only goes back inside the app (closes a dialog, leaves a screen, leaves search).
 * When nothing can go back it does nothing, so it never closes the app like the system back does.
 */
@Composable
internal fun rememberSafeBack(): () -> Unit {
    val dispatcher = LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher
    return remember(dispatcher) {
        {
            if (dispatcher != null && dispatcher.hasEnabledCallbacks()) dispatcher.onBackPressed()
        }
    }
}
