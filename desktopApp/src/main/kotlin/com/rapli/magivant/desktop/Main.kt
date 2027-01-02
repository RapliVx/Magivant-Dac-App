package com.rapli.magivant.desktop

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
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
import java.awt.Toolkit
import java.io.File
import java.util.prefs.Preferences

private data class PendingDesktopCrop(
    val sourceFile: File,
    val previewBitmap: ImageBitmap
)

private fun configureLinuxAppClassName() {
    runCatching {
        val toolkit = Toolkit.getDefaultToolkit()
        val field = toolkit.javaClass.getDeclaredField("awtAppClassName")
        field.isAccessible = true
        field.set(toolkit, "magivant-dac")
    }
}

fun main() {
    if (DesktopPlatform.isLinux) {
        configureLinuxAppClassName()
    }
    application {
    val controller = remember { DesktopDacController() }
    val bannerStorage = remember { DesktopBannerStorage() }
    val settings = remember { Preferences.userRoot().node("com/rapli/magivant-dac") }
    var themeSettings by remember { mutableStateOf(DesktopThemePreferences.load(settings)) }
    var customBannerPath by remember { mutableStateOf(bannerStorage.getBannerPath()) }
    var pendingCrop by remember { mutableStateOf<PendingDesktopCrop?>(null) }
    var isSavingCrop by remember { mutableStateOf(false) }
    var currentPage by remember { mutableStateOf(DesktopPage.DAC) }
    val appScope = rememberCoroutineScope()
    val appLogoVector = remember { loadMagivantLogoVector() }
    val appIcon = remember { loadMagivantWindowIconPainter() }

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
            if (pendingCrop != null) return@Window false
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
                event.isCtrlPressed && event.key == Key.Four -> {
                    currentPage = DesktopPage.ABOUT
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

        MagivantDesktopTheme(themeSettings = themeSettings) {
            val themeMeta = LocalDesktopThemeMeta.current
            DesktopApp(
                controller = controller,
                page = currentPage,
                onPageSelected = { currentPage = it },
                themeSettings = themeSettings,
                onUpdateColorMode = { mode ->
                    themeSettings = themeSettings.copy(colorMode = mode)
                    DesktopThemePreferences.saveColorMode(settings, mode)
                },
                onUpdateKeyColor = { colorArgb ->
                    themeSettings = themeSettings.copy(keyColor = colorArgb)
                    DesktopThemePreferences.saveKeyColor(settings, colorArgb)
                },
                onUpdateLanguage = { language ->
                    themeSettings = themeSettings.copy(language = language)
                    DesktopThemePreferences.saveLanguage(settings, language)
                },
                onToggleQuickTheme = {
                    val nextMode = toggleLightDarkMode(themeMeta.isDark)
                    themeSettings = themeSettings.copy(colorMode = nextMode)
                    DesktopThemePreferences.saveColorMode(settings, nextMode)
                },
                customBannerPath = customBannerPath,
                onSelectBannerFile = { file ->
                    appScope.launch {
                        runCatching {
                            if (isAnimatedImageFile(file)) {
                                customBannerPath = bannerStorage.saveBanner(file)
                            } else {
                                val preview = decodeBannerForCrop(file)
                                    ?: error("Unsupported or unreadable image file.")
                                pendingCrop = PendingDesktopCrop(sourceFile = file, previewBitmap = preview)
                            }
                        }.onFailure { err ->
                            controller.reportError(err.message ?: "Cannot open banner image.")
                        }
                    }
                },
                onClearBanner = {
                    appScope.launch {
                        runCatching { bannerStorage.clearBanner() }
                            .onSuccess { customBannerPath = null }
                            .onFailure { err -> controller.reportError(err.message ?: "Cannot reset banner image.") }
                    }
                },
                appLogo = appLogoVector,
                modifier = Modifier.fillMaxSize()
            )

            pendingCrop?.let { crop ->
                DesktopImageCropDialog(
                    sourceBitmap = crop.previewBitmap,
                    isSaving = isSavingCrop,
                    onDismiss = {
                        if (!isSavingCrop) pendingCrop = null
                    },
                    onConfirm = { transformState ->
                        appScope.launch {
                            isSavingCrop = true
                            try {
                                customBannerPath = bannerStorage.saveCroppedBanner(crop.sourceFile, transformState)
                                pendingCrop = null
                            } catch (err: Exception) {
                                controller.reportError(err.message ?: "Cannot crop banner image.")
                            } finally {
                                isSavingCrop = false
                            }
                        }
                    }
                )
            }
        }
    }
}
}
