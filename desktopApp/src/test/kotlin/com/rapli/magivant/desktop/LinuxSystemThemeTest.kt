package com.rapli.magivant.desktop

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LinuxSystemThemeTest {
    @Test
    fun parsesPortalAccentTuple() {
        val color = LinuxSystemThemeDetector.parsePortalAccentColor("(<<(0.5, 0.25, 1.0)>>)")
        assertEquals(Color(128, 64, 255), color)
        assertNull(LinuxSystemThemeDetector.parsePortalAccentColor("Error: NotFound"))
    }

    @Test
    fun parsesPortalColorScheme() {
        assertEquals(true, LinuxSystemThemeDetector.parsePortalColorScheme("(<<uint32 1>>,)"))
        assertEquals(false, LinuxSystemThemeDetector.parsePortalColorScheme("(<<uint32 2>>,)"))
        assertNull(LinuxSystemThemeDetector.parsePortalColorScheme("(<<uint32 0>>,)"))
    }

    @Test
    fun parsesGtkCssAccentPreferringLightMediaBlock() {
        val matugenGtk4 = """
            @media (prefers-color-scheme: light) {
                @define-color accent_color #6a548d;
                @define-color accent_bg_color #6a548d;
            }
            @media (prefers-color-scheme: dark) {
                @define-color accent_color #d5bbfc;
                @define-color accent_bg_color #d5bbfc;
            }
        """.trimIndent()
        assertEquals(Color(0xFF6A548D), LinuxSystemThemeDetector.parseGtkCssAccent(matugenGtk4))

        val gtk3 = "@define-color accent_bg_color #d5bbfc;"
        assertEquals(Color(0xFFD5BBFC), LinuxSystemThemeDetector.parseGtkCssAccent(gtk3))

        val rgbCss = "@define-color accent_bg_color rgb(100, 150, 200);"
        assertEquals(Color(100, 150, 200), LinuxSystemThemeDetector.parseGtkCssAccent(rgbCss))
    }

    @Test
    fun parsesKdeGlobalsAccentPriority() {
        val withSelectionOnly = """
            [Colors:Selection]
            BackgroundNormal=#cabafc
        """.trimIndent()
        assertEquals(Color(0xFFCABAFC), LinuxSystemThemeDetector.parseKdeGlobalsAccent(withSelectionOnly))

        val withCustomAccent = """
            [Colors:Selection]
            BackgroundNormal=#cabafc
            [General]
            LastUsedCustomAccentColor=184,117,220
        """.trimIndent()
        assertEquals(Color(184, 117, 220), LinuxSystemThemeDetector.parseKdeGlobalsAccent(withCustomAccent))

        val withAccentColor = """
            [General]
            LastUsedCustomAccentColor=184,117,220
            AccentColor=52,168,83
        """.trimIndent()
        assertEquals(Color(52, 168, 83), LinuxSystemThemeDetector.parseKdeGlobalsAccent(withAccentColor))
    }

    @Test
    fun parsesGnomeAccentNamesAndPywalJson() {
        assertEquals(Color(0xFF9141AC), LinuxSystemThemeDetector.parseGnomeAccentName("'purple'"))
        assertEquals(Color(0xFF2190A4), LinuxSystemThemeDetector.parseGnomeAccentName("teal"))
        assertNull(LinuxSystemThemeDetector.parseGnomeAccentName("'unknown'"))

        val pywal = """
            {
              "colors": {
                "color1": "#aa3344",
                "color4": "#3366cc"
              }
            }
        """.trimIndent()
        assertEquals(Color(0xFF3366CC), LinuxSystemThemeDetector.parsePywalColorsJson(pywal))
        assertFalse(pywal.isEmpty())
        assertTrue(LinuxSystemThemeDetector.parsePywalColorsJson("{}") == null)
    }

    @Test
    fun parsesGtkSettingsKdeGlobalsAndGnomePrefersDark() {
        val gtkDark = """
            [Settings]
            gtk-application-prefer-dark-theme=1
        """.trimIndent()
        assertEquals(true, LinuxSystemThemeDetector.parseGtkSettingsPrefersDark(gtkDark))

        val gtkThemeDark = """
            [Settings]
            gtk-application-prefer-dark-theme=0
            gtk-theme-name=Adwaita-dark
        """.trimIndent()
        assertEquals(true, LinuxSystemThemeDetector.parseGtkSettingsPrefersDark(gtkThemeDark))

        val gtkLight = """
            [Settings]
            gtk-application-prefer-dark-theme=false
            gtk-theme-name=Adwaita
        """.trimIndent()
        assertEquals(false, LinuxSystemThemeDetector.parseGtkSettingsPrefersDark(gtkLight))

        val kdeDark = """
            [Colors:Window]
            BackgroundNormal=30,30,46
        """.trimIndent()
        assertEquals(true, LinuxSystemThemeDetector.parseKdeGlobalsPrefersDark(kdeDark))

        val kdeLight = """
            [Colors:Window]
            BackgroundNormal=239,240,241
        """.trimIndent()
        assertEquals(false, LinuxSystemThemeDetector.parseKdeGlobalsPrefersDark(kdeLight))

        assertEquals(true, LinuxSystemThemeDetector.parseGnomeColorScheme("'prefer-dark'"))
        assertEquals(false, LinuxSystemThemeDetector.parseGnomeColorScheme("'prefer-light'"))
        assertNull(LinuxSystemThemeDetector.parseGnomeColorScheme("'default'"))
    }
}
