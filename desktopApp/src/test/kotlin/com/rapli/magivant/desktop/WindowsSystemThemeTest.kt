package com.rapli.magivant.desktop

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class WindowsSystemThemeTest {
    @Test
    fun appsUseLightThemeMapsCorrectly() {
        assertEquals(true, parseAppsUseLightTheme(0))
        assertEquals(false, parseAppsUseLightTheme(1))
        assertNull(parseAppsUseLightTheme(null))
        assertNull(parseAppsUseLightTheme(2))
    }

    @Test
    fun dwmAccentColorParsesLittleEndianAbgr() {
        // 0xFF_33_66_CC -> R=0xCC (204), G=0x66 (102), B=0x33 (51)
        val color = parseDwmAccentColorAbgr(0xFF3366CC.toInt())
        assertNotNull(color)
        assertEquals(0xCC / 255f, color!!.red, 0.005f)
        assertEquals(0x66 / 255f, color.green, 0.005f)
        assertEquals(0x33 / 255f, color.blue, 0.005f)
        assertEquals(1f, color.alpha, 0.001f)
        assertNull(parseDwmAccentColorAbgr(null))
    }
}
