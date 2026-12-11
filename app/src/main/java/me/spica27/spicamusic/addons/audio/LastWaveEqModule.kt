package me.spica27.spicamusic.addons.audio

import android.content.Context
import androidx.datastore.preferences.preferencesDataStore
import com.lastwave.app.data.autoeq.AutoEqCatalog
import com.lastwave.app.data.autoeq.AutoEqController
import com.lastwave.app.data.autoeq.AutoEqTargets
import com.lastwave.app.data.local.EqualizerPreferences
import com.lastwave.app.playback.LoudnessPrefs
import com.lastwave.app.ui.settings.autoeq.AutoEqViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import okhttp3.OkHttpClient
import org.koin.android.ext.koin.androidContext
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

internal val Context.lastWaveEqStore by preferencesDataStore(name = "lastwave_eq")

/** Replaces LastWave's Hilt setup for the ported equalizer code. */
val lastWaveEqModule =
    module {
        single { EqualizerPreferences(androidContext().lastWaveEqStore) }
        single { AutoEqCatalog(androidContext(), OkHttpClient()) }
        single { AutoEqTargets(androidContext()) }
        single { AutoEqController(androidContext(), get(), get()) }
        single { LoudnessPrefs(androidContext(), CoroutineScope(SupervisorJob() + Dispatchers.Default)) }
        viewModel { AutoEqViewModel(get(), get()) }
        viewModel { LastWaveEqViewModel(get()) }
    }
