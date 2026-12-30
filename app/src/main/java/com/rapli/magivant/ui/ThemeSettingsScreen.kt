package com.rapli.magivant.ui

import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Brightness1
import androidx.compose.material.icons.filled.Brightness3
import androidx.compose.material.icons.filled.Brightness4
import androidx.compose.material.icons.filled.Brightness7
import androidx.compose.material.icons.filled.FormatSize
import androidx.compose.material.icons.filled.Hearing
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.PlayCircleOutline
import androidx.compose.material.icons.filled.Swipe
import androidx.compose.material.icons.filled.ViewAgenda
import androidx.compose.material.icons.filled.ViewCarousel
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.materialkolor.rememberDynamicColorScheme
import com.rapli.magivant.ui.components.ExpressiveDropdownItem
import com.rapli.magivant.ui.components.ExpressiveList
import com.rapli.magivant.ui.components.MagivantImageCropDialog
import com.rapli.magivant.ui.components.MagivantSlider
import com.rapli.magivant.ui.components.MagivantTab
import com.rapli.magivant.ui.components.ExpressiveListItem
import com.rapli.magivant.ui.components.ExpressiveSwitchItem
import com.rapli.magivant.R
import com.rapli.magivant.i18n.AppLanguage
import com.rapli.magivant.ui.theme.AppSettings
import com.rapli.magivant.ui.theme.ColorMode
import com.rapli.magivant.ui.theme.LocalSystemLocales
import com.rapli.magivant.ui.theme.keyColorOptions
import com.rapli.magivant.ui.util.clearCustomHeaderImage
import com.rapli.magivant.ui.util.decodeHeaderBitmapForCrop
import com.rapli.magivant.ui.util.isAnimatedHeaderUri
import com.rapli.magivant.ui.util.saveCroppedHeaderBitmap
import com.rapli.magivant.ui.util.saveHeaderImage
import com.rapli.magivant.usb.Cs43198Spec
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun MagivantSettingsScreen(
    appSettings: AppSettings,
    uiState: DacUiState,
    presets: List<DacPreset>,
    volumeTable: List<Int>,
    bottomInnerPadding: Dp,
    onUpdateThemeMode: (ColorMode) -> Unit,
    onUpdateKeyColor: (Int) -> Unit,
    onUpdateDpiScale: (Float) -> Unit,
    onUpdateFloatingNavbar: (Boolean) -> Unit,
    onUpdateFloatingGesture: (Boolean) -> Unit,
    onUpdateClassicBanner: (Boolean) -> Unit,
    onUpdateCustomHeaderUri: (String?) -> Unit,
    onUpdateMaxVolumeLimit: (Int) -> Unit,
    onUpdateStartupPreset: (String) -> Unit,
    onUpdateLanguage: (AppLanguage) -> Unit = {},
    onReportError: (String) -> Unit,
    onScrollabilityChanged: (Boolean, Boolean) -> Unit = { _, _ -> }
) {
    val systemLocales = LocalSystemLocales.current
    val listScrollState = rememberScrollState()
    val minOverflowPx = with(LocalDensity.current) { 96.dp.roundToPx() }
    val canScroll by remember(listScrollState, minOverflowPx) {
        derivedStateOf { listScrollState.maxValue > minOverflowPx }
    }
    val isAtTop by remember(listScrollState) {
        derivedStateOf { listScrollState.value == 0 }
    }
    LaunchedEffect(canScroll, isAtTop) {
        onScrollabilityChanged(canScroll, isAtTop)
    }
    val context = LocalContext.current
    val cs = MaterialTheme.colorScheme
    val systemDark = isSystemInDarkTheme()
    val isDark = appSettings.colorMode.getDarkThemeValue(systemDark)
    val isAmoled = appSettings.colorMode == ColorMode.DARKAMOLED

    val scope = rememberCoroutineScope()
    var isSavingHeader by remember { mutableStateOf(false) }
    var pendingCropBitmap by remember { mutableStateOf<Bitmap?>(null) }

    val imagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) scope.launch {
            isSavingHeader = true
            try {
                if (context.isAnimatedHeaderUri(uri)) {
                    onUpdateCustomHeaderUri(context.saveHeaderImage(uri.toString()))
                } else {
                    pendingCropBitmap = context.decodeHeaderBitmapForCrop(uri)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                onReportError("Cannot open header image: ${e.message}")
            } finally {
                isSavingHeader = false
            }
        }
    }

    pendingCropBitmap?.let { bitmap ->
        MagivantImageCropDialog(
            sourceBitmap = bitmap,
            isSaving = isSavingHeader,
            onDismiss = {
                if (!isSavingHeader) pendingCropBitmap = null
            },
            onConfirm = { transformState ->
                scope.launch {
                    isSavingHeader = true
                    try {
                        val savedUri = context.saveCroppedHeaderBitmap(bitmap, transformState)
                        onUpdateCustomHeaderUri(savedUri)
                        pendingCropBitmap = null
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        onReportError("Cannot save header image: ${e.message}")
                    } finally {
                        isSavingHeader = false
                    }
                }
            }
        )
    }

    val themeOptions = listOf(
        ColorMode.SYSTEM to stringResource(R.string.mode_system),
        ColorMode.LIGHT to stringResource(R.string.mode_light),
        ColorMode.DARK to stringResource(R.string.mode_dark),
        ColorMode.DARKAMOLED to stringResource(R.string.mode_amoled)
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(listScrollState)
            .padding(
                start = 16.dp,
                end = 16.dp,
                top = 8.dp,
                bottom = bottomInnerPadding + 24.dp
            )
    ) {
        ThemePreviewCard(
            enableFloatingNav = appSettings.isFloatingNavbar,
            useClassicLayout = appSettings.isClassicBanner
        )

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = stringResource(R.string.settings_color_palette),
            style = MaterialTheme.typography.titleSmall,
            color = cs.primary,
            modifier = Modifier.padding(start = 16.dp, bottom = 8.dp)
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                ColorButton(
                    color = Color.Unspecified,
                    isSelected = appSettings.keyColor == 0,
                    isDark = isDark,
                    isAmoled = isAmoled,
                    onClick = { onUpdateKeyColor(0) }
                )
            }

            keyColorOptions.forEach { option ->
                val colorInt = option.color.toArgb()
                ColorButton(
                    color = option.color,
                    isSelected = appSettings.keyColor == colorInt,
                    isDark = isDark,
                    isAmoled = isAmoled,
                    onClick = { onUpdateKeyColor(colorInt) }
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        ExpressiveList(
            title = stringResource(R.string.settings_theme_mode),
            content = listOf {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween)
                ) {
                    themeOptions.forEachIndexed { index, (mode, label) ->
                        ToggleButton(
                            checked = appSettings.colorMode == mode,
                            onCheckedChange = {
                                if (it) onUpdateThemeMode(mode)
                            },
                            modifier = Modifier
                                .weight(1f)
                                .semantics { role = Role.RadioButton },
                            shapes = when (index) {
                                0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                                themeOptions.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                                else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                            }
                        ) {
                            Icon(
                                imageVector = when (mode) {
                                    ColorMode.SYSTEM -> Icons.Filled.Brightness4
                                    ColorMode.LIGHT -> Icons.Filled.Brightness7
                                    ColorMode.DARK -> Icons.Filled.Brightness3
                                    ColorMode.DARKAMOLED -> Icons.Filled.Brightness1
                                },
                                contentDescription = label
                            )
                        }
                    }
                }
            }
        )

        Spacer(modifier = Modifier.height(16.dp))

        ExpressiveList(
            title = stringResource(R.string.settings_layout_navigation),
            content = buildList {
                add {
                    ExpressiveSwitchItem(
                        icon = Icons.Filled.Image,
                        title = stringResource(R.string.setting_custom_header_title),
                        summary = stringResource(
                            if (appSettings.customHeaderUri != null) R.string.setting_custom_header_active
                            else R.string.setting_custom_header_default
                        ),
                        checked = appSettings.customHeaderUri != null,
                        enabled = !isSavingHeader,
                        onCheckedChange = { checked ->
                            if (checked) {
                                imagePickerLauncher.launch("image/*")
                            } else {
                                scope.launch {
                                    isSavingHeader = true
                                    try {
                                        context.clearCustomHeaderImage()
                                        onUpdateCustomHeaderUri(null)
                                    } catch (e: CancellationException) {
                                        throw e
                                    } catch (e: Exception) {
                                        onReportError("Cannot clear header image: ${e.message}")
                                    } finally {
                                        isSavingHeader = false
                                    }
                                }
                            }
                        }
                    )
                }

                if (appSettings.customHeaderUri != null) {
                    add {
                        ExpressiveListItem(
                            onClick = {
                                if (!isSavingHeader) imagePickerLauncher.launch("image/*")
                            },
                            headlineContent = { Text(stringResource(R.string.setting_select_image_gif_title), color = cs.onSurface) },
                            supportingContent = { Text(stringResource(R.string.setting_select_image_gif_summary), color = cs.onSurfaceVariant) },
                            leadingContent = {
                                Icon(Icons.Filled.Image, contentDescription = stringResource(R.string.picker_select_banner), tint = cs.primary)
                            }
                        )
                    }
                }

                add {
                    ExpressiveSwitchItem(
                        icon = Icons.Filled.ViewAgenda,
                        title = stringResource(R.string.setting_classic_banner_title),
                        summary = stringResource(
                            if (appSettings.isClassicBanner) R.string.setting_classic_banner_on
                            else R.string.setting_classic_banner_off
                        ),
                        checked = appSettings.isClassicBanner,
                        onCheckedChange = onUpdateClassicBanner
                    )
                }

                add {
                    ExpressiveSwitchItem(
                        icon = Icons.Filled.ViewCarousel,
                        title = stringResource(R.string.setting_floating_nav_title),
                        summary = stringResource(R.string.setting_floating_nav_summary),
                        checked = appSettings.isFloatingNavbar,
                        onCheckedChange = onUpdateFloatingNavbar
                    )
                }

                if (appSettings.isFloatingNavbar) {
                    add {
                        ExpressiveSwitchItem(
                            icon = Icons.Filled.Swipe,
                            title = stringResource(R.string.setting_swipe_tabs_title),
                            summary = stringResource(R.string.setting_swipe_tabs_summary),
                            checked = appSettings.isFloatingNavbarGesture,
                            onCheckedChange = onUpdateFloatingGesture
                        )
                    }
                }
            }
        )

        Spacer(modifier = Modifier.height(16.dp))

        val maxLimitReg = volumeTable.getOrElse(uiState.maxVolumeIndex) { 0x00 }
        val maxLimitDb = Cs43198Spec.formatDbFs(maxLimitReg)
        val startupChoices = listOf(stringResource(R.string.startup_keep_hardware)) + presets.map { it.name }
        val currentStartupIdx = if (uiState.startupPresetName.isEmpty()) {
            0
        } else {
            (presets.indexOfFirst { it.name == uiState.startupPresetName } + 1).coerceAtLeast(0)
        }

        ExpressiveList(
            title = stringResource(R.string.settings_volume_startup_section),
            content = listOf(
                {
                    ExpressiveListItem(
                        headlineContent = { Text(stringResource(R.string.settings_max_volume_limit), color = cs.onSurface) },
                        supportingContent = {
                            Column {
                                Text(
                                    text = stringResource(R.string.setting_volume_limit_format, uiState.maxVolumeIndex, maxLimitDb),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = cs.onSurfaceVariant
                                )
                                MagivantSlider(
                                    value = uiState.maxVolumeIndex.toFloat(),
                                    onValueChange = { onUpdateMaxVolumeLimit(it.roundToInt()) },
                                    steps = 49,
                                    valueRange = 10f..60f
                                )
                            }
                        },
                        leadingContent = {
                            Icon(Icons.Filled.Hearing, contentDescription = stringResource(R.string.settings_max_volume_limit), tint = cs.primary)
                        }
                    )
                },
                {
                    ExpressiveDropdownItem(
                        icon = Icons.Filled.PlayCircleOutline,
                        title = stringResource(R.string.info_startup_preset),
                        summary = stringResource(R.string.setting_startup_preset_summary),
                        items = startupChoices,
                        selectedIndex = currentStartupIdx,
                        onItemSelected = { index ->
                            val selectedName = if (index == 0) "" else startupChoices.getOrElse(index) { "" }
                            onUpdateStartupPreset(selectedName)
                        }
                    )
                }
            )
        )

        Spacer(modifier = Modifier.height(16.dp))

        val languageOptions = AppLanguage.entries
        val resolvedSystem = AppLanguage.resolve(AppLanguage.SYSTEM, systemLocales)
        val systemLabel = "${stringResource(R.string.language_system)} (${resolvedSystem.nativeName})"
        val languageLabels = languageOptions.map { option ->
            when (option) {
                AppLanguage.SYSTEM -> systemLabel
                AppLanguage.ENGLISH -> stringResource(R.string.language_english)
                AppLanguage.INDONESIAN -> stringResource(R.string.language_indonesian)
                AppLanguage.JAPANESE -> stringResource(R.string.language_japanese)
                AppLanguage.CHINESE_SIMPLIFIED -> stringResource(R.string.language_chinese_simplified)
                AppLanguage.KOREAN -> stringResource(R.string.language_korean)
                AppLanguage.SPANISH -> stringResource(R.string.language_spanish)
                AppLanguage.FRENCH -> stringResource(R.string.language_french)
                AppLanguage.GERMAN -> stringResource(R.string.language_german)
                AppLanguage.PORTUGUESE -> stringResource(R.string.language_portuguese)
                AppLanguage.RUSSIAN -> stringResource(R.string.language_russian)
            }
        }
        val currentLanguageIndex = languageOptions.indexOf(appSettings.language).coerceAtLeast(0)

        ExpressiveList(
            title = stringResource(R.string.language_section),
            content = listOf {
                ExpressiveDropdownItem(
                    icon = Icons.Filled.Language,
                    title = stringResource(R.string.language_title),
                    summary = stringResource(R.string.language_system_summary),
                    items = languageLabels,
                    selectedIndex = currentLanguageIndex,
                    onItemSelected = { idx ->
                        onUpdateLanguage(languageOptions.getOrElse(idx) { AppLanguage.SYSTEM })
                    }
                )
            }
        )

        Spacer(modifier = Modifier.height(16.dp))

        ExpressiveList(
            title = stringResource(R.string.interface_scale),
            content = listOf {
                InterfaceScaleItem(
                    dpiScale = appSettings.dpiScale,
                    onUpdateDpiScale = onUpdateDpiScale
                )
            }
        )
    }
}

@Composable
internal fun InterfaceScaleItem(
    dpiScale: Float,
    onUpdateDpiScale: (Float) -> Unit
) {
    val cs = MaterialTheme.colorScheme
    var tempDpiScale by remember(dpiScale) { mutableFloatStateOf(dpiScale) }

    ExpressiveListItem(
        headlineContent = { Text(stringResource(R.string.setting_ui_scale), color = cs.onSurface) },
        supportingContent = {
            Column {
                Text("${(tempDpiScale * 100).roundToInt()}%", color = cs.onSurfaceVariant)
                MagivantSlider(
                    value = tempDpiScale,
                    onValueChange = { tempDpiScale = it },
                    onValueChangeFinished = {
                        // Keep density and the slider's bounds stable until the gesture ends.
                        val scale = ((tempDpiScale * 20).roundToInt() / 20f).coerceIn(0.75f, 1.25f)
                        if (scale != dpiScale) onUpdateDpiScale(scale)
                    },
                    steps = 9,
                    valueRange = 0.75f..1.25f
                )
            }
        },
        leadingContent = {
            Icon(Icons.Filled.FormatSize, contentDescription = stringResource(R.string.setting_ui_scale), tint = cs.primary)
        }
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ColorButton(
    color: Color,
    isSelected: Boolean,
    isDark: Boolean,
    isAmoled: Boolean,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    val motion = MaterialTheme.motionScheme
    val colorScheme = if (color == Color.Unspecified) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (isDark) dynamicDarkColorScheme(context)
            else dynamicLightColorScheme(context)
        } else {
            MaterialTheme.colorScheme
        }
    } else {
        rememberDynamicColorScheme(
            seedColor = color,
            isDark = isDark,
            isAmoled = isAmoled
        )
    }
    val colorSpec = motion.slowEffectsSpec<Color>()
    val surfaceContainer by animateColorAsState(colorScheme.surfaceContainer, colorSpec, label = "paletteSurface")
    val primary by animateColorAsState(colorScheme.primary, colorSpec, label = "palettePrimary")
    val onPrimary by animateColorAsState(colorScheme.onPrimary, colorSpec, label = "paletteOnPrimary")
    val primaryContainer by animateColorAsState(colorScheme.primaryContainer, colorSpec, label = "palettePrimaryContainer")
    val tertiaryContainer by animateColorAsState(colorScheme.tertiaryContainer, colorSpec, label = "paletteTertiaryContainer")

    val innerCornerRadius by animateDpAsState(
        targetValue = if (isSelected) 24.dp else 16.dp,
        animationSpec = motion.fastSpatialSpec(),
        label = "innerCornerRadius"
    )

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        color = surfaceContainer,
        modifier = Modifier.size(72.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Canvas(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(innerCornerRadius))
            ) {
                drawRect(
                    color = primaryContainer,
                    topLeft = Offset(0f, 0f),
                    size = Size(size.width, size.height / 2)
                )
                drawRect(
                    color = tertiaryContainer,
                    topLeft = Offset(0f, size.height / 2),
                    size = Size(size.width, size.height / 2)
                )
            }

            val scale by animateFloatAsState(
                targetValue = if (isSelected) 1.1f else 1.0f,
                animationSpec = motion.fastSpatialSpec(),
                label = "colorButtonScale"
            )
            Box(
                modifier = Modifier.graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                },
                contentAlignment = Alignment.Center
            ) {
                AnimatedVisibility(
                    visible = isSelected,
                    enter = fadeIn(motion.fastEffectsSpec()) + scaleIn(motion.fastSpatialSpec(), initialScale = 0.8f),
                    exit = fadeOut(motion.fastEffectsSpec()) + scaleOut(motion.fastSpatialSpec(), targetScale = 0.8f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .border(2.dp, primary, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(primary, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                tint = onPrimary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
                AnimatedVisibility(
                    visible = !isSelected,
                    enter = fadeIn(motion.fastEffectsSpec()) + scaleIn(motion.fastSpatialSpec(), initialScale = 0.8f),
                    exit = fadeOut(motion.fastEffectsSpec()) + scaleOut(motion.fastSpatialSpec(), targetScale = 0.8f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(20.dp)
                            .background(primary, CircleShape)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ThemePreviewCard(
    enableFloatingNav: Boolean,
    useClassicLayout: Boolean
) {
    val windowSize = LocalWindowInfo.current.containerSize
    val screenRatio = windowSize.width.coerceAtLeast(1).toFloat() / windowSize.height.coerceAtLeast(1)
    val colorScheme = MaterialTheme.colorScheme

    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.48f)
                .aspectRatio(screenRatio),
            color = colorScheme.surface,
            shape = RoundedCornerShape(24.dp),
            border = BorderStroke(2.dp, color = MaterialTheme.colorScheme.outlineVariant),
            shadowElevation = 8.dp
        ) {
            Column {
                Box(
                    modifier = Modifier
                        .height(56.dp)
                        .fillMaxWidth()
                        .background(colorScheme.surfaceContainer),
                    contentAlignment = Alignment.CenterStart
                ) {
                    Text(
                        text = "Magivant DAC",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .background(colorScheme.surface),
                    contentAlignment = Alignment.TopCenter
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (useClassicLayout) {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Surface(
                                    color = colorScheme.secondaryContainer,
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier.fillMaxWidth().height(72.dp)
                                ) {
                                    Box(modifier = Modifier.fillMaxSize().padding(12.dp), contentAlignment = Alignment.BottomStart) {
                                        Surface(color = colorScheme.primary, shape = RoundedCornerShape(4.dp), modifier = Modifier.width(36.dp).height(8.dp)) {}
                                    }
                                }
                                Surface(
                                    color = colorScheme.surfaceVariant,
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier.fillMaxWidth().height(56.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxSize().padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Box(modifier = Modifier.size(24.dp).background(colorScheme.primaryContainer, CircleShape))
                                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Surface(color = colorScheme.onSurfaceVariant.copy(alpha = 0.8f), shape = RoundedCornerShape(2.dp), modifier = Modifier.width(48.dp).height(6.dp)) {}
                                            Surface(color = colorScheme.onSurfaceVariant.copy(alpha = 0.4f), shape = RoundedCornerShape(2.dp), modifier = Modifier.width(32.dp).height(4.dp)) {}
                                        }
                                    }
                                }
                            }
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth().height(72.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Surface(
                                    color = colorScheme.secondaryContainer,
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier.weight(0.6f).fillMaxHeight()
                                ) {
                                    Box(modifier = Modifier.fillMaxSize().padding(12.dp), contentAlignment = Alignment.BottomStart) {
                                        Surface(color = colorScheme.primary, shape = RoundedCornerShape(4.dp), modifier = Modifier.width(36.dp).height(8.dp)) {}
                                    }
                                }
                                Column(
                                    modifier = Modifier.weight(0.4f).fillMaxHeight(),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Surface(color = colorScheme.surfaceVariant, shape = RoundedCornerShape(12.dp), modifier = Modifier.weight(1f).fillMaxWidth()) {}
                                    Surface(color = colorScheme.surfaceVariant, shape = RoundedCornerShape(12.dp), modifier = Modifier.weight(1f).fillMaxWidth()) {}
                                }
                            }

                            Surface(
                                color = colorScheme.surfaceVariant,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.fillMaxWidth().height(56.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxSize().padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Box(modifier = Modifier.size(24.dp).background(colorScheme.primaryContainer, CircleShape))
                                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Surface(color = colorScheme.onSurfaceVariant.copy(alpha = 0.8f), shape = RoundedCornerShape(2.dp), modifier = Modifier.width(48.dp).height(6.dp)) {}
                                        Surface(color = colorScheme.onSurfaceVariant.copy(alpha = 0.4f), shape = RoundedCornerShape(2.dp), modifier = Modifier.width(32.dp).height(4.dp)) {}
                                    }
                                }
                            }
                        }
                    }
                }

                ThemePreviewNavigation(
                    colorScheme = colorScheme,
                    isFloating = enableFloatingNav
                )
            }
        }
    }
}

@Composable
internal fun ThemePreviewNavigation(
    colorScheme: ColorScheme,
    isFloating: Boolean
) {
    Surface(
        modifier = Modifier
            .padding(horizontal = if (isFloating) 12.dp else 0.dp)
            .padding(bottom = if (isFloating) 12.dp else 0.dp)
            .fillMaxWidth()
            .height(if (isFloating) 40.dp else 48.dp),
        shape = if (isFloating) RoundedCornerShape(50) else RoundedCornerShape(0.dp),
        color = colorScheme.surfaceContainerHigh
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = if (isFloating) 8.dp else 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            MagivantTab.entries.forEach { destination ->
                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    val isSelected = destination == MagivantTab.HOME
                    val iconSize = if (isFloating) 14.dp else 16.dp
                    if (isSelected) {
                        Surface(
                            modifier = Modifier
                                .width(if (isFloating) 40.dp else 48.dp)
                                .height(if (isFloating) 24.dp else 28.dp),
                            shape = RoundedCornerShape(50),
                            color = colorScheme.primaryContainer
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = destination.iconSelected,
                                    contentDescription = stringResource(destination.labelRes),
                                    tint = colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(iconSize)
                                )
                            }
                        }
                    } else {
                        Icon(
                            imageVector = destination.iconNotSelected,
                            contentDescription = stringResource(destination.labelRes),
                            tint = colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                            modifier = Modifier.size(iconSize)
                        )
                    }
                }
            }
        }
    }
}
