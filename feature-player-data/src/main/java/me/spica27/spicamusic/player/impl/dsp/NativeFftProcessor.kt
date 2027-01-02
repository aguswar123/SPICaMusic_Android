package me.spica27.spicamusic.player.impl.dsp

import androidx.media3.common.util.UnstableApi
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.launch
import me.spica27.spicamusic.dsp.NativeDspEngine
import me.spica27.spicamusic.player.api.IFFTProcessor

/**
 * 将原生引擎的异步频谱分析能力适配为 [IFFTProcessor]。
 * PCM 只由音频输出层送入引擎，频谱片段也只在其 PCM 边界重置，这里不提供额外入口。
 *
 * With AutoMix there is one engine per player. Only the active one analyzes, and its results
 * are passed on, so the screens keep the same flows after the players swap.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@UnstableApi
class NativeFftProcessor(
    private val engines: List<NativeDspEngine>,
) : IFFTProcessor {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val active = MutableStateFlow(0)
    private var playing = false

    private val _bands = MutableStateFlow(engines[0].bands.value)
    private val _generation = MutableStateFlow(0L)
    private val _isEnabled = MutableStateFlow(false)

    override val bands: StateFlow<FloatArray> = _bands
    override val generation: StateFlow<Long> = _generation
    override val isEnabled: StateFlow<Boolean> = _isEnabled

    init {
        scope.launch {
            var last: Pair<Int, Long>? = null
            var count = 0L
            active
                .flatMapLatest { index ->
                    combine(engines[index].spectrumGeneration, engines[index].bands) { generation, bands ->
                        (index to generation) to bands
                    }
                }.collect { (key, bands) ->
                    _bands.value = bands
                    if (key != last) {
                        last = key
                        _generation.value = ++count
                    }
                }
        }
    }

    @Synchronized
    override fun enable() {
        _isEnabled.value = true
        engines[active.value].enableFft()
    }

    @Synchronized
    override fun disable() {
        _isEnabled.value = false
        engines.forEach { it.disableFft() }
    }

    @Synchronized
    fun setPlaybackActive(active: Boolean) {
        playing = active
        engines[this.active.value].setPlaybackActive(active)
    }

    @Synchronized
    fun setActive(index: Int) {
        if (index == active.value) return
        val old = engines[active.value]
        old.disableFft()
        old.setPlaybackActive(false)
        engines[index].setPlaybackActive(playing)
        if (_isEnabled.value) engines[index].enableFft()
        active.value = index
    }

    fun release() {
        scope.cancel()
        engines.forEach { it.close() }
    }
}
