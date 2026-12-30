package com.rapli.magivant.desktop

import androidx.compose.ui.graphics.toArgb
import com.rapli.magivant.i18n.AppLanguage
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.util.UUID
import java.util.prefs.Preferences

class DesktopThemeTest {
    private lateinit var prefs: Preferences

    @Before
    fun setUp() {
        prefs = Preferences.userRoot().node("com/rapli/magivant-dac-theme-test-${UUID.randomUUID()}")
    }

    @After
    fun tearDown() {
        runCatching { prefs.removeNode() }
    }

    @Test
    fun colorModeMappingAndDarkThemeResolution() {
        assertEquals(ColorMode.SYSTEM, ColorMode.fromValue(3))
        assertEquals(ColorMode.LIGHT, ColorMode.fromValue(4))
        assertEquals(ColorMode.DARK, ColorMode.fromValue(5))
        assertEquals(ColorMode.DARKAMOLED, ColorMode.fromValue(6))
        assertEquals(ColorMode.SYSTEM, ColorMode.fromValue(99))

        assertTrue(ColorMode.SYSTEM.getDarkThemeValue(true))
        assertFalse(ColorMode.SYSTEM.getDarkThemeValue(false))
        assertFalse(ColorMode.LIGHT.getDarkThemeValue(true))
        assertTrue(ColorMode.DARK.getDarkThemeValue(false))
        assertTrue(ColorMode.DARKAMOLED.getDarkThemeValue(false))
    }

    @Test
    fun keyColorOptionsMatchesAndroidPaletteCountAndUniqueColors() {
        assertEquals(15, keyColorOptions.size)
        assertEquals(15, keyColorOptions.map { it.color.toArgb() }.toSet().size)
        assertTrue(keyColorOptions.any { it.name == "Blue" && it.color == Blue })
        assertTrue(keyColorOptions.any { it.name == "Sakura" && it.color == Sakura })
    }

    @Test
    fun preferencesPersistColorModeAndKeyColor() {
        assertEquals(DYNAMIC_KEY_COLOR, DesktopThemePreferences.load(prefs).keyColor)

        DesktopThemePreferences.saveColorMode(prefs, ColorMode.DARKAMOLED)
        DesktopThemePreferences.saveKeyColor(prefs, Sakura.toArgb())

        val loaded = DesktopThemePreferences.load(prefs)
        assertEquals(ColorMode.DARKAMOLED, loaded.colorMode)
        assertEquals(Sakura.toArgb(), loaded.keyColor)

        DesktopThemePreferences.saveKeyColor(prefs, DYNAMIC_KEY_COLOR)
        assertEquals(DYNAMIC_KEY_COLOR, DesktopThemePreferences.load(prefs).keyColor)
    }

    @Test
    fun preferencesMigrateLegacyDarkThemeBooleanWhenColorModeUnset() {
        assertEquals(ColorMode.SYSTEM, DesktopThemePreferences.load(prefs).colorMode)

        prefs.putBoolean("dark_theme", true)
        assertEquals(ColorMode.DARK, DesktopThemePreferences.load(prefs).colorMode)

        prefs.putBoolean("dark_theme", false)
        assertEquals(ColorMode.LIGHT, DesktopThemePreferences.load(prefs).colorMode)
    }

    @Test
    fun quickToggleSwitchesStrictlyBetweenLightAndDarkNeverAmoled() {
        assertEquals(ColorMode.LIGHT, toggleLightDarkMode(isCurrentlyDark = true))
        assertEquals(ColorMode.DARK, toggleLightDarkMode(isCurrentlyDark = false))
    }

    @Test
    fun preferencesPersistAppLanguageSelection() {
        assertEquals(AppLanguage.SYSTEM, DesktopThemePreferences.load(prefs).language)

        DesktopThemePreferences.saveLanguage(prefs, AppLanguage.INDONESIAN)
        assertEquals(AppLanguage.INDONESIAN, DesktopThemePreferences.load(prefs).language)

        DesktopThemePreferences.saveLanguage(prefs, AppLanguage.ENGLISH)
        assertEquals(AppLanguage.ENGLISH, DesktopThemePreferences.load(prefs).language)

        DesktopThemePreferences.saveLanguage(prefs, AppLanguage.SYSTEM)
        assertEquals(AppLanguage.SYSTEM, DesktopThemePreferences.load(prefs).language)
    }
}
