package me.spica27.spicamusic.addons.colorfulx

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ColorfulXArtworkPaletteTest {
    private fun rgb(
        r: Int,
        g: Int,
        b: Int,
    ) = (0xFF shl 24) or (r shl 16) or (g shl 8) or b

    private fun palette(
        pixels: IntArray,
        maxColors: Int = 4,
        sat: Float = 0f,
        bright: Float = 0.6f,
        repeats: Boolean = true,
    ) = ColorfulXArtworkPalette.fromPixels(pixels, maxColors, sat, bright, repeats)

    @Test
    fun twoBigAreasGiveTwoColorsAndBrightnessIsLimited() {
        val px = IntArray(1600) { if (it % 40 < 20) rgb(255, 0, 0) else rgb(0, 0, 255) }
        val result = palette(px)
        assertEquals(8, result.size)
        val reds = result.filter { it.r > it.b }
        val blues = result.filter { it.b > it.r }
        assertTrue(reds.isNotEmpty() && blues.isNotEmpty())
        // saturation is capped at 0.92 and brightness at 0.6, so pure red becomes (0.6, 0.048, 0.048)
        assertEquals(0.6f, reds.first().r, 0.001f)
        assertEquals(0.048f, reds.first().g, 0.002f)
        assertEquals(0.6f, blues.first().b, 0.001f)
    }

    @Test
    fun grayStaysGray() {
        val result = palette(IntArray(1600) { rgb(128, 128, 128) }, sat = 1f)
        assertTrue(result.all { it.r == it.g && it.g == it.b })
        assertEquals(128f / 255f, result.first().r, 0.002f)
    }

    @Test
    fun tinyAreasAreDropped() {
        // 30 of 1600 pixels (under 4%) are green: they must not appear
        val px = IntArray(1600) { if (it < 30) rgb(0, 255, 0) else rgb(255, 0, 0) }
        val result = palette(px)
        assertTrue(result.all { it.g < 0.01f })
    }

    @Test
    fun withoutRepeatsOnlyTheKeptColorsAreReturned() {
        val px = IntArray(1600) { if (it % 40 < 20) rgb(255, 0, 0) else rgb(0, 0, 255) }
        assertEquals(2, palette(px, repeats = false).size)
        assertEquals(1, palette(px, maxColors = 1, repeats = false).size)
    }

    @Test
    fun saturationBoostMakesDullColorsRicher() {
        val dull = IntArray(1600) { rgb(150, 110, 110) }
        val plain = ColorfulXArtworkPalette.hsvOf(palette(dull, sat = 0f).first())[1]
        val boosted = ColorfulXArtworkPalette.hsvOf(palette(dull, sat = 1f).first())[1]
        assertTrue(boosted > plain)
    }
}
