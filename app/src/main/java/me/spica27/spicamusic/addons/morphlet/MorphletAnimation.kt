/*
 * Kotlin / Compose port of Morphlet (https://github.com/rit3zh/morphlet).
 * Copyright (c) 2026 rit3zh. MIT License, see NOTICE.md.
 */
package me.spica27.spicamusic.addons.morphlet

import androidx.annotation.StringRes
import androidx.datastore.preferences.core.stringPreferencesKey
import me.spica27.spicamusic.R

internal val MorphletPresetKey = stringPreferencesKey("morphlet_preset")

/** Response and damping fraction of one spring. */
internal data class MorphletResponse(
    val response: Float,
    val dampingFraction: Float,
) {
    fun toConfig() = MorphletSpringConfig.fromResponse(response, dampingFraction)
}

/** The six springs of a tray. Later patches use morph, layout, content and drag. */
internal data class MorphletAnimation(
    val present: MorphletSpringConfig,
    val dismiss: MorphletSpringConfig,
    val morph: MorphletSpringConfig,
    val layout: MorphletSpringConfig,
    val content: MorphletSpringConfig,
    val drag: MorphletSpringConfig,
)

internal enum class MorphletPreset(
    val id: String,
    @StringRes val label: Int,
) {
    Default("default", R.string.morphlet_preset_default),
    Smooth("smooth", R.string.morphlet_preset_smooth),
    Snappy("snappy", R.string.morphlet_preset_snappy),
    Bouncy("bouncy", R.string.morphlet_preset_bouncy),
    ;

    /** [duration] only matters for the default preset, as in Morphlet. */
    fun animation(duration: Float = MorphletDefaults.DURATION): MorphletAnimation =
        when (this) {
            Default ->
                table(0.4f to 0.75f, 0.35f to 1f, 0.5f to 0.86f, duration * 1.2f to 0.8f, duration to 0.7f, 0.3f to 0.7f)
            Smooth ->
                table(0.5f to 1f, 0.4f to 1f, 0.55f to 1f, 0.45f to 1f, 0.4f to 1f, 0.35f to 1f)
            Snappy ->
                table(0.3f to 0.85f, 0.28f to 1f, 0.38f to 0.9f, 0.3f to 0.9f, 0.22f to 0.85f, 0.25f to 0.8f)
            Bouncy ->
                table(0.45f to 0.62f, 0.35f to 0.9f, 0.55f to 0.68f, 0.4f to 0.65f, 0.32f to 0.6f, 0.35f to 0.55f)
        }

    private fun table(
        present: Pair<Float, Float>,
        dismiss: Pair<Float, Float>,
        morph: Pair<Float, Float>,
        layout: Pair<Float, Float>,
        content: Pair<Float, Float>,
        drag: Pair<Float, Float>,
    ): MorphletAnimation {
        fun Pair<Float, Float>.config() = MorphletResponse(first, second).toConfig()
        return MorphletAnimation(
            present.config(),
            dismiss.config(),
            morph.config(),
            layout.config(),
            content.config(),
            drag.config(),
        )
    }

    companion object {
        fun of(id: String) = entries.firstOrNull { it.id == id } ?: Default
    }
}

/** Morphlet's default values (dp unless noted). */
internal object MorphletDefaults {
    const val DURATION = 0.25f
    const val CORNER_RADIUS = 32f
    const val CORNER_SMOOTHING = 0.6f
    const val HORIZONTAL_INSET = 16f
    const val BOTTOM_OFFSET = 16f
    const val TOP_INSET = 12f
    const val MAX_WIDTH = 480f
    const val BACKDROP_OPACITY = 0.3f
}
