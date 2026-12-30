package com.rapli.magivant.desktop

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import java.awt.Dimension
import java.util.prefs.Preferences
import javax.imageio.ImageIO

fun main() = application {
    val controller = remember { DesktopDacController() }
    val settings = remember { Preferences.userRoot().node("com/rapli/magivant-dac") }
    var themeSettings by remember { mutableStateOf(DesktopThemePreferences.load(settings)) }
    var lastDarkMode by remember {
        mutableStateOf(
            if (themeSettings.colorMode == ColorMode.DARKAMOLED) ColorMode.DARKAMOLED else ColorMode.DARK
        )
    }
    var currentPage by remember { mutableStateOf(DesktopPage.DAC) }
    val appIcon = remember { loadWindowIcon() }

    DisposableEffect(controller) {
        onDispose { controller.close() }
    }

    Window(
        onCloseRequest = ::exitApplication,
        title = "Magivant DAC",
        icon = appIcon,
        state = rememberWindowState(width = 1280.dp, height = 820.dp),
        onPreviewKeyEvent = { event ->
            if (event.type != KeyEventType.KeyDown) return@Window false
            when {
                event.isCtrlPressed && event.key == Key.One -> {
                    currentPage = DesktopPage.DAC
                    true
                }
                event.isCtrlPressed && event.key == Key.Two -> {
                    currentPage = DesktopPage.PRESETS
                    true
                }
                event.isCtrlPressed && event.key == Key.Three -> {
                    currentPage = DesktopPage.SETTINGS
                    true
                }
                event.isCtrlPressed && event.key == Key.R -> {
                    if (controller.uiState.value.hasDeviceState) {
                        controller.refresh()
                        true
                    } else {
                        false
                    }
                }
                event.key == Key.Escape && controller.uiState.value.errorMessage != null -> {
                    controller.clearError()
                    true
                }
                else -> false
            }
        }
    ) {
        LaunchedEffect(window) {
            window.minimumSize = Dimension(860, 620)
        }

        val systemDark = isSystemInDarkTheme()
        MagivantDesktopTheme(themeSettings = themeSettings) {
            DesktopApp(
                controller = controller,
                page = currentPage,
                onPageSelected = { currentPage = it },
                themeSettings = themeSettings,
                onUpdateColorMode = { mode ->
                    if (mode == ColorMode.DARK || mode == ColorMode.DARKAMOLED) {
                        lastDarkMode = mode
                    }
                    themeSettings = themeSettings.copy(colorMode = mode)
                    DesktopThemePreferences.saveColorMode(settings, mode)
                },
                onUpdateKeyColor = { colorArgb ->
                    themeSettings = themeSettings.copy(keyColor = colorArgb)
                    DesktopThemePreferences.saveKeyColor(settings, colorArgb)
                },
                onToggleQuickTheme = {
                    val isCurrentlyDark = themeSettings.colorMode.getDarkThemeValue(systemDark)
                    val nextMode = if (isCurrentlyDark) ColorMode.LIGHT else lastDarkMode
                    themeSettings = themeSettings.copy(colorMode = nextMode)
                    DesktopThemePreferences.saveColorMode(settings, nextMode)
                },
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

private fun loadWindowIcon(): BitmapPainter? = runCatching {
    val stream = Thread.currentThread().contextClassLoader.getResourceAsStream("magivant-dac.png")
        ?: return null
    stream.use { input ->
        val buffered = ImageIO.read(input) ?: return null
        BitmapPainter(buffered.toComposeImageBitmap())
    }
}.getOrNull()
