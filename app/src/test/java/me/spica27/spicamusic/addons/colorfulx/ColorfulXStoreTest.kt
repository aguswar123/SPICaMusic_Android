package me.spica27.spicamusic.addons.colorfulx

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ColorfulXStoreTest {
    @Test
    fun customColorsRoundTrip() {
        val colors = listOf(0xFFBA8FB5.toInt(), 0xFF000000.toInt(), 0xFFFFFFFF.toInt())
        val text = ColorfulXStore.encode(colors)
        assertEquals("ba8fb5,000000,ffffff", text)
        assertEquals(colors, ColorfulXStore.decode(text))
    }

    @Test
    fun brokenOrTooShortTextGivesNull() {
        assertNull(ColorfulXStore.decode("zz,11"))
        assertNull(ColorfulXStore.decode("ffffff"))
        assertNull(ColorfulXStore.decode(""))
    }

    @Test
    fun singleColorRoundTrip() {
        assertEquals("", ColorfulXStore.encodeColor(null))
        assertNull(ColorfulXStore.decodeColor(""))
        assertEquals(0xFF123456.toInt(), ColorfulXStore.decodeColor(ColorfulXStore.encodeColor(0xFF123456.toInt())))
    }
}
