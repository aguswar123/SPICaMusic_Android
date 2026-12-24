package me.spica27.spicamusic.addons.colorfulx

import android.content.Context
import android.os.PowerManager

/** Opaque ARGB Int (like 0xFFBA8FB5) to an engine color. */
fun Int.toColorfulXColor() =
    ColorfulXColor(
        r = ((this shr 16) and 0xFF) / 255f,
        g = ((this shr 8) and 0xFF) / 255f,
        b = (this and 0xFF) / 255f,
    )

/**
 * The frame limit to use right now. With "Save power in Battery Saver" on and Battery Saver
 * active, the animation is limited to 15 fps.
 */
fun ColorfulXSettings.effectiveFrameLimit(context: Context): Int {
    if (!batterySaver) return frameLimit
    val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
    return if (pm?.isPowerSaveMode == true) BATTERY_SAVER_FPS else frameLimit
}

private const val BATTERY_SAVER_FPS = 15
