package com.rapli.magivant.desktop

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import com.sun.jna.platform.win32.Advapi32Util
import com.sun.jna.platform.win32.WinReg
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext

internal fun parseAppsUseLightTheme(value: Int?): Boolean? = when (value) {
    0 -> true // dark mode
    1 -> false // light mode
    else -> null
}

/**
 * Windows DWM AccentColor registry DWORD is stored as 0xAABBGGRR (ABGR little-endian).
 */
internal fun parseDwmAccentColorAbgr(value: Int?): Color? {
    if (value == null) return null
    val r = value and 0xFF
    val g = (value ushr 8) and 0xFF
    val b = (value ushr 16) and 0xFF
    return Color(red = r, green = g, blue = b, alpha = 255)
}

object WindowsSystemThemeDetector {
    private const val PERSONALIZE_KEY = "Software\\Microsoft\\Windows\\CurrentVersion\\Themes\\Personalize"
    private const val DWM_KEY = "Software\\Microsoft\\Windows\\DWM"

    fun detect(): LinuxSystemAppearance {
        if (!DesktopPlatform.isWindows) return LinuxSystemAppearance()

        val prefersDark = runCatching {
            if (Advapi32Util.registryValueExists(WinReg.HKEY_CURRENT_USER, PERSONALIZE_KEY, "AppsUseLightTheme")) {
                parseAppsUseLightTheme(
                    Advapi32Util.registryGetIntValue(WinReg.HKEY_CURRENT_USER, PERSONALIZE_KEY, "AppsUseLightTheme")
                )
            } else {
                null
            }
        }.getOrNull()

        val accentColor = runCatching {
            when {
                Advapi32Util.registryValueExists(WinReg.HKEY_CURRENT_USER, DWM_KEY, "AccentColor") ->
                    parseDwmAccentColorAbgr(
                        Advapi32Util.registryGetIntValue(WinReg.HKEY_CURRENT_USER, DWM_KEY, "AccentColor")
                    )
                Advapi32Util.registryValueExists(WinReg.HKEY_CURRENT_USER, DWM_KEY, "ColorizationColor") -> {
                    val argb = Advapi32Util.registryGetIntValue(WinReg.HKEY_CURRENT_USER, DWM_KEY, "ColorizationColor")
                    Color(red = (argb ushr 16) and 0xFF, green = (argb ushr 8) and 0xFF, blue = argb and 0xFF, alpha = 255)
                }
                else -> null
            }
        }.getOrNull()

        return LinuxSystemAppearance(
            accent = SystemAccentInfo(
                color = accentColor,
                sourceLabel = if (accentColor != null) "Windows DWM" else "Default"
            ),
            prefersDark = prefersDark
        )
    }
}

@Composable
fun rememberDesktopSystemAppearance(pollIntervalMs: Long = 2500L): LinuxSystemAppearance {
    if (!DesktopPlatform.isWindows) {
        return rememberLinuxSystemAppearance(pollIntervalMs)
    }

    var appearance by remember { mutableStateOf(LinuxSystemAppearance()) }
    LaunchedEffect(pollIntervalMs) {
        while (isActive) {
            val detected = withContext(Dispatchers.IO) {
                WindowsSystemThemeDetector.detect()
            }
            if (detected != appearance) {
                appearance = detected
            }
            delay(pollIntervalMs)
        }
    }
    return appearance
}
