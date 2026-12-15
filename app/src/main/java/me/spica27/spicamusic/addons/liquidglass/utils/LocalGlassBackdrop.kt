package me.spica27.spicamusic.addons.liquidglass.utils

import androidx.compose.runtime.staticCompositionLocalOf
import com.kyant.backdrop.Backdrop

/** The picture behind the glass buttons of a screen. Null when the screen provides none. */
val LocalGlassBackdrop = staticCompositionLocalOf<Backdrop?> { null }
