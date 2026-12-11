package me.spica27.spicamusic.addons.audio

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val CLARITY_PRESET = intPreferencesKey("lw_clarity_preset")

fun Context.clarityPreset(): Flow<Int> = lastWaveEqStore.data.map { it[CLARITY_PRESET] ?: 0 }

suspend fun Context.setClarityPreset(index: Int) {
    lastWaveEqStore.edit { it[CLARITY_PRESET] = index }
}
