package me.spica27.spicamusic.addons.ai

import kotlinx.coroutines.flow.MutableStateFlow

/** What happened in the latest mix. Written by AutoMixController, shown by the Test screen. */
internal data class AutoMixReport(
    val state: State = State.IDLE,
    val outgoingId: String = "",
    val incomingId: String = "",
    val plan: AutoMixPlan? = null,
    val startDelayMs: Long? = null,
    val error: String? = null,
    val bassSwap: Boolean? = null,
) {
    enum class State { IDLE, PREPARING, MIXING, DONE, FAILED, CANCELLED }

    companion object {
        val latest = MutableStateFlow(AutoMixReport())
    }
}
