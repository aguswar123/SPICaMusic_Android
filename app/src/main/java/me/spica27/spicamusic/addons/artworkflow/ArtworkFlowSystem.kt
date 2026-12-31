// SPDX-License-Identifier: AGPL-3.0-or-later
package me.spica27.spicamusic.addons.artworkflow

import android.app.UiModeManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.database.ContentObserver
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.provider.Settings
import androidx.annotation.RequiresApi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext

/** True when animations are removed in the phone's settings (Coda's Reduce Motion). */
@Composable
internal fun rememberAnimationsOff(): Boolean {
    val context = LocalContext.current

    fun read() = Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    var off by remember { mutableStateOf(read()) }
    DisposableEffect(context) {
        val observer =
            object : ContentObserver(Handler(Looper.getMainLooper())) {
                override fun onChange(selfChange: Boolean) {
                    off = read()
                }
            }
        context.contentResolver.registerContentObserver(
            Settings.Global.getUriFor(Settings.Global.ANIMATOR_DURATION_SCALE),
            false,
            observer,
        )
        off = read()
        onDispose { context.contentResolver.unregisterContentObserver(observer) }
    }
    return off
}

/** True while Battery Saver is on. */
@RequiresApi(Build.VERSION_CODES.TIRAMISU)
@Composable
internal fun rememberPowerSave(): Boolean {
    val context = LocalContext.current
    val power = remember(context) { context.getSystemService(PowerManager::class.java) }
    var saving by remember { mutableStateOf(power.isPowerSaveMode) }
    DisposableEffect(context) {
        val receiver =
            object : BroadcastReceiver() {
                override fun onReceive(
                    received: Context,
                    intent: Intent,
                ) {
                    saving = power.isPowerSaveMode
                }
            }
        context.registerReceiver(
            receiver,
            IntentFilter(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED),
            Context.RECEIVER_NOT_EXPORTED,
        )
        saving = power.isPowerSaveMode
        onDispose { context.unregisterReceiver(receiver) }
    }
    return saving
}

/** True when the phone asks for more contrast. Android offers this from version 14. */
@Composable
internal fun rememberHighContrast(): Boolean =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) contrastFromSystem() else false

@RequiresApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
@Composable
private fun contrastFromSystem(): Boolean {
    val context = LocalContext.current
    val uiMode = remember(context) { context.getSystemService(UiModeManager::class.java) }
    var high by remember { mutableStateOf(uiMode.contrast > 0f) }
    DisposableEffect(context) {
        val listener = UiModeManager.ContrastChangeListener { high = it > 0f }
        uiMode.addContrastChangeListener(context.mainExecutor, listener)
        high = uiMode.contrast > 0f
        onDispose { uiMode.removeContrastChangeListener(listener) }
    }
    return high
}
