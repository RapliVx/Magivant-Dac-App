package com.rapli.magivant.desktop

import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.materialkolor.ktx.animateColorScheme
import com.materialkolor.rememberDynamicColorScheme
import java.util.prefs.Preferences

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

val defaultDesktopKeyColor: Int = Blue.toArgb()

data class DesktopThemeSettings(
    val colorMode: ColorMode = ColorMode.SYSTEM,
    val keyColor: Int = defaultDesktopKeyColor
)

object DesktopThemePreferences {
    private const val KEY_COLOR_MODE = "color_mode"
    private const val KEY_SEED_COLOR = "key_color"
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
        val rawKeyColor = prefs.getInt(KEY_SEED_COLOR, defaultDesktopKeyColor)
        val keyColor = if (rawKeyColor == 0) defaultDesktopKeyColor else rawKeyColor
        return DesktopThemeSettings(colorMode = colorMode, keyColor = keyColor)
    }

    fun saveColorMode(prefs: Preferences, mode: ColorMode) {
        prefs.putInt(KEY_COLOR_MODE, mode.value)
        prefs.putBoolean(LEGACY_DARK_THEME, mode == ColorMode.DARK || mode == ColorMode.DARKAMOLED)
    }

    fun saveKeyColor(prefs: Preferences, colorArgb: Int) {
        prefs.putInt(KEY_SEED_COLOR, if (colorArgb == 0) defaultDesktopKeyColor else colorArgb)
    }
}

data class DesktopThemeMeta(
    val isDark: Boolean,
    val isAmoled: Boolean
)

val LocalDesktopThemeMeta = staticCompositionLocalOf {
    DesktopThemeMeta(isDark = false, isAmoled = false)
}

@Composable
fun MagivantDesktopTheme(
    themeSettings: DesktopThemeSettings,
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val isDark = themeSettings.colorMode.getDarkThemeValue(systemDark)
    val isAmoled = themeSettings.colorMode == ColorMode.DARKAMOLED

    val colorScheme = rememberDynamicColorScheme(
        seedColor = Color(themeSettings.keyColor),
        isDark = isDark,
        isAmoled = isAmoled
    )
    val animatedColorScheme = animateColorScheme(
        colorScheme = colorScheme,
        animationSpec = { tween(durationMillis = 300) }
    )

    CompositionLocalProvider(
        LocalDesktopThemeMeta provides DesktopThemeMeta(isDark = isDark, isAmoled = isAmoled)
    ) {
        MaterialTheme(
            colorScheme = animatedColorScheme,
            content = content
        )
    }
}
