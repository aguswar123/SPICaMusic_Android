package com.lastwave.app.playback

// From LastWave 5.3.0 LoudnessPrefs.kt (GPL-3.0-only)
data class LoudnessSettings(
    val mode: LoudnessMode = LoudnessMode.OFF,
    val preampDb: Float = 0f,
)
