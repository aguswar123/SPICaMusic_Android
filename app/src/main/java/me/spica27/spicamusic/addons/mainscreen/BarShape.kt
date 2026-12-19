package me.spica27.spicamusic.addons.mainscreen

import me.spica27.spicamusic.addons.core.collectWarm
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.datastore.preferences.core.stringPreferencesKey
import com.kyant.shapes.RoundedCornerStyle
import com.kyant.shapes.RoundedRectangle
import me.spica27.spicamusic.core.preferences.PreferencesManager
import org.koin.compose.koinInject

/** Corner style shared by the mini player and the bottom bar. */
internal val CornerStyleKey = stringPreferencesKey("bottom_bar_corner_style")

internal const val CornerContinuous = "continuous"
internal const val CornerCircular = "circular"
internal const val CornerSquircle = "squircle"

@Composable
internal fun rememberCornerStyle(): String {
    val prefs = koinInject<PreferencesManager>()
    val style by prefs.getString(CornerStyleKey, CornerContinuous).collectWarm(CornerStyleKey.name, CornerContinuous)
    return style
}

/**
 * Continuous = Shapes library (G2 curve), Circular = normal rounded corners,
 * Squircle = the older [SquircleShape] (uses [smooth]).
 */
internal fun cornerShape(
    style: String,
    radius: Dp,
    smooth: Float,
): Shape =
    when (style) {
        CornerCircular -> RoundedRectangle(radius, RoundedCornerStyle.Circular)
        CornerSquircle -> SquircleShape(radius, smooth)
        else -> RoundedRectangle(radius, RoundedCornerStyle.Continuous)
    }

/**
 * Glass lens effects only accept rounded rectangles, so the custom squircle
 * falls back to the continuous corner while glass is drawn.
 */
internal fun glassSafeShape(
    style: String,
    radius: Dp,
    smooth: Float,
): Shape = cornerShape(if (style == CornerSquircle) CornerContinuous else style, radius, smooth)
