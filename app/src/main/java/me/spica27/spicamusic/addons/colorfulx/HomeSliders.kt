package me.spica27.spicamusic.addons.colorfulx

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.datastore.preferences.core.stringPreferencesKey
import me.spica27.spicamusic.R

/** The home theme's own sliders. Saved per mode, never to an album. A null speed follows the general one. */
internal data class HomeSliders(
    val speed: Float? = null,
    val background: Float = 1f,
    val colors: Float = 1f,
) {
    fun encode() = "${speed ?: ""};$background;$colors"

    companion object {
        val range = 0.1f..1f
        val backgroundRange = 0.1f..2f

        /** Adaptive keeps both brightness values per album. */
        fun albumMode(
            title: String,
            artist: String,
        ) = "album_${artist}_$title"

        fun key(mode: String) = stringPreferencesKey("colorfulx_home_sliders_$mode")

        fun decode(text: String): HomeSliders {
            val parts = text.split(";")
            return HomeSliders(
                speed = parts.getOrNull(0)?.toFloatOrNull()?.coerceIn(ColorfulXLimits.speed),
                background = parts.getOrNull(1)?.toFloatOrNull()?.coerceIn(backgroundRange) ?: 1f,
                colors = parts.getOrNull(2)?.toFloatOrNull()?.coerceIn(range) ?: 1f,
            )
        }
    }
}

@Composable
internal fun HomeSliderRows(
    values: HomeSliders,
    defaultSpeed: Float,
    onChange: (HomeSliders) -> Unit,
) {
    val speed = values.speed ?: defaultSpeed
    BackgroundSlider(
        title = stringResource(R.string.colorfulx_speed),
        subtitle = stringResource(R.string.colorfulx_speed_desc),
        value = speed,
        range = ColorfulXLimits.speed,
        text = "%.2f".format(speed),
    ) { onChange(values.copy(speed = it)) }
    BackgroundSlider(
        title = stringResource(R.string.homelook_background),
        subtitle = stringResource(R.string.homelook_background_desc),
        value = values.background,
        range = HomeSliders.backgroundRange,
        text = "${(values.background * 100).toInt()}%",
    ) { onChange(values.copy(background = it)) }
    BackgroundSlider(
        title = stringResource(R.string.homelook_colors),
        subtitle = stringResource(R.string.homelook_colors_desc),
        value = values.colors,
        range = HomeSliders.range,
        text = "${(values.colors * 100).toInt()}%",
    ) { onChange(values.copy(colors = it)) }
}
