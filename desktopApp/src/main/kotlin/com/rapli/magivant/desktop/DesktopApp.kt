package com.rapli.magivant.desktop

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Brightness1
import androidx.compose.material.icons.filled.Brightness3
import androidx.compose.material.icons.filled.Brightness4
import androidx.compose.material.icons.filled.Brightness7
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Usb
import androidx.compose.material.icons.filled.UsbOff
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.materialkolor.rememberDynamicColorScheme
import com.rapli.magivant.i18n.AppLanguage
import com.rapli.magivant.ui.DacPreset
import com.rapli.magivant.ui.DacUiState
import com.rapli.magivant.usb.Cs43198Spec
import com.rapli.magivant.usb.DacVolume
import java.io.File
import java.util.Locale
import kotlin.math.roundToInt

private const val APP_VERSION_LABEL = "4.5-Desktop-Expressive"
private val PaneShape = RoundedCornerShape(22.dp)
private val CardShape = RoundedCornerShape(20.dp)

enum class DesktopPage(
    val title: String,
    val railLabel: String,
    val iconSelected: ImageVector,
    val iconOutlined: ImageVector
) {
    DAC("DAC controls", "DAC", Icons.Filled.GraphicEq, Icons.Outlined.GraphicEq),
    PRESETS("Presets", "Presets", Icons.Filled.Tune, Icons.Outlined.Tune),
    SETTINGS("Settings", "Settings", Icons.Filled.Palette, Icons.Outlined.Palette),
    ABOUT("About", "About", Icons.Filled.Info, Icons.Outlined.Info)
}

@Composable
fun DesktopApp(
    controller: DesktopDacController,
    page: DesktopPage,
    onPageSelected: (DesktopPage) -> Unit,
    themeSettings: DesktopThemeSettings,
    onUpdateColorMode: (ColorMode) -> Unit,
    onUpdateKeyColor: (Int) -> Unit,
    onUpdateLanguage: (AppLanguage) -> Unit = {},
    onToggleQuickTheme: () -> Unit,
    customBannerPath: String?,
    onSelectBannerFile: (File) -> Unit,
    onClearBanner: () -> Unit,
    appLogo: ImageVector? = null,
    modifier: Modifier = Modifier
) {
    val state by controller.uiState.collectAsState()
    val presets by controller.presets.collectAsState()
    val usbAccessDenied by controller.usbAccessDenied.collectAsState()
    val strings = LocalDesktopStrings.current
    val coroutineScope = rememberCoroutineScope()
    val isWindows = DesktopPlatform.isWindows
    var usbRuleInstalled by remember { mutableStateOf(false) }
    var isInstallingUsbRule by remember { mutableStateOf(false) }
    LaunchedEffect(page) {
        usbRuleInstalled = withContext(Dispatchers.IO) {
            if (isWindows) WindowsDriverManager.isDriverInstalled() else LinuxUdevRuleManager.isRuleInstalled()
        }
    }
    val onInstallUsbRule: () -> Unit = {
        if (!isInstallingUsbRule) {
            coroutineScope.launch {
                isInstallingUsbRule = true
                if (isWindows) {
                    val result = try {
                        WindowsDriverManager.downloadAndInstallDriver()
                    } finally {
                        isInstallingUsbRule = false
                    }
                    when (result) {
                        WindowsDriverInstallResult.Installed -> {
                            usbRuleInstalled = true
                            controller.clearError()
                            delay(250)
                            controller.connect()
                        }
                        WindowsDriverInstallResult.Cancelled -> Unit
                        is WindowsDriverInstallResult.ChecksumMismatch -> {
                            controller.reportError(strings.get("windows_usb_driver_checksum_error"))
                        }
                        is WindowsDriverInstallResult.DownloadFailed -> {
                            controller.reportError(strings.format("windows_usb_driver_download_failed", result.message))
                        }
                        is WindowsDriverInstallResult.Failed -> {
                            controller.reportError(strings.format("windows_usb_driver_install_failed", result.message))
                        }
                    }
                } else {
                    val result = try {
                        LinuxUdevRuleManager.installRule()
                    } finally {
                        isInstallingUsbRule = false
                    }
                    when (result) {
                        UdevInstallResult.Installed -> {
                            usbRuleInstalled = true
                            controller.clearError()
                            delay(150)
                            controller.connect()
                        }
                        UdevInstallResult.Cancelled -> Unit
                        UdevInstallResult.PolkitUnavailable -> {
                            controller.reportError(strings.get("usb_access_polkit_missing"))
                        }
                        is UdevInstallResult.Failed -> {
                            controller.reportError(strings.format("usb_access_install_failed", result.message))
                        }
                    }
                }
            }
        }
    }
    var selectedPreset by remember { mutableStateOf<DacPreset?>(null) }
    var lastErrorMessage by remember { mutableStateOf(state.errorMessage) }
    LaunchedEffect(state.errorMessage) {
        state.errorMessage?.let { lastErrorMessage = it }
    }
    val cs = MaterialTheme.colorScheme
    val themeMeta = LocalDesktopThemeMeta.current
    val density = LocalDensity.current
    val pageSlidePx = with(density) { 18.dp.roundToPx() }
    val outerChromeColor = if (themeMeta.isAmoled) {
        Color.Black
    } else if (themeMeta.isDark) {
        cs.surfaceContainerLowest
    } else {
        cs.surfaceContainer
    }

    Column(modifier.background(outerChromeColor)) {
        TopChromeBar(
            state = state,
            appLogo = appLogo,
            onConnect = controller::connect,
            onDisconnect = controller::disconnect,
            onRefresh = controller::refresh
        )

        Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
            CompactNavigationRail(
                currentPage = page,
                isDarkTheme = themeMeta.isDark,
                onPageSelected = onPageSelected,
                onToggleTheme = onToggleQuickTheme
            )

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .padding(end = 12.dp, bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                AnimatedVisibility(
                    visible = state.errorMessage != null,
                    enter = expandVertically(DesktopMotion.defaultSpatialSpec()) + fadeIn(DesktopMotion.fastEffectsSpec()),
                    exit = shrinkVertically(DesktopMotion.defaultSpatialSpec()) + fadeOut(DesktopMotion.fastEffectsSpec())
                ) {
                    (state.errorMessage ?: lastErrorMessage)?.let { message ->
                        ErrorBanner(
                            message = message,
                            isConnected = state.hasDeviceState,
                            showInstallUsbAction = usbAccessDenied,
                            isInstallingUsbRule = isInstallingUsbRule,
                            onInstallUsbRule = onInstallUsbRule,
                            onRetry = {
                                controller.clearError()
                                if (state.hasDeviceState) controller.refresh() else controller.connect()
                            },
                            onDismiss = controller::clearError
                        )
                    }
                }

                BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    val isWide = maxWidth >= 980.dp
                    AnimatedContent(
                        targetState = page,
                        transitionSpec = {
                            val direction = if (targetState.ordinal > initialState.ordinal) 1 else -1
                            (fadeIn(DesktopMotion.slowEffectsSpec()) +
                                slideInVertically(DesktopMotion.slowSpatialSpec<IntOffset>()) { direction * pageSlidePx }) togetherWith
                                (fadeOut(DesktopMotion.fastEffectsSpec()) +
                                    slideOutVertically(DesktopMotion.slowSpatialSpec<IntOffset>()) { -direction * pageSlidePx })
                        },
                        label = "desktopPageContent"
                    ) { activePage ->
                        when (activePage) {
                            DesktopPage.DAC -> DacWorkspace(
                                state = state,
                                presets = presets,
                                isWide = isWide,
                                customBannerPath = customBannerPath,
                                controller = controller,
                                usbRuleInstalled = usbRuleInstalled,
                                isInstallingUsbRule = isInstallingUsbRule,
                                onInstallUsbRule = onInstallUsbRule,
                                onOpenPresets = { onPageSelected(DesktopPage.PRESETS) }
                            )
                            DesktopPage.PRESETS -> PresetsWorkspace(
                                state = state,
                                presets = presets,
                                selectedPreset = selectedPreset,
                                isWide = isWide,
                                onSelectPreset = { selectedPreset = it },
                                onSavePreset = controller::saveCurrentPreset,
                                onApplyPreset = controller::applyPreset,
                                onDeletePreset = { preset ->
                                    controller.deletePreset(preset)
                                    if (selectedPreset?.name == preset.name) selectedPreset = null
                                },
                                onImportPreset = controller::importPreset,
                                onExportPreset = controller::exportPreset
                            )
                            DesktopPage.SETTINGS -> SettingsWorkspace(
                                state = state,
                                presets = presets,
                                themeSettings = themeSettings,
                                customBannerPath = customBannerPath,
                                onUpdateColorMode = onUpdateColorMode,
                                onUpdateKeyColor = onUpdateKeyColor,
                                onUpdateLanguage = onUpdateLanguage,
                                onSelectBannerFile = onSelectBannerFile,
                                onClearBanner = onClearBanner,
                                onUpdateVolumeLimit = controller::setMaxVolumeLimit,
                                onSetStartupPreset = controller::setStartupPreset,
                                usbRuleInstalled = usbRuleInstalled,
                                isInstallingUsbRule = isInstallingUsbRule,
                                onInstallUsbRule = onInstallUsbRule
                            )
                            DesktopPage.ABOUT -> AboutWorkspace(appLogo = appLogo)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TopChromeBar(
    state: DacUiState,
    appLogo: ImageVector?,
    onConnect: () -> Unit,
    onDisconnect: () -> Unit,
    onRefresh: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val strings = LocalDesktopStrings.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(58.dp)
            .padding(start = 20.dp, end = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(11.dp),
                color = cs.primaryContainer,
                modifier = Modifier.size(36.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    if (appLogo != null) {
                        Icon(
                            imageVector = appLogo,
                            contentDescription = "Leteciel Magivant Logo",
                            tint = cs.onPrimaryContainer,
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    scaleX = 1.45f
                                    scaleY = 1.45f
                                }
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Filled.GraphicEq,
                            contentDescription = null,
                            tint = cs.onPrimaryContainer,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
            Text(
                text = "Magivant DAC",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = cs.onSurface
            )
            StatusPill(state = state)
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (state.isConnected) {
                IconButton(
                    onClick = onRefresh,
                    enabled = state.hasDeviceState && !state.isSyncing,
                    modifier = Modifier.pointerHoverIcon(PointerIcon.Hand)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Refresh,
                        contentDescription = strings.get("action_refresh_dac"),
                        tint = cs.onSurfaceVariant
                    )
                }
                OutlinedButton(
                    onClick = onDisconnect,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                    modifier = Modifier.pointerHoverIcon(PointerIcon.Hand)
                ) {
                    Icon(Icons.Filled.UsbOff, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(strings.get("action_disconnect"))
                }
            } else {
                Button(
                    onClick = onConnect,
                    enabled = !state.isSyncing,
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                    modifier = Modifier.pointerHoverIcon(PointerIcon.Hand)
                ) {
                    if (state.isSyncing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(15.dp),
                            strokeWidth = 2.dp,
                            color = cs.onPrimary
                        )
                    } else {
                        Icon(Icons.Filled.Usb, contentDescription = null, modifier = Modifier.size(16.dp))
                    }
                    Spacer(Modifier.width(8.dp))
                    Text(if (state.isSyncing) strings.get("status_scanning") else strings.get("action_scan_connect"))
                }
            }
        }
    }
}

@Composable
private fun StatusPill(state: DacUiState) {
    val cs = MaterialTheme.colorScheme
    val strings = LocalDesktopStrings.current
    val dotColor by animateColorAsState(
        targetValue = when {
            state.isSyncing -> cs.primary
            state.hasDeviceState -> cs.primary
            else -> cs.outline
        },
        animationSpec = DesktopMotion.fastEffectsSpec(),
        label = "statusDotColor"
    )
    val pillColor by animateColorAsState(
        targetValue = if (state.hasDeviceState) cs.surfaceContainer else cs.surfaceContainerLow,
        animationSpec = DesktopMotion.fastEffectsSpec(),
        label = "statusPillColor"
    )
    val text = when {
        state.isSyncing -> state.syncMessage.ifBlank { strings.get("status_syncing") }
        state.hasDeviceState -> {
            val fw = state.firmwareVersion.ifBlank { strings.get("status_unknown") }
            "${state.bridgeModeText}  |  FW $fw  |  ${state.sampleRateText}"
        }
        else -> strings.get("status_disconnected")
    }
    Surface(
        shape = RoundedCornerShape(50),
        color = pillColor
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(dotColor)
            )
            AnimatedContent(
                targetState = text,
                transitionSpec = {
                    (fadeIn(DesktopMotion.fastEffectsSpec()) togetherWith fadeOut(DesktopMotion.fastEffectsSpec()))
                        .using(SizeTransform(sizeAnimationSpec = { _, _ -> DesktopMotion.defaultSpatialSpec() }))
                },
                label = "statusPillText"
            ) { label ->
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (state.hasDeviceState) cs.onSurface else cs.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun CompactNavigationRail(
    currentPage: DesktopPage,
    isDarkTheme: Boolean,
    onPageSelected: (DesktopPage) -> Unit,
    onToggleTheme: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val strings = LocalDesktopStrings.current
    val itemOffsets = remember { mutableStateMapOf<Int, Float>() }
    val selectedIndex = DesktopPage.entries.indexOf(currentPage)
    val density = LocalDensity.current
    val pillTopOffset = itemOffsets[selectedIndex] ?: 0f
    val animatedPillY by animateFloatAsState(
        targetValue = pillTopOffset,
        animationSpec = DesktopMotion.fastSpatialSpec(),
        label = "railIndicatorY"
    )
    val pillTopPaddingPx = with(density) { 6.dp.toPx() }

    Column(
        modifier = Modifier
            .width(88.dp)
            .fillMaxHeight()
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            if (itemOffsets.containsKey(selectedIndex)) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .graphicsLayer {
                            translationY = animatedPillY + pillTopPaddingPx
                        }
                        .width(56.dp)
                        .height(32.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(cs.secondaryContainer)
                )
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                DesktopPage.entries.forEachIndexed { index, destination ->
                    val selected = destination == currentPage
                    val interactionSource = remember { MutableInteractionSource() }
                    val iconTint by animateColorAsState(
                        targetValue = if (selected) cs.onSecondaryContainer else cs.onSurfaceVariant,
                        animationSpec = DesktopMotion.fastEffectsSpec(),
                        label = "railIconTint"
                    )
                    val labelColor by animateColorAsState(
                        targetValue = if (selected) cs.onSurface else cs.onSurfaceVariant,
                        animationSpec = DesktopMotion.fastEffectsSpec(),
                        label = "railLabelColor"
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .onPlaced { coords ->
                                val y = coords.positionInParent().y
                                if (itemOffsets[index] != y) itemOffsets[index] = y
                            }
                            .clip(RoundedCornerShape(14.dp))
                            .clickable(
                                interactionSource = interactionSource,
                                indication = null,
                                role = Role.Tab,
                                onClick = { if (!selected) onPageSelected(destination) }
                            )
                            .semantics { this.selected = selected }
                            .pointerHoverIcon(PointerIcon.Hand)
                            .padding(vertical = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Box(
                            modifier = Modifier.width(56.dp).height(32.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (selected) destination.iconSelected else destination.iconOutlined,
                                contentDescription = strings.tabLabel(index),
                                tint = iconTint,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                        Text(
                            text = strings.tabLabel(index),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = labelColor,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 4.dp)
                        )
                    }
                }
            }
        }

        Spacer(Modifier.weight(1f))

        IconButton(
            onClick = onToggleTheme,
            modifier = Modifier.pointerHoverIcon(PointerIcon.Hand)
        ) {
            AnimatedContent(
                targetState = isDarkTheme,
                transitionSpec = {
                    (fadeIn(DesktopMotion.fastEffectsSpec()) + scaleIn(DesktopMotion.fastSpatialSpec(), initialScale = 0.75f)) togetherWith
                        (fadeOut(DesktopMotion.fastEffectsSpec()) + scaleOut(DesktopMotion.fastSpatialSpec(), targetScale = 0.75f))
                },
                label = "quickThemeIcon"
            ) { dark ->
                Icon(
                    imageVector = if (dark) Icons.Filled.LightMode else Icons.Outlined.DarkMode,
                    contentDescription = if (dark) strings.get("action_switch_light") else strings.get("action_switch_dark"),
                    tint = cs.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun DacWorkspace(
    state: DacUiState,
    presets: List<DacPreset>,
    isWide: Boolean,
    customBannerPath: String?,
    controller: DesktopDacController,
    usbRuleInstalled: Boolean,
    isInstallingUsbRule: Boolean,
    onInstallUsbRule: () -> Unit,
    onOpenPresets: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val themeMeta = LocalDesktopThemeMeta.current
    val strings = LocalDesktopStrings.current
    val primaryPaneColor = if (themeMeta.isAmoled) Color.Black else if (themeMeta.isDark) cs.surface else cs.surfaceContainerLowest
    val companionPaneColor = cs.surfaceContainerLow

    AnimatedContent(
        targetState = state.hasDeviceState,
        transitionSpec = {
            (fadeIn(DesktopMotion.slowEffectsSpec()) + scaleIn(DesktopMotion.defaultSpatialSpec(), initialScale = 0.98f)) togetherWith
                fadeOut(DesktopMotion.fastEffectsSpec())
        },
        label = "dacConnectionTransition"
    ) { hasDevice ->
        if (!hasDevice) {
            RoundedPane(color = primaryPaneColor, isPrimary = true, modifier = Modifier.fillMaxSize()) {
                DisconnectedPaneContent(
                    state = state,
                    presetCount = presets.size,
                    usbRuleInstalled = usbRuleInstalled,
                    isInstallingUsbRule = isInstallingUsbRule,
                    onInstallUsbRule = onInstallUsbRule,
                    onConnect = controller::connect,
                    onOpenPresets = onOpenPresets
                )
            }
        } else if (isWide) {
            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                RoundedPane(
                    color = primaryPaneColor,
                    isPrimary = true,
                    modifier = Modifier.weight(1.35f).fillMaxHeight()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(24.dp),
                        verticalArrangement = Arrangement.spacedBy(18.dp)
                    ) {
                        PaneHeader(strings.get("dac_controls_title"), strings.get("dac_controls_subtitle"))
                        VolumeAndBalanceList(state, controller)
                        HardwareProcessingList(state, controller)
                    }
                }

                RoundedPane(
                    color = companionPaneColor,
                    isPrimary = false,
                    modifier = Modifier.weight(0.65f).widthIn(min = 276.dp, max = 360.dp).fillMaxHeight()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        DesktopBannerCard(
                            customBannerPath = customBannerPath,
                            modifier = Modifier.fillMaxWidth().height(164.dp)
                        )
                        SignalInfoCard(state)
                        QuickPresetsCard(
                            state = state,
                            presets = presets,
                            onApplyPreset = controller::applyPreset,
                            onOpenPresets = onOpenPresets
                        )
                    }
                }
            }
        } else {
            RoundedPane(color = primaryPaneColor, isPrimary = true, modifier = Modifier.fillMaxSize()) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(22.dp),
                    verticalArrangement = Arrangement.spacedBy(18.dp)
                ) {
                    PaneHeader(strings.get("dac_controls_title"), strings.get("dac_controls_subtitle"))
                    DesktopBannerCard(
                        customBannerPath = customBannerPath,
                        modifier = Modifier.fillMaxWidth().height(180.dp)
                    )
                    VolumeAndBalanceList(state, controller)
                    HardwareProcessingList(state, controller)
                    SignalInfoCard(state)
                    QuickPresetsCard(
                        state = state,
                        presets = presets,
                        onApplyPreset = controller::applyPreset,
                        onOpenPresets = onOpenPresets
                    )
                }
            }
        }
    }
}

@Composable
private fun DisconnectedPaneContent(
    state: DacUiState,
    presetCount: Int,
    usbRuleInstalled: Boolean,
    isInstallingUsbRule: Boolean,
    onInstallUsbRule: () -> Unit,
    onConnect: () -> Unit,
    onOpenPresets: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val strings = LocalDesktopStrings.current
    val maxLimitDb = Cs43198Spec.formatDbFs(DacVolume.registerValues[state.maxVolumeIndex])

    Box(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(28.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier.widthIn(max = 560.dp).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            DesktopExpressiveList(
                content = listOf(
                    {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 28.dp, vertical = 26.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(22.dp),
                                color = cs.primaryContainer,
                                modifier = Modifier.size(68.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    AnimatedContent(
                                        targetState = state.isSyncing,
                                        transitionSpec = {
                                            (fadeIn(DesktopMotion.fastEffectsSpec()) + scaleIn(DesktopMotion.fastSpatialSpec(), initialScale = 0.8f)) togetherWith
                                                (fadeOut(DesktopMotion.fastEffectsSpec()) + scaleOut(DesktopMotion.fastSpatialSpec(), targetScale = 0.8f))
                                        },
                                        label = "disconnectedIconState"
                                    ) { syncing ->
                                        if (syncing) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(28.dp),
                                                strokeWidth = 3.dp,
                                                color = cs.onPrimaryContainer
                                            )
                                        } else {
                                            Icon(
                                                imageVector = Icons.Filled.Usb,
                                                contentDescription = null,
                                                tint = cs.onPrimaryContainer,
                                                modifier = Modifier.size(30.dp)
                                            )
                                        }
                                    }
                                }
                            }
                            Text(
                                text = if (state.isSyncing) strings.get("dac_searching_title") else strings.get("dac_disconnected_title"),
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold,
                                color = cs.onSurface,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = if (state.isSyncing) {
                                    state.syncMessage.ifBlank { strings.get("dac_searching_desc") }
                                } else {
                                    strings.get("dac_disconnected_desc")
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = cs.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                            Row(
                                modifier = Modifier.padding(top = 6.dp),
                                horizontalArrangement = Arrangement.spacedBy(2.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Button(
                                    onClick = onConnect,
                                    enabled = !state.isSyncing,
                                    shape = DesktopConnectedShapes.horizontalButtonShape(0, 2),
                                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
                                    modifier = Modifier.pointerHoverIcon(PointerIcon.Hand)
                                ) {
                                    Icon(Icons.Filled.Usb, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text(if (state.isSyncing) strings.get("status_scanning") else strings.get("action_scan_connect"))
                                }
                                FilledTonalButton(
                                    onClick = onOpenPresets,
                                    shape = DesktopConnectedShapes.horizontalButtonShape(1, 2),
                                    contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
                                    modifier = Modifier.pointerHoverIcon(PointerIcon.Hand)
                                ) {
                                    Icon(Icons.Outlined.Tune, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text(if (presetCount > 0) strings.format("presets_count_button", presetCount) else strings.get("tab_presets"))
                                }
                            }
                        }
                    },
                    {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            InfoRow(strings.get("info_supported_usb_ids"), "2FC6:F13A  |  2FC6:F13B")
                            InfoRow(strings.get("info_max_volume_cap"), "${state.maxVolumeIndex}/60 ($maxLimitDb)")
                            InfoRow(strings.get("info_startup_preset"), state.startupPresetName.ifEmpty { strings.get("startup_keep_hardware") })
                        }
                    }
                )
            )

            DesktopExpressiveList(
                content = listOf {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = cs.secondaryContainer,
                            modifier = Modifier.size(36.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Filled.Usb,
                                    contentDescription = null,
                                    tint = cs.onSecondaryContainer,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = strings.get(
                                        if (DesktopPlatform.isWindows) "windows_usb_driver_title" else "linux_usb_access_title"
                                    ),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = cs.onSurface
                                )
                                UsbRuleStatusBadge(installed = usbRuleInstalled)
                            }
                            Text(
                                text = strings.get(
                                    when {
                                        DesktopPlatform.isWindows && usbRuleInstalled -> "windows_usb_driver_installed_desc"
                                        DesktopPlatform.isWindows -> "windows_usb_driver_short_desc"
                                        usbRuleInstalled -> "linux_usb_access_installed_desc"
                                        else -> "linux_usb_access_short_desc"
                                    }
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = cs.onSurfaceVariant
                            )
                        }
                        if (!usbRuleInstalled) {
                            FilledTonalButton(
                                onClick = onInstallUsbRule,
                                enabled = !isInstallingUsbRule,
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                                modifier = Modifier.pointerHoverIcon(PointerIcon.Hand)
                            ) {
                                if (isInstallingUsbRule) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(14.dp),
                                        strokeWidth = 2.dp
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        strings.get(
                                            if (DesktopPlatform.isWindows) "windows_usb_driver_installing" else "usb_access_installing"
                                        )
                                    )
                                } else {
                                    Text(
                                        strings.get(
                                            if (DesktopPlatform.isWindows) "action_install_usb_driver" else "action_enable_usb_access"
                                        )
                                    )
                                }
                            }
                        } else {
                            TextButton(
                                onClick = onInstallUsbRule,
                                enabled = !isInstallingUsbRule,
                                modifier = Modifier.pointerHoverIcon(PointerIcon.Hand)
                            ) {
                                if (isInstallingUsbRule) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(14.dp),
                                        strokeWidth = 2.dp
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        strings.get(
                                            if (DesktopPlatform.isWindows) "windows_usb_driver_installing" else "usb_access_installing"
                                        )
                                    )
                                } else {
                                    Text(strings.get("action_reinstall_short"))
                                }
                            }
                        }
                    }
                }
            )
        }
    }
}

@Composable
private fun VolumeAndBalanceList(state: DacUiState, controller: DesktopDacController) {
    val cs = MaterialTheme.colorScheme
    val strings = LocalDesktopStrings.current
    var isDraggingVol by remember { mutableStateOf(false) }
    var dragVolValue by remember(state.volumeIndex, state.maxVolumeIndex) {
        mutableFloatStateOf(state.volumeIndex.coerceIn(0, state.maxVolumeIndex).toFloat())
    }
    val displayIndex = if (isDraggingVol) dragVolValue.roundToInt().coerceIn(0, state.maxVolumeIndex) else state.volumeIndex
    val displayReg = if (isDraggingVol) DacVolume.registerValues[displayIndex] else state.rawVolumeReg
    val db = Cs43198Spec.formatDbFs(displayReg)
    val vrms = Cs43198Spec.formatVrms(displayReg, state.isHighGain)
    val regHex = String.format(Locale.US, "0x%02X", displayReg and 0xFF)
    val maxReg = DacVolume.registerValues[state.maxVolumeIndex]

    var isDraggingBal by remember { mutableStateOf(false) }
    var dragBalValue by remember(state.balanceBaseValue) {
        mutableFloatStateOf(state.balanceBaseValue.toFloat())
    }
    val displayBalance = if (isDraggingBal) dragBalValue.roundToInt().coerceIn(-10, 10) else state.balanceBaseValue

    DesktopExpressiveList(
        title = strings.get("section_volume_balance"),
        content = listOf(
            {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        SectionTitle(
                            icon = if (displayReg == 0xFF) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                            title = strings.format("volume_title_format", displayIndex, state.maxVolumeIndex),
                            supporting = "$db  |  $vrms  |  Reg $regHex" + if (state.isVolumePending) "  |  ${strings.get("status_updating")}" else ""
                        )
                    }
                    DesktopSlider(
                        value = state.volumeIndex.coerceIn(0, state.maxVolumeIndex).toFloat(),
                        onValueChange = {
                            isDraggingVol = true
                            dragVolValue = it
                        },
                        onValueChangeFinished = {
                            isDraggingVol = false
                            controller.setVolume(dragVolValue.roundToInt())
                        },
                        valueRange = 0f..state.maxVolumeIndex.toFloat(),
                        steps = (state.maxVolumeIndex - 1).coerceAtLeast(0),
                        isPending = state.isVolumePending,
                        enabled = !state.isSyncing,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        OutlinedButton(
                            onClick = { controller.adjustVolumeByHalfDb(-1) },
                            enabled = !state.isSyncing && state.rawVolumeReg < 0xFF,
                            shape = DesktopConnectedShapes.horizontalButtonShape(0, 3),
                            modifier = Modifier.weight(1f).pointerHoverIcon(PointerIcon.Hand)
                        ) {
                            Icon(Icons.Filled.Remove, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("-0.5 dB")
                        }
                        FilledTonalButton(
                            onClick = { controller.setVolume(0) },
                            enabled = !state.isSyncing && state.rawVolumeReg != 0xFF,
                            shape = DesktopConnectedShapes.horizontalButtonShape(1, 3),
                            modifier = Modifier.weight(0.9f).pointerHoverIcon(PointerIcon.Hand)
                        ) {
                            Text(strings.get("action_mute"))
                        }
                        OutlinedButton(
                            onClick = { controller.adjustVolumeByHalfDb(1) },
                            enabled = !state.isSyncing && state.rawVolumeReg > maxReg,
                            shape = DesktopConnectedShapes.horizontalButtonShape(2, 3),
                            modifier = Modifier.weight(1f).pointerHoverIcon(PointerIcon.Hand)
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("+0.5 dB")
                        }
                    }
                }
            },
            {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SectionTitle(
                            icon = Icons.Filled.Tune,
                            title = strings.get("channel_trim_title"),
                            supporting = Cs43198Spec.formatBalanceDb(displayBalance) + if (state.isBalancePending) "  |  ${strings.get("status_updating")}" else ""
                        )
                        AnimatedVisibility(
                            visible = state.balanceBaseValue != 0,
                            enter = fadeIn(DesktopMotion.fastEffectsSpec()) + scaleIn(DesktopMotion.fastSpatialSpec(), initialScale = 0.85f),
                            exit = fadeOut(DesktopMotion.fastEffectsSpec()) + scaleOut(DesktopMotion.fastSpatialSpec(), targetScale = 0.85f)
                        ) {
                            TextButton(
                                onClick = { controller.setBalance(0) },
                                enabled = !state.isSyncing,
                                modifier = Modifier.pointerHoverIcon(PointerIcon.Hand)
                            ) {
                                Text(strings.get("action_center_zero_db"), color = cs.primary)
                            }
                        }
                    }
                    DesktopSlider(
                        value = state.balanceBaseValue.toFloat().coerceIn(-10f, 10f),
                        onValueChange = {
                            isDraggingBal = true
                            dragBalValue = it
                        },
                        onValueChangeFinished = {
                            isDraggingBal = false
                            controller.setBalance(dragBalValue.roundToInt())
                        },
                        valueRange = -10f..10f,
                        steps = 19,
                        isPending = state.isBalancePending,
                        enabled = !state.isSyncing,
                        modifier = Modifier.fillMaxWidth()
                    )
                    val leftEnabled = !state.isSyncing && state.balanceBaseValue > -10
                    val centerEnabled = !state.isSyncing && state.balanceBaseValue != 0
                    val rightEnabled = !state.isSyncing && state.balanceBaseValue < 10
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        OutlinedButton(
                            onClick = { controller.setBalance((state.balanceBaseValue - 1).coerceAtLeast(-10)) },
                            enabled = leftEnabled,
                            shape = DesktopConnectedShapes.horizontalButtonShape(0, 3),
                            modifier = Modifier.weight(1f).pointerHoverIcon(PointerIcon.Hand)
                        ) { Text(strings.get("action_left_bias")) }
                        FilledTonalButton(
                            onClick = { controller.setBalance(0) },
                            enabled = centerEnabled,
                            shape = DesktopConnectedShapes.horizontalButtonShape(1, 3),
                            modifier = Modifier.weight(0.9f).pointerHoverIcon(PointerIcon.Hand)
                        ) { Text("0.0 dB") }
                        OutlinedButton(
                            onClick = { controller.setBalance((state.balanceBaseValue + 1).coerceAtMost(10)) },
                            enabled = rightEnabled,
                            shape = DesktopConnectedShapes.horizontalButtonShape(2, 3),
                            modifier = Modifier.weight(1f).pointerHoverIcon(PointerIcon.Hand)
                        ) { Text(strings.get("action_right_bias")) }
                    }
                }
            }
        )
    )
}

@Composable
private fun HardwareProcessingList(state: DacUiState, controller: DesktopDacController) {
    val strings = LocalDesktopStrings.current
    val lowGainLabel = strings.get("gain_low_full")
    val highGainLabel = strings.get("gain_high_full")
    val filterNames = strings.digitalFilterNames()
    DesktopExpressiveList(
        title = strings.get("section_hardware_processing"),
        content = listOf(
            {
                DropdownSetting(
                    title = strings.get("setting_gain"),
                    value = if (state.isHighGain) highGainLabel else lowGainLabel,
                    options = listOf(lowGainLabel, highGainLabel),
                    enabled = !state.isSyncing,
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 6.dp),
                    onSelected = { controller.setGain(it == highGainLabel) }
                )
            },
            {
                DropdownSetting(
                    title = strings.get("setting_digital_filter"),
                    value = filterNames.getOrElse(state.digitalFilterPos) { strings.get("status_unknown") },
                    options = filterNames,
                    enabled = !state.isSyncing,
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 6.dp),
                    onSelected = { option ->
                        val index = filterNames.indexOf(option)
                        if (index >= 0) controller.setDigitalFilter(index)
                    }
                )
            },
            {
                val ledNames = strings.ledModeNames()
                DropdownSetting(
                    title = strings.get("indicator_led"),
                    value = ledNames.getOrElse(state.ledPos) { strings.get("status_unknown") },
                    options = ledNames,
                    enabled = !state.isSyncing,
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 6.dp),
                    onSelected = { option ->
                        val index = ledNames.indexOf(option)
                        if (index >= 0) controller.setLed(index)
                    }
                )
            }
        )
    )
}

@Composable
private fun SignalInfoCard(state: DacUiState) {
    val cs = MaterialTheme.colorScheme
    val strings = LocalDesktopStrings.current
    val maxLimitDb = Cs43198Spec.formatDbFs(DacVolume.registerValues[state.maxVolumeIndex])
    SectionCard(containerColor = cs.surfaceContainer) {
        Text(
            text = strings.get("signal_status_title"),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = cs.onSurface
        )
        Spacer(Modifier.height(2.dp))
        InfoRow(strings.get("info_sample_rate"), state.sampleRateText)
        InfoRow(strings.get("info_usb_mode"), state.bridgeModeText.ifBlank { strings.get("status_unknown") })
        InfoRow(strings.get("info_firmware"), state.firmwareVersion.ifBlank { strings.get("status_unknown") })
        InfoRow(strings.get("info_est_output"), Cs43198Spec.formatVrms(state.rawVolumeReg, state.isHighGain))
        InfoRow(strings.get("info_volume_cap"), "${state.maxVolumeIndex}/60 ($maxLimitDb)")
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    val cs = MaterialTheme.colorScheme
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, color = cs.onSurface)
    }
}

@Composable
private fun QuickPresetsCard(
    state: DacUiState,
    presets: List<DacPreset>,
    onApplyPreset: (DacPreset) -> Unit,
    onOpenPresets: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val strings = LocalDesktopStrings.current
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 8.dp, bottom = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = strings.get("quick_presets_title"),
                style = MaterialTheme.typography.titleSmall,
                color = cs.primary
            )
            TextButton(
                onClick = onOpenPresets,
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                modifier = Modifier.pointerHoverIcon(PointerIcon.Hand)
            ) {
                Text(strings.get("action_manage"))
            }
        }

        if (presets.isEmpty()) {
            SectionCard(containerColor = cs.surfaceContainer) {
                Text(
                    text = strings.get("quick_presets_empty"),
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant
                )
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                presets.forEachIndexed { index, preset ->
                    val isActive = state.activePresetName == preset.name
                    val rowBg by animateColorAsState(
                        targetValue = if (isActive) cs.secondaryContainer else cs.surfaceContainer,
                        animationSpec = DesktopMotion.fastEffectsSpec(),
                        label = "quickPresetBg"
                    )
                    val titleColor by animateColorAsState(
                        targetValue = if (isActive) cs.onSecondaryContainer else cs.onSurface,
                        animationSpec = DesktopMotion.fastEffectsSpec(),
                        label = "quickPresetTitle"
                    )
                    Surface(
                        onClick = { onApplyPreset(preset) },
                        enabled = state.hasDeviceState && !state.isSyncing,
                        shape = DesktopConnectedShapes.verticalItemShape(index, presets.size),
                        color = rowBg,
                        modifier = Modifier.fillMaxWidth().pointerHoverIcon(PointerIcon.Hand)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = preset.name,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                                    color = titleColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${preset.volumeIndex}/60  |  ${if (preset.isHighGain) strings.get("gain_high_short") else strings.get("gain_low_short")}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isActive) cs.onSecondaryContainer else cs.onSurfaceVariant
                                )
                            }
                            if (isActive) {
                                Icon(
                                    imageVector = Icons.Filled.CheckCircle,
                                    contentDescription = strings.get("preset_active_desc"),
                                    tint = cs.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PresetsWorkspace(
    state: DacUiState,
    presets: List<DacPreset>,
    selectedPreset: DacPreset?,
    isWide: Boolean,
    onSelectPreset: (DacPreset?) -> Unit,
    onSavePreset: (String) -> Unit,
    onApplyPreset: (DacPreset) -> Unit,
    onDeletePreset: (DacPreset) -> Unit,
    onImportPreset: (File) -> Unit,
    onExportPreset: (File, DacPreset) -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val themeMeta = LocalDesktopThemeMeta.current
    val strings = LocalDesktopStrings.current
    val pickerScope = rememberCoroutineScope()
    val primaryPaneColor = if (themeMeta.isAmoled) Color.Black else if (themeMeta.isDark) cs.surface else cs.surfaceContainerLowest
    val companionPaneColor = cs.surfaceContainerLow

    if (isWide) {
        Row(
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            RoundedPane(color = primaryPaneColor, isPrimary = true, modifier = Modifier.weight(1.3f).fillMaxHeight()) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(24.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    PresetListContent(
                        state = state,
                        presets = presets,
                        selectedPreset = selectedPreset,
                        onSelectPreset = onSelectPreset,
                        onApplyPreset = onApplyPreset,
                        onDeletePreset = onDeletePreset,
                        onImportPreset = onImportPreset,
                        onExportPreset = onExportPreset
                    )
                }
            }
            RoundedPane(
                color = companionPaneColor,
                isPrimary = false,
                modifier = Modifier.weight(0.7f).widthIn(min = 280.dp, max = 380.dp).fillMaxHeight()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    SavePresetCard(state = state, onSavePreset = onSavePreset)
                    var lastSelectedPreset by remember { mutableStateOf(selectedPreset) }
                    LaunchedEffect(selectedPreset) {
                        selectedPreset?.let { lastSelectedPreset = it }
                    }
                    AnimatedVisibility(
                        visible = selectedPreset != null,
                        enter = expandVertically(DesktopMotion.defaultSpatialSpec()) + fadeIn(DesktopMotion.fastEffectsSpec()),
                        exit = shrinkVertically(DesktopMotion.defaultSpatialSpec()) + fadeOut(DesktopMotion.fastEffectsSpec())
                    ) {
                        (selectedPreset ?: lastSelectedPreset)?.let { preset ->
                            SelectedPresetDetailCard(
                                preset = preset,
                                canApply = state.hasDeviceState && !state.isSyncing,
                                onApply = { onApplyPreset(preset) },
                                onExport = {
                                    pickerScope.launch {
                                        DesktopFilePicker.pickPresetToExport(
                                            title = strings.get("picker_export_preset"),
                                            suggestedName = "${preset.name.replace(Regex("[^A-Za-z0-9._-]"), "_")}.json"
                                        )?.let { file ->
                                            onExportPreset(file.withJsonExtension(), preset)
                                        }
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }
    } else {
        RoundedPane(color = primaryPaneColor, isPrimary = true, modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                SavePresetCard(state = state, onSavePreset = onSavePreset)
                PresetListContent(
                    state = state,
                    presets = presets,
                    selectedPreset = selectedPreset,
                    onSelectPreset = onSelectPreset,
                    onApplyPreset = onApplyPreset,
                    onDeletePreset = onDeletePreset,
                    onImportPreset = onImportPreset,
                    onExportPreset = onExportPreset
                )
            }
        }
    }
}

@Composable
private fun SavePresetCard(state: DacUiState, onSavePreset: (String) -> Unit) {
    val cs = MaterialTheme.colorScheme
    val strings = LocalDesktopStrings.current
    var newPresetName by remember { mutableStateOf("") }
    var validationError by remember { mutableStateOf<String?>(null) }

    SectionCard(containerColor = cs.surfaceContainer) {
        Text(
            text = strings.get("preset_save_title"),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = cs.onSurface
        )
        Text(
            text = if (state.hasDeviceState) {
                val db = Cs43198Spec.formatDbFs(state.rawVolumeReg)
                val gain = if (state.isHighGain) strings.get("gain_high_label") else strings.get("gain_low_label")
                "Vol ${state.volumeIndex}/60 ($db)  |  $gain"
            } else {
                strings.get("preset_save_disconnected")
            },
            style = MaterialTheme.typography.bodySmall,
            color = cs.onSurfaceVariant
        )
        OutlinedTextField(
            value = newPresetName,
            onValueChange = {
                newPresetName = it.take(80)
                validationError = null
            },
            modifier = Modifier.fillMaxWidth(),
            label = { Text(strings.get("preset_name_label")) },
            placeholder = { Text(strings.get("preset_name_placeholder")) },
            singleLine = true,
            enabled = state.hasDeviceState
        )
        validationError?.let {
            Text(it, style = MaterialTheme.typography.bodySmall, color = cs.error)
        }
        Button(
            onClick = {
                val trimmed = newPresetName.trim()
                if (trimmed.isEmpty()) {
                    validationError = strings.get("preset_name_empty_error")
                } else {
                    onSavePreset(trimmed)
                    newPresetName = ""
                }
            },
            enabled = state.hasDeviceState && !state.isSyncing,
            modifier = Modifier.fillMaxWidth().pointerHoverIcon(PointerIcon.Hand)
        ) {
            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(8.dp))
            Text(strings.get("action_save_preset"))
        }
    }
}

@Composable
private fun SelectedPresetDetailCard(
    preset: DacPreset,
    canApply: Boolean,
    onApply: () -> Unit,
    onExport: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val strings = LocalDesktopStrings.current
    val filterNames = strings.digitalFilterNames()
    SectionCard(containerColor = cs.surfaceContainer) {
        Text(
            text = strings.get("preset_selected_title"),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = cs.onSurface
        )
        Text(
            text = preset.name,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Bold,
            color = cs.primary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        InfoRow(strings.get("info_volume"), "${preset.volumeIndex}/60 (${Cs43198Spec.formatDbFs(preset.volumeRegister)})")
        InfoRow(strings.get("info_balance"), Cs43198Spec.formatBalanceDb(preset.balanceBaseValue))
        InfoRow(strings.get("setting_gain"), if (preset.isHighGain) strings.get("gain_high_compact") else strings.get("gain_low_compact"))
        InfoRow(strings.get("info_filter"), filterNames.getOrElse(preset.digitalFilterPos) { strings.get("status_unknown") })
        val ledNames = strings.ledModeNames()
        InfoRow(strings.get("info_led"), ledNames.getOrElse(preset.ledPos) { strings.get("status_unknown") })
        Row(horizontalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.padding(top = 4.dp)) {
            FilledTonalButton(
                onClick = onApply,
                enabled = canApply,
                shape = DesktopConnectedShapes.horizontalButtonShape(0, 2),
                modifier = Modifier.weight(1f).pointerHoverIcon(PointerIcon.Hand)
            ) { Text(strings.get("action_apply")) }
            OutlinedButton(
                onClick = onExport,
                shape = DesktopConnectedShapes.horizontalButtonShape(1, 2),
                modifier = Modifier.weight(1f).pointerHoverIcon(PointerIcon.Hand)
            ) { Text(strings.get("action_export")) }
        }
    }
}

@Composable
private fun PresetListContent(
    state: DacUiState,
    presets: List<DacPreset>,
    selectedPreset: DacPreset?,
    onSelectPreset: (DacPreset?) -> Unit,
    onApplyPreset: (DacPreset) -> Unit,
    onDeletePreset: (DacPreset) -> Unit,
    onImportPreset: (File) -> Unit,
    onExportPreset: (File, DacPreset) -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val strings = LocalDesktopStrings.current
    val pickerScope = rememberCoroutineScope()
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        PaneHeader(strings.get("tab_presets"), strings.format("presets_saved_count", presets.size))
        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            OutlinedButton(
                onClick = {
                    pickerScope.launch {
                        DesktopFilePicker.pickPresetToImport(
                            title = strings.get("picker_import_preset")
                        )?.let(onImportPreset)
                    }
                },
                shape = DesktopConnectedShapes.horizontalButtonShape(0, 2),
                modifier = Modifier.pointerHoverIcon(PointerIcon.Hand)
            ) {
                Icon(Icons.Filled.FileDownload, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(strings.get("action_import_json"))
            }
            OutlinedButton(
                onClick = {
                    val target = selectedPreset ?: presets.singleOrNull()
                    if (target != null) {
                        pickerScope.launch {
                            DesktopFilePicker.pickPresetToExport(
                                title = strings.get("picker_export_preset"),
                                suggestedName = "${target.name.replace(Regex("[^A-Za-z0-9._-]"), "_")}.json"
                            )?.let { file ->
                                onExportPreset(file.withJsonExtension(), target)
                            }
                        }
                    }
                },
                enabled = selectedPreset != null || presets.size == 1,
                shape = DesktopConnectedShapes.horizontalButtonShape(1, 2),
                modifier = Modifier.pointerHoverIcon(PointerIcon.Hand)
            ) {
                Icon(Icons.Filled.FileUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(strings.get("action_export"))
            }
        }
    }

    if (presets.isEmpty()) {
        Surface(shape = CardShape, color = cs.surfaceContainer) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Outlined.Tune, contentDescription = null, tint = cs.primary, modifier = Modifier.size(32.dp))
                Text(strings.get("presets_empty_title"), style = MaterialTheme.typography.titleMedium, color = cs.onSurface)
                Text(
                    text = strings.get("presets_empty_desc"),
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant
                )
            }
        }
    } else {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            presets.forEachIndexed { index, preset ->
                val isSelected = selectedPreset?.name == preset.name
                val isActive = state.activePresetName == preset.name
                val isStartup = state.startupPresetName == preset.name
                val rowBg by animateColorAsState(
                    targetValue = if (isSelected) cs.secondaryContainer else cs.surfaceContainer,
                    animationSpec = DesktopMotion.fastEffectsSpec(),
                    label = "presetRowBg"
                )
                Surface(
                    onClick = { onSelectPreset(if (isSelected) null else preset) },
                    shape = DesktopConnectedShapes.verticalItemShape(index, presets.size),
                    color = rowBg,
                    modifier = Modifier.fillMaxWidth().pointerHoverIcon(PointerIcon.Hand)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = preset.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = if (isActive) FontWeight.Bold else FontWeight.SemiBold,
                                    color = if (isSelected) cs.onSecondaryContainer else cs.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (isActive) {
                                    Text(
                                        text = strings.get("preset_active_badge"),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = cs.primary
                                    )
                                }
                                if (isStartup) {
                                    Text(
                                        text = strings.get("preset_startup_badge"),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isSelected) cs.onSecondaryContainer else cs.onSurfaceVariant
                                    )
                                }
                            }
                            Text(
                                text = "Vol ${preset.volumeIndex}/60  |  ${Cs43198Spec.formatBalanceDb(preset.balanceBaseValue)}  |  ${if (preset.isHighGain) strings.get("gain_high_label") else strings.get("gain_low_label")}",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (isSelected) cs.onSecondaryContainer else cs.onSurfaceVariant
                            )
                        }
                        FilledTonalButton(
                            onClick = { onApplyPreset(preset) },
                            enabled = state.hasDeviceState && !state.isSyncing,
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                            modifier = Modifier.pointerHoverIcon(PointerIcon.Hand)
                        ) {
                            Text(if (isActive) strings.get("preset_active_button") else strings.get("action_apply"))
                        }
                        IconButton(
                            onClick = { onDeletePreset(preset) },
                            modifier = Modifier.pointerHoverIcon(PointerIcon.Hand)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Delete,
                                contentDescription = strings.format("action_delete_preset", preset.name),
                                tint = cs.error
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsWorkspace(
    state: DacUiState,
    presets: List<DacPreset>,
    themeSettings: DesktopThemeSettings,
    customBannerPath: String?,
    onUpdateColorMode: (ColorMode) -> Unit,
    onUpdateKeyColor: (Int) -> Unit,
    onUpdateLanguage: (AppLanguage) -> Unit = {},
    onSelectBannerFile: (File) -> Unit,
    onClearBanner: () -> Unit,
    onUpdateVolumeLimit: (Int) -> Unit,
    onSetStartupPreset: (String) -> Unit,
    usbRuleInstalled: Boolean,
    isInstallingUsbRule: Boolean,
    onInstallUsbRule: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val themeMeta = LocalDesktopThemeMeta.current
    val strings = LocalDesktopStrings.current
    val pickerScope = rememberCoroutineScope()
    val primaryPaneColor = if (themeMeta.isAmoled) Color.Black else if (themeMeta.isDark) cs.surface else cs.surfaceContainerLowest
    var limit by remember(state.maxVolumeIndex) { mutableFloatStateOf(state.maxVolumeIndex.toFloat()) }
    val limitDb = Cs43198Spec.formatDbFs(DacVolume.registerValues[limit.roundToInt().coerceIn(10, 60)])

    val activeColorLabel = if (themeSettings.keyColor == DYNAMIC_KEY_COLOR) {
        val detected = themeMeta.systemAccent.color
        if (detected != null) {
            val hex = String.format(Locale.US, "#%06X", detected.toArgb() and 0xFFFFFF)
            strings.format("palette_system_detected", themeMeta.systemAccent.sourceLabel, hex)
        } else {
            strings.get("palette_system_fallback")
        }
    } else {
        keyColorOptions.firstOrNull { it.color.toArgb() == themeSettings.keyColor }
            ?.let { strings.keyColorLabel(it.name) }
            ?: strings.get("palette_custom")
    }

    RoundedPane(color = primaryPaneColor, isPrimary = true, modifier = Modifier.fillMaxSize()) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isWideSettings = maxWidth >= 900.dp
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                PaneHeader(strings.get("settings_title"), strings.get("settings_subtitle"))

                val languageOptions = AppLanguage.entries
                val languageLabels = languageOptions.map { strings.languageDisplayLabel(it) }
                val activeLanguageLabel = strings.languageDisplayLabel(themeSettings.language)

                DesktopExpressiveList(
                    title = strings.get("language_section"),
                    content = listOf {
                        DropdownSetting(
                            title = strings.get("language_title"),
                            value = activeLanguageLabel,
                            options = languageLabels,
                            enabled = true,
                            modifier = Modifier.padding(horizontal = 18.dp, vertical = 6.dp),
                            onSelected = { label ->
                                val idx = languageLabels.indexOf(label)
                                if (idx >= 0) onUpdateLanguage(languageOptions[idx])
                            }
                        )
                    }
                )

                DesktopExpressiveList(
                    title = strings.get("settings_color_palette"),
                    content = listOf {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = strings.get("settings_color_palette_desc"),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = cs.onSurfaceVariant,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(Modifier.width(12.dp))
                                Text(
                                    text = activeColorLabel,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = cs.primary,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                DesktopColorButton(
                                    name = strings.get("palette_system_dynamic"),
                                    color = themeMeta.systemAccent.color ?: fallbackDesktopSeedColor,
                                    isSelected = themeSettings.keyColor == DYNAMIC_KEY_COLOR,
                                    isDark = themeMeta.isDark,
                                    isAmoled = themeMeta.isAmoled,
                                    onClick = { onUpdateKeyColor(DYNAMIC_KEY_COLOR) }
                                )
                                keyColorOptions.forEach { option ->
                                    val colorArgb = option.color.toArgb()
                                    DesktopColorButton(
                                        name = strings.keyColorLabel(option.name),
                                        color = option.color,
                                        isSelected = themeSettings.keyColor == colorArgb,
                                        isDark = themeMeta.isDark,
                                        isAmoled = themeMeta.isAmoled,
                                        onClick = { onUpdateKeyColor(colorArgb) }
                                    )
                                }
                            }
                        }
                    }
                )

                DesktopExpressiveList(
                    title = strings.get("settings_theme_mode"),
                    content = listOf {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            ColorMode.entries.forEachIndexed { index, mode ->
                                val isSelected = themeSettings.colorMode == mode
                                val icon = when (mode) {
                                    ColorMode.SYSTEM -> Icons.Filled.Brightness4
                                    ColorMode.LIGHT -> Icons.Filled.Brightness7
                                    ColorMode.DARK -> Icons.Filled.Brightness3
                                    ColorMode.DARKAMOLED -> Icons.Filled.Brightness1
                                }
                                val animatedShape = rememberAnimatedHorizontalButtonShape(
                                    index = index,
                                    count = ColorMode.entries.size,
                                    selected = isSelected
                                )
                                val containerColor by animateColorAsState(
                                    targetValue = if (isSelected) cs.primaryContainer else cs.surfaceContainerHigh,
                                    animationSpec = DesktopMotion.fastEffectsSpec(),
                                    label = "themeModeBg"
                                )
                                val contentColor by animateColorAsState(
                                    targetValue = if (isSelected) cs.onPrimaryContainer else cs.onSurfaceVariant,
                                    animationSpec = DesktopMotion.fastEffectsSpec(),
                                    label = "themeModeFg"
                                )
                                Surface(
                                    onClick = { onUpdateColorMode(mode) },
                                    shape = animatedShape,
                                    color = containerColor,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .semantics {
                                            role = Role.RadioButton
                                            selected = isSelected
                                        }
                                        .pointerHoverIcon(PointerIcon.Hand)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxSize().padding(horizontal = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center
                                    ) {
                                        Icon(
                                            imageVector = icon,
                                            contentDescription = null,
                                            tint = contentColor,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            text = strings.colorModeLabel(mode),
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                            color = contentColor,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                    }
                )

                DesktopExpressiveList(
                    title = strings.get("settings_banner_section"),
                    content = listOf {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(18.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(18.dp)
                        ) {
                            DesktopBannerCard(
                                customBannerPath = customBannerPath,
                                modifier = Modifier.width(240.dp).height(135.dp),
                                onClick = {
                                    pickerScope.launch {
                                        DesktopFilePicker.pickBannerImage(
                                            title = strings.get("picker_select_banner")
                                        )?.let(onSelectBannerFile)
                                    }
                                }
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = strings.get("settings_header_banner"),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = cs.onSurface
                                )
                                Text(
                                    text = if (customBannerPath != null) {
                                        strings.format("settings_banner_custom_desc", File(customBannerPath).name)
                                    } else {
                                        strings.get("settings_banner_default_desc")
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = cs.onSurfaceVariant
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                    FilledTonalButton(
                                        onClick = {
                                            pickerScope.launch {
                                                DesktopFilePicker.pickBannerImage(
                                                    title = strings.get("picker_select_banner")
                                                )?.let(onSelectBannerFile)
                                            }
                                        },
                                        shape = DesktopConnectedShapes.horizontalButtonShape(0, 2),
                                        modifier = Modifier.pointerHoverIcon(PointerIcon.Hand)
                                    ) {
                                        Icon(Icons.Filled.Image, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(strings.get("action_choose_image_gif"))
                                    }
                                    OutlinedButton(
                                        onClick = onClearBanner,
                                        enabled = customBannerPath != null,
                                        shape = DesktopConnectedShapes.horizontalButtonShape(1, 2),
                                        modifier = Modifier.pointerHoverIcon(PointerIcon.Hand)
                                    ) {
                                        Text(strings.get("action_reset_default"))
                                    }
                                }
                            }
                        }
                    }
                )

                val keepHardwareLabel = strings.get("startup_keep_hardware")
                DesktopExpressiveList(
                    title = strings.get("settings_volume_startup_section"),
                    content = listOf(
                        {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(strings.get("settings_max_volume_limit"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = cs.onSurface)
                                    Text("${limit.roundToInt()} / 60 ($limitDb)", style = MaterialTheme.typography.bodySmall, color = cs.primary, fontWeight = FontWeight.SemiBold)
                                }
                                DesktopSlider(
                                    value = limit,
                                    onValueChange = { limit = it },
                                    onValueChangeFinished = { onUpdateVolumeLimit(limit.roundToInt()) },
                                    valueRange = 10f..60f,
                                    steps = 49
                                )
                            }
                        },
                        {
                            DropdownSetting(
                                title = strings.get("info_startup_preset"),
                                value = state.startupPresetName.ifEmpty { keepHardwareLabel },
                                options = listOf(keepHardwareLabel) + presets.map { it.name },
                                enabled = true,
                                modifier = Modifier.padding(horizontal = 18.dp, vertical = 6.dp),
                                onSelected = { onSetStartupPreset(if (it == keepHardwareLabel) "" else it) }
                            )
                        }
                    )
                )

                if (isWideSettings) {
                    Row(
                        modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Max),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        KeyboardShortcutsList(
                            modifier = Modifier.weight(1f).fillMaxHeight(),
                            fillHeight = true
                        )
                        LinuxUsbAccessList(
                            modifier = Modifier.weight(1f).fillMaxHeight(),
                            fillHeight = true,
                            usbRuleInstalled = usbRuleInstalled,
                            isInstallingUsbRule = isInstallingUsbRule,
                            onInstallUsbRule = onInstallUsbRule
                        )
                    }
                } else {
                    KeyboardShortcutsList(modifier = Modifier.fillMaxWidth())
                    LinuxUsbAccessList(
                        modifier = Modifier.fillMaxWidth(),
                        usbRuleInstalled = usbRuleInstalled,
                        isInstallingUsbRule = isInstallingUsbRule,
                        onInstallUsbRule = onInstallUsbRule
                    )
                }
            }
        }
    }
}

@Composable
private fun KeyboardShortcutsList(
    modifier: Modifier = Modifier,
    fillHeight: Boolean = false
) {
    val strings = LocalDesktopStrings.current
    DesktopExpressiveList(
        modifier = modifier,
        title = strings.get("settings_shortcuts_section"),
        fillItemHeight = fillHeight,
        content = listOf {
            Column(
                modifier = Modifier.fillMaxWidth().padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                InfoRow(strings.get("dac_controls_title"), "Ctrl + 1")
                InfoRow(strings.get("tab_presets"), "Ctrl + 2")
                InfoRow(strings.get("tab_settings"), "Ctrl + 3")
                InfoRow(strings.get("tab_about"), "Ctrl + 4")
                InfoRow(strings.get("shortcut_refresh_dac"), "Ctrl + R")
                InfoRow(strings.get("shortcut_dismiss_error"), "Esc")
            }
        }
    )
}

@Composable
private fun UsbRuleStatusBadge(installed: Boolean) {
    val cs = MaterialTheme.colorScheme
    val strings = LocalDesktopStrings.current
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = if (installed) cs.primaryContainer else cs.tertiaryContainer
    ) {
        Text(
            text = strings.get(if (installed) "usb_access_installed_badge" else "usb_access_not_installed_badge"),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = if (installed) cs.onPrimaryContainer else cs.onTertiaryContainer,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
private fun LinuxUsbAccessList(
    modifier: Modifier = Modifier,
    fillHeight: Boolean = false,
    usbRuleInstalled: Boolean,
    isInstallingUsbRule: Boolean,
    onInstallUsbRule: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val strings = LocalDesktopStrings.current
    val scope = rememberCoroutineScope()
    val isWindows = DesktopPlatform.isWindows
    val installingText = strings.get(
        if (isWindows) "windows_usb_driver_installing" else "usb_access_installing"
    )
    DesktopExpressiveList(
        modifier = modifier,
        title = strings.get(if (isWindows) "windows_usb_driver_title" else "linux_usb_access_title"),
        fillItemHeight = fillHeight,
        content = listOf {
            Column(
                modifier = Modifier.fillMaxWidth().padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    SectionTitle(
                        icon = Icons.Filled.Usb,
                        title = strings.get(if (isWindows) "windows_usb_driver_subtitle" else "linux_usb_rule_title"),
                        supporting = "IDs: 2FC6:F13A, 2FC6:F13B  |  $APP_VERSION_LABEL",
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(8.dp))
                    UsbRuleStatusBadge(installed = usbRuleInstalled)
                }
                Text(
                    text = strings.get(if (isWindows) "windows_usb_driver_full_desc" else "linux_usb_access_full_desc"),
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (!usbRuleInstalled) {
                        FilledTonalButton(
                            onClick = onInstallUsbRule,
                            enabled = !isInstallingUsbRule,
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                            modifier = Modifier.pointerHoverIcon(PointerIcon.Hand)
                        ) {
                            if (isInstallingUsbRule) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(installingText)
                            } else {
                                Icon(Icons.Filled.Usb, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    strings.get(
                                        if (isWindows) "action_install_usb_driver" else "action_enable_usb_access"
                                    )
                                )
                            }
                        }
                    } else {
                        OutlinedButton(
                            onClick = onInstallUsbRule,
                            enabled = !isInstallingUsbRule,
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                            modifier = Modifier.pointerHoverIcon(PointerIcon.Hand)
                        ) {
                            if (isInstallingUsbRule) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(installingText)
                            } else {
                                Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    strings.get(
                                        if (isWindows) "action_reinstall_usb_driver" else "action_reinstall_usb_access"
                                    )
                                )
                            }
                        }
                    }
                    if (isWindows) {
                        TextButton(
                            onClick = { openExternalUrl(WindowsDriverManager.OFFICIAL_DOWNLOAD_PAGE, scope) },
                            modifier = Modifier.pointerHoverIcon(PointerIcon.Hand)
                        ) {
                            Text(strings.get("action_open_driver_download_page"))
                        }
                    }
                }
            }
        }
    )
}

@Composable
private fun DesktopColorButton(
    name: String,
    color: Color,
    isSelected: Boolean,
    isDark: Boolean,
    isAmoled: Boolean,
    onClick: () -> Unit
) {
    val swatchScheme = rememberDynamicColorScheme(
        seedColor = color,
        isDark = isDark,
        isAmoled = isAmoled
    )
    val colorSpec = DesktopMotion.slowEffectsSpec<Color>()
    val surfaceContainer by animateColorAsState(swatchScheme.surfaceContainer, colorSpec, label = "paletteSurface")
    val primary by animateColorAsState(swatchScheme.primary, colorSpec, label = "palettePrimary")
    val onPrimary by animateColorAsState(swatchScheme.onPrimary, colorSpec, label = "paletteOnPrimary")
    val primaryContainer by animateColorAsState(swatchScheme.primaryContainer, colorSpec, label = "palettePrimaryContainer")
    val tertiaryContainer by animateColorAsState(swatchScheme.tertiaryContainer, colorSpec, label = "paletteTertiaryContainer")

    val innerCornerRadius by animateDpAsState(
        targetValue = if (isSelected) 21.dp else 14.dp,
        animationSpec = DesktopMotion.fastSpatialSpec(),
        label = "innerCornerRadius"
    )
    val scale by animateFloatAsState(
        targetValue = if (isSelected) 1.1f else 1.0f,
        animationSpec = DesktopMotion.fastSpatialSpec(),
        label = "colorButtonScale"
    )

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = surfaceContainer,
        modifier = Modifier
            .size(64.dp)
            .semantics {
                role = Role.RadioButton
                selected = isSelected
            }
            .pointerHoverIcon(PointerIcon.Hand)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Canvas(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(innerCornerRadius))
            ) {
                drawRect(
                    color = primaryContainer,
                    topLeft = Offset(0f, 0f),
                    size = Size(size.width, size.height / 2f)
                )
                drawRect(
                    color = tertiaryContainer,
                    topLeft = Offset(0f, size.height / 2f),
                    size = Size(size.width, size.height / 2f)
                )
            }

            Box(
                modifier = Modifier.graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                },
                contentAlignment = Alignment.Center
            ) {
                AnimatedVisibility(
                    visible = isSelected,
                    enter = fadeIn(DesktopMotion.fastEffectsSpec()) + scaleIn(DesktopMotion.fastSpatialSpec(), initialScale = 0.8f),
                    exit = fadeOut(DesktopMotion.fastEffectsSpec()) + scaleOut(DesktopMotion.fastSpatialSpec(), targetScale = 0.8f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(50.dp)
                            .border(2.dp, primary, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(primary, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = name,
                                tint = onPrimary,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }
                AnimatedVisibility(
                    visible = !isSelected,
                    enter = fadeIn(DesktopMotion.fastEffectsSpec()) + scaleIn(DesktopMotion.fastSpatialSpec(), initialScale = 0.8f),
                    exit = fadeOut(DesktopMotion.fastEffectsSpec()) + scaleOut(DesktopMotion.fastSpatialSpec(), targetScale = 0.8f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(18.dp)
                            .background(primary, CircleShape)
                    )
                }
            }
        }
    }
}

@Composable
internal fun RoundedPane(
    color: Color,
    isPrimary: Boolean = true,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val themeMeta = LocalDesktopThemeMeta.current
    val border = if (themeMeta.isAmoled) {
        BorderStroke(1.dp, cs.outlineVariant.copy(alpha = if (isPrimary) 0.42f else 0.32f))
    } else {
        null
    }
    Surface(
        modifier = modifier,
        shape = PaneShape,
        color = color,
        border = border,
        content = content
    )
}

@Composable
internal fun PaneHeader(title: String, subtitle: String) {
    val cs = MaterialTheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = cs.onSurface
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = cs.onSurfaceVariant
        )
    }
}

@Composable
private fun SectionCard(
    containerColor: Color = if (LocalDesktopThemeMeta.current.isDark) {
        MaterialTheme.colorScheme.surfaceContainer
    } else {
        MaterialTheme.colorScheme.surfaceContainerLow
    },
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = CardShape,
        color = containerColor
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            content = content
        )
    }
}

@Composable
private fun DropdownSetting(
    title: String,
    value: String,
    options: List<String>,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    onSelected: (String) -> Unit
) {
    val cs = MaterialTheme.colorScheme
    var expanded by remember { mutableStateOf(false) }
    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded && enabled) 180f else 0f,
        animationSpec = DesktopMotion.fastSpatialSpec(),
        label = "dropdownChevron"
    )
    Box(modifier = modifier) {
        Surface(
            onClick = { if (enabled) expanded = true },
            enabled = enabled,
            shape = RoundedCornerShape(12.dp),
            color = Color.Transparent,
            modifier = Modifier.fillMaxWidth().pointerHoverIcon(PointerIcon.Hand)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, color = cs.onSurface)
                    AnimatedContent(
                        targetState = value,
                        transitionSpec = {
                            (fadeIn(DesktopMotion.fastEffectsSpec()) togetherWith fadeOut(DesktopMotion.fastEffectsSpec()))
                                .using(SizeTransform(sizeAnimationSpec = { _, _ -> DesktopMotion.fastSpatialSpec() }))
                        },
                        label = "dropdownSelection"
                    ) { label ->
                        Text(label, style = MaterialTheme.typography.bodySmall, color = cs.primary)
                    }
                }
                Icon(
                    imageVector = Icons.Filled.ExpandMore,
                    contentDescription = null,
                    tint = cs.onSurfaceVariant,
                    modifier = Modifier.graphicsLayer { rotationZ = chevronRotation }
                )
            }
        }
        DropdownMenu(expanded = expanded && enabled, onDismissRequest = { expanded = false }) {
            options.forEach { option ->
                DropdownMenuItem(
                    text = { Text(option) },
                    onClick = {
                        expanded = false
                        onSelected(option)
                    }
                )
            }
        }
    }
}

@Composable
private fun SectionTitle(
    icon: ImageVector,
    title: String,
    supporting: String,
    modifier: Modifier = Modifier
) {
    val cs = MaterialTheme.colorScheme
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Surface(shape = RoundedCornerShape(12.dp), color = cs.secondaryContainer) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = cs.onSecondaryContainer,
                modifier = Modifier.padding(9.dp).size(19.dp)
            )
        }
        Column {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = cs.onSurface)
            Text(supporting, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
        }
    }
}

@Composable
private fun ErrorBanner(
    message: String,
    isConnected: Boolean,
    showInstallUsbAction: Boolean = false,
    isInstallingUsbRule: Boolean = false,
    onInstallUsbRule: () -> Unit = {},
    onRetry: () -> Unit,
    onDismiss: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val strings = LocalDesktopStrings.current
    Surface(
        color = cs.errorContainer,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(Icons.Filled.ErrorOutline, contentDescription = null, tint = cs.onErrorContainer, modifier = Modifier.size(18.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = cs.onErrorContainer,
                modifier = Modifier.weight(1f)
            )
            if (showInstallUsbAction) {
                val isWindows = DesktopPlatform.isWindows
                FilledTonalButton(
                    onClick = onInstallUsbRule,
                    enabled = !isInstallingUsbRule,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier.pointerHoverIcon(PointerIcon.Hand)
                ) {
                    if (isInstallingUsbRule) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(14.dp),
                            strokeWidth = 2.dp
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            strings.get(
                                if (isWindows) "windows_usb_driver_installing" else "usb_access_installing"
                            )
                        )
                    } else {
                        Text(
                            strings.get(
                                if (isWindows) "action_install_usb_driver" else "action_enable_usb_access"
                            )
                        )
                    }
                }
            }
            TextButton(onClick = onRetry, modifier = Modifier.pointerHoverIcon(PointerIcon.Hand)) {
                Text(if (isConnected) strings.get("action_retry") else strings.get("action_scan"), color = cs.onErrorContainer, fontWeight = FontWeight.Bold)
            }
            TextButton(onClick = onDismiss, modifier = Modifier.pointerHoverIcon(PointerIcon.Hand)) {
                Text(strings.get("action_dismiss"), color = cs.onErrorContainer)
            }
        }
    }
}

private fun File.withJsonExtension(): File =
    if (name.endsWith(".json", ignoreCase = true)) this else File(parentFile, "$name.json")
