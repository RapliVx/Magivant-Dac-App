package com.rapli.magivant.desktop

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import com.materialkolor.ktx.animateColorScheme
import com.materialkolor.rememberDynamicColorScheme
import com.rapli.magivant.i18n.AppLanguage
import java.util.prefs.Preferences

const val DYNAMIC_KEY_COLOR: Int = 0

enum class ColorMode(val value: Int, val label: String) {
    SYSTEM(3, "System"),
    LIGHT(4, "Light"),
    DARK(5, "Dark"),
    DARKAMOLED(6, "AMOLED");

    fun getDarkThemeValue(systemDarkTheme: Boolean): Boolean = when (this) {
        SYSTEM -> systemDarkTheme
        LIGHT -> false
        DARK -> true
        DARKAMOLED -> true
    }

    companion object {
        fun fromValue(value: Int): ColorMode = when (value) {
            3 -> SYSTEM
            4 -> LIGHT
            5 -> DARK
            6 -> DARKAMOLED
            else -> SYSTEM
        }
    }
}

val Blue = Color(0xFF1A73E8)
val Red = Color(0xFFEA4335)
val Green = Color(0xFF34A853)
val Purple = Color(0xFF9333EA)
val Orange = Color(0xFFFB8C00)
val Teal = Color(0xFF009688)
val Pink = Color(0xFFE91E63)
val Sakura = Color(0xFFFF9CA8)
val Indigo = Color(0xFF3F51B5)
val Cyan = Color(0xFF00BCD4)
val Amber = Color(0xFFFFC107)
val DeepPurple = Color(0xFF673AB7)
val Brown = Color(0xFF795548)
val Yellow = Color(0xFFFFEB3B)
val BlueGrey = Color(0xFF607D8B)

data class KeyColorOption(
    val name: String,
    val color: Color
)

val keyColorOptions = listOf(
    KeyColorOption("Blue", Blue),
    KeyColorOption("Red", Red),
    KeyColorOption("Green", Green),
    KeyColorOption("Purple", Purple),
    KeyColorOption("Orange", Orange),
    KeyColorOption("Teal", Teal),
    KeyColorOption("Pink", Pink),
    KeyColorOption("Sakura", Sakura),
    KeyColorOption("Indigo", Indigo),
    KeyColorOption("Cyan", Cyan),
    KeyColorOption("Amber", Amber),
    KeyColorOption("Deep Purple", DeepPurple),
    KeyColorOption("Brown", Brown),
    KeyColorOption("Yellow", Yellow),
    KeyColorOption("Blue Grey", BlueGrey)
)

val fallbackDesktopSeedColor: Color = Blue

fun toggleLightDarkMode(isCurrentlyDark: Boolean): ColorMode =
    if (isCurrentlyDark) ColorMode.LIGHT else ColorMode.DARK

data class DesktopThemeSettings(
    val colorMode: ColorMode = ColorMode.SYSTEM,
    val keyColor: Int = DYNAMIC_KEY_COLOR,
    val language: AppLanguage = AppLanguage.SYSTEM
)

object DesktopThemePreferences {
    private const val KEY_COLOR_MODE = "color_mode"
    private const val KEY_SEED_COLOR = "key_color"
    private const val KEY_APP_LANGUAGE = "app_language"
    private const val LEGACY_DARK_THEME = "dark_theme"

    fun load(prefs: Preferences): DesktopThemeSettings {
        val rawMode = prefs.getInt(KEY_COLOR_MODE, -1)
        val colorMode = if (rawMode != -1) {
            ColorMode.fromValue(rawMode)
        } else if (prefs.get(LEGACY_DARK_THEME, null) != null) {
            if (prefs.getBoolean(LEGACY_DARK_THEME, true)) ColorMode.DARK else ColorMode.LIGHT
        } else {
            ColorMode.SYSTEM
        }
        val keyColor = prefs.getInt(KEY_SEED_COLOR, DYNAMIC_KEY_COLOR)
        val language = AppLanguage.fromTag(prefs.get(KEY_APP_LANGUAGE, AppLanguage.SYSTEM.tag))
        return DesktopThemeSettings(colorMode = colorMode, keyColor = keyColor, language = language)
    }

    fun saveColorMode(prefs: Preferences, mode: ColorMode) {
        prefs.putInt(KEY_COLOR_MODE, mode.value)
        prefs.putBoolean(LEGACY_DARK_THEME, mode == ColorMode.DARK || mode == ColorMode.DARKAMOLED)
    }

    fun saveKeyColor(prefs: Preferences, colorArgb: Int) {
        prefs.putInt(KEY_SEED_COLOR, colorArgb)
    }

    fun saveLanguage(prefs: Preferences, language: AppLanguage) {
        prefs.put(KEY_APP_LANGUAGE, language.tag)
    }
}

data class DesktopThemeMeta(
    val isDark: Boolean,
    val isAmoled: Boolean,
    val systemDark: Boolean = false,
    val systemAccent: SystemAccentInfo = SystemAccentInfo(null, "Default")
)

val LocalDesktopThemeMeta = staticCompositionLocalOf {
    DesktopThemeMeta(isDark = false, isAmoled = false)
}

@Composable
fun MagivantDesktopTheme(
    themeSettings: DesktopThemeSettings,
    content: @Composable () -> Unit
) {
    val systemAppearance = rememberDesktopSystemAppearance()
    val effectiveSystemDark = systemAppearance.prefersDark ?: isSystemInDarkTheme()
    val isDark = themeSettings.colorMode.getDarkThemeValue(effectiveSystemDark)
    val isAmoled = themeSettings.colorMode == ColorMode.DARKAMOLED

    val seedColor = if (themeSettings.keyColor == DYNAMIC_KEY_COLOR) {
        systemAppearance.accent.color ?: fallbackDesktopSeedColor
    } else {
        Color(themeSettings.keyColor)
    }

    val colorScheme = rememberDynamicColorScheme(
        seedColor = seedColor,
        isDark = isDark,
        isAmoled = isAmoled
    )
    val animatedColorScheme = animateColorScheme(
        colorScheme = colorScheme,
        animationSpec = { DesktopMotion.slowEffectsSpec() }
    )

    val systemLocales = remember { resolveDesktopDisplayLocales() }
    val strings = remember(themeSettings.language, systemLocales) {
        DesktopStringLoader.load(themeSettings.language, systemLocales)
    }

    CompositionLocalProvider(
        LocalDesktopThemeMeta provides DesktopThemeMeta(
            isDark = isDark,
            isAmoled = isAmoled,
            systemDark = effectiveSystemDark,
            systemAccent = systemAppearance.accent
        ),
        LocalDesktopStrings provides strings
    ) {
        MaterialTheme(
            colorScheme = animatedColorScheme,
            content = content
        )
    }
}
