package me.spica27.spicamusic.addons.core

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import me.spica27.spicamusic.core.preferences.AddonPreferences
import me.spica27.spicamusic.core.preferences.PreferencesManager
import org.koin.compose.koinInject

class AddonManager(
    private val prefs: AddonPreferences,
) {
    /** Master switch of the whole add-on system. */
    val masterEnabled: Flow<Boolean> = prefs.masterEnabled

    suspend fun setMasterEnabled(enabled: Boolean) = prefs.setMasterEnabled(enabled)

    /** The add-on's own switch, ignoring the master switch (used by the add-on list). */
    fun addonSwitch(addon: Addon): Flow<Boolean> = prefs.isAddonEnabled(addon.id, addon.defaultEnabled)

    suspend fun setEnabled(
        addon: Addon,
        enabled: Boolean,
    ) = prefs.setAddonEnabled(addon.id, enabled)

    /** True only when the master switch AND the add-on's own switch are on. Use this to decide behavior. */
    fun isActive(addon: Addon): Flow<Boolean> = combine(masterEnabled, addonSwitch(addon)) { master, own -> master && own }
}

@Composable
fun rememberAddonManager(): AddonManager {
    val prefs = koinInject<PreferencesManager>()
    return remember(prefs) { AddonManager(AddonPreferences(prefs)) }
}
