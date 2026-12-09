package me.spica27.spicamusic.core.preferences

import androidx.datastore.preferences.core.booleanPreferencesKey
import kotlinx.coroutines.flow.Flow

/**
 * Stores the add-on switches (master switch + one switch per add-on).
 * Built on top of [PreferencesManager] so no existing key or setting is touched.
 */
class AddonPreferences(
    private val prefs: PreferencesManager,
) {
    /** Master switch: when off, the whole add-on system is disabled. */
    val masterEnabled: Flow<Boolean> = prefs.getBoolean(MASTER_KEY, false)

    suspend fun setMasterEnabled(enabled: Boolean) = prefs.setBoolean(MASTER_KEY, enabled)

    fun isAddonEnabled(
        id: String,
        defaultValue: Boolean = false,
    ): Flow<Boolean> = prefs.getBoolean(booleanPreferencesKey("addon_$id"), defaultValue)

    suspend fun setAddonEnabled(
        id: String,
        enabled: Boolean,
    ) = prefs.setBoolean(booleanPreferencesKey("addon_$id"), enabled)

    private companion object {
        val MASTER_KEY = booleanPreferencesKey("addons_enabled")
    }
}
