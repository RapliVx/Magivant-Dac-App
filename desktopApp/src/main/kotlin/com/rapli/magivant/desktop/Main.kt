package com.rapli.magivant.desktop

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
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

private val lightScheme = lightColorScheme(
    primary = Color(0xFF3F5490),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFDCE2FF),
    onPrimaryContainer = Color(0xFF0B1C4A),
    secondary = Color(0xFF565D74),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFDDE1F8),
    onSecondaryContainer = Color(0xFF141B2E),
    background = Color(0xFFECEEF7),
    onBackground = Color(0xFF1A1C24),
    surface = Color(0xFFFAF9FF),
    onSurface = Color(0xFF1A1C24),
    onSurfaceVariant = Color(0xFF454856),
    surfaceContainerLowest = Color(0xFFECEEF7),
    surfaceContainerLow = Color(0xFFF2F3FB),
    surfaceContainer = Color(0xFFE9ECF6),
    surfaceContainerHigh = Color(0xFFE1E4F0),
    surfaceContainerHighest = Color(0xFFD8DCE9),
    outline = Color(0xFF6F7385),
    outlineVariant = Color(0xFFC6C9D8),
    error = Color(0xFFBA1A1A),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002)
)

private val darkScheme = darkColorScheme(
    primary = Color(0xFFB7C5FF),
    onPrimary = Color(0xFF16285A),
    primaryContainer = Color(0xFF2F4278),
    onPrimaryContainer = Color(0xFFDDE2FF),
    secondary = Color(0xFFC2C6DF),
    onSecondary = Color(0xFF282F44),
    secondaryContainer = Color(0xFF383F56),
    onSecondaryContainer = Color(0xFFE2E5F8),
    background = Color(0xFF0E1016),
    onBackground = Color(0xFFE6E8F0),
    surface = Color(0xFF151820),
    onSurface = Color(0xFFE6E8F0),
    onSurfaceVariant = Color(0xFFC1C5D4),
    surfaceContainerLowest = Color(0xFF0E1016),
    surfaceContainerLow = Color(0xFF1B1F29),
    surfaceContainer = Color(0xFF212531),
    surfaceContainerHigh = Color(0xFF2A2F3D),
    surfaceContainerHighest = Color(0xFF343A4A),
    outline = Color(0xFF8C91A3),
    outlineVariant = Color(0xFF3A3F50),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF5E1719),
    onErrorContainer = Color(0xFFFFDAD6)
)

fun main() = application {
    val controller = remember { DesktopDacController() }
    val settings = remember { Preferences.userRoot().node("com/rapli/magivant-dac") }
    var darkTheme by remember { mutableStateOf(settings.getBoolean("dark_theme", true)) }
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

        MaterialTheme(colorScheme = if (darkTheme) darkScheme else lightScheme) {
            DesktopApp(
                controller = controller,
                page = currentPage,
                onPageSelected = { currentPage = it },
                modifier = Modifier.fillMaxSize(),
                isDarkTheme = darkTheme,
                onToggleTheme = {
                    darkTheme = !darkTheme
                    settings.putBoolean("dark_theme", darkTheme)
                }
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
