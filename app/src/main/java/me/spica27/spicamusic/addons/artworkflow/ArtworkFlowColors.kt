// SPDX-License-Identifier: AGPL-3.0-or-later
// Ported from Coda (DesignSystem/ArtworkPalette.swift) and modified in 2026.
package me.spica27.spicamusic.addons.artworkflow

import android.graphics.Bitmap
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import android.graphics.Color as AndroidColor

/** The two colors of the plain gradient shown when the full effect is not drawn. */
internal data class ArtworkFlowColors(
    val primary: Int,
    val secondary: Int,
) {
    companion object {
        val Fallback = ArtworkFlowColors(0xFF292933.toInt(), 0xFF17171F.toInt())

        private const val GRID = 10

        /** Saturation-weighted dominant color of a 10 x 10 version of the cover. */
        fun from(bitmap: Bitmap): ArtworkFlowColors {
            val width = bitmap.width
            val height = bitmap.height
            val pixels = IntArray(width * height)
            bitmap.getPixels(pixels, 0, width, 0, 0, width, height)

            val hsv = FloatArray(3)
            var sinSum = 0.0
            var cosSum = 0.0
            var satSum = 0.0
            var brightSum = 0.0
            var weightSum = 0.0
            for (cellY in 0 until GRID) {
                for (cellX in 0 until GRID) {
                    val left = cellX * width / GRID
                    val top = cellY * height / GRID
                    val right = max(left + 1, (cellX + 1) * width / GRID)
                    val bottom = max(top + 1, (cellY + 1) * height / GRID)
                    var r = 0L
                    var g = 0L
                    var b = 0L
                    var a = 0L
                    for (y in top until bottom) {
                        for (x in left until right) {
                            val pixel = pixels[y * width + x]
                            val alpha = AndroidColor.alpha(pixel)
                            r += AndroidColor.red(pixel) * alpha / 255
                            g += AndroidColor.green(pixel) * alpha / 255
                            b += AndroidColor.blue(pixel) * alpha / 255
                            a += alpha
                        }
                    }
                    val count = (right - left) * (bottom - top)
                    if (a / count <= 25) continue
                    AndroidColor.RGBToHSV((r / count).toInt(), (g / count).toInt(), (b / count).toInt(), hsv)
                    val saturation = hsv[1].toDouble()
                    val brightness = hsv[2].toDouble()
                    // Vivid, mid-brightness areas count the most.
                    val weight = max(saturation * (1 - abs(brightness - 0.55)), 0.01)
                    val angle = hsv[0] / 360.0 * 2 * PI
                    sinSum += sin(angle) * weight
                    cosSum += cos(angle) * weight
                    satSum += saturation * weight
                    brightSum += brightness * weight
                    weightSum += weight
                }
            }
            if (weightSum == 0.0) return Fallback

            var hue = atan2(sinSum, cosSum) / (2 * PI)
            if (hue < 0) hue += 1.0
            val saturation = min(satSum / weightSum * 1.15, 0.72)
            val brightness = brightSum / weightSum
            return ArtworkFlowColors(
                primary = color(hue, saturation, brightness.coerceIn(0.32, 0.5)),
                secondary = color((hue + 0.06) % 1.0, min(saturation * 1.1, 0.8), (brightness * 0.5).coerceIn(0.12, 0.26)),
            )
        }

        private fun color(
            hue: Double,
            saturation: Double,
            brightness: Double,
        ): Int = AndroidColor.HSVToColor(floatArrayOf((hue * 360).toFloat(), saturation.toFloat(), brightness.toFloat()))
    }
}
