package com.rapli.magivant.ui

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DoNotDisturbOn
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Usb
import androidx.compose.material.icons.filled.UsbOff
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import com.rapli.magivant.ui.components.MagivantSlider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.surfaceColorAtElevation
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.ImageLoader
import coil.compose.AsyncImage
import coil.decode.ImageDecoderDecoder
import coil.request.ImageRequest
import com.rapli.magivant.R
import com.rapli.magivant.ui.components.ExpressiveDropdownItem
import com.rapli.magivant.ui.components.ExpressiveList
import com.rapli.magivant.ui.components.ExpressiveLoadingDialog
import com.rapli.magivant.ui.components.ExpressiveSwitchItem
import com.rapli.magivant.ui.components.MagivantBottomBar
import com.rapli.magivant.ui.components.MagivantPresetScreen
import com.rapli.magivant.ui.components.MagivantTab
import com.rapli.magivant.ui.components.NewPresetInputDialog
import com.rapli.magivant.ui.components.TonalCard
import com.rapli.magivant.ui.theme.AppSettings
import com.rapli.magivant.ui.util.NavbarScrollState
import com.rapli.magivant.usb.Cs43198Spec
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun MagivantScreen(
    viewModel: MagivantViewModel,
    appSettings: AppSettings,
    onUpdateAppSettings: (AppSettings) -> Unit,
    onCheckDndPermission: (Boolean) -> Unit,
    onScanUsb: () -> Unit
) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("settings", Context.MODE_PRIVATE) }
    val state by viewModel.uiState.collectAsState()
    val presetList by viewModel.presets.collectAsState()
    val cs = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val effectsSpec = motion.fastEffectsSpec<Float>()
    val spatialSizeSpec = motion.defaultSpatialSpec<IntSize>()
    val tabOffsetSpec = motion.slowSpatialSpec<IntOffset>()
    val tabEffectsSpec = motion.slowEffectsSpec<Float>()
    val density = LocalDensity.current
    val tabOffset = with(density) { 16.dp.roundToPx() }
    val layoutDirection = if (LocalLayoutDirection.current == LayoutDirection.Rtl) -1 else 1

    var currentTab by rememberSaveable { mutableStateOf(MagivantTab.HOME) }
    var isScrollingDown by remember(currentTab, appSettings.isFloatingNavbar, density.density) { mutableStateOf(false) }
    var activeTabCanScroll by remember(currentTab) { mutableStateOf(false) }
    var activeTabIsAtTop by remember(currentTab) { mutableStateOf(true) }
    var showNewPresetDialog by remember { mutableStateOf(false) }

    val canHideNavbar = appSettings.isFloatingNavbar &&
        activeTabCanScroll &&
        !(currentTab == MagivantTab.PRESETS && presetList.isEmpty())

    val scrollState = remember(currentTab, density.density, appSettings.isFloatingNavbar) {
        with(density) { NavbarScrollState(showThreshold = 8.dp.toPx(), hideThreshold = 32.dp.toPx()) }
    }

    LaunchedEffect(canHideNavbar, activeTabIsAtTop, currentTab) {
        if (!canHideNavbar || activeTabIsAtTop) {
            isScrollingDown = scrollState.forceShow()
        }
    }

    var lastErrorMessage by remember { mutableStateOf(state.errorMessage) }
    LaunchedEffect(state.errorMessage) {
        state.errorMessage?.let { lastErrorMessage = it }
    }

    BackHandler(enabled = currentTab != MagivantTab.HOME) {
        currentTab = MagivantTab.HOME
    }

    val latestCanHideNavbar by rememberUpdatedState(canHideNavbar)
    val nestedScrollConnection = remember(scrollState) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (!latestCanHideNavbar) {
                    isScrollingDown = scrollState.forceShow()
                    return Offset.Zero
                }
                if (available.y > 0f) {
                    isScrollingDown = scrollState.onScroll(available.y, canHide = true)
                }
                return Offset.Zero
            }

            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (!latestCanHideNavbar) {
                    isScrollingDown = scrollState.forceShow()
                    return Offset.Zero
                }
                if (consumed.y < 0f && available.y == 0f) {
                    isScrollingDown = scrollState.onScroll(consumed.y, canHide = true)
                } else if (consumed.y > 0f) {
                    isScrollingDown = scrollState.onScroll(consumed.y, canHide = true)
                }
                return Offset.Zero
            }
        }
    }

    val onTabScrollabilityChanged: (MagivantTab, Boolean, Boolean) -> Unit = { tab, canScroll, isAtTop ->
        if (tab == currentTab) {
            activeTabCanScroll = canScroll
            activeTabIsAtTop = isAtTop
            if (!canScroll || isAtTop) {
                isScrollingDown = scrollState.forceShow()
            }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
        onResult = { uri ->
            uri?.let { viewModel.importPresetFromUri(context, it) }
        }
    )

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
        onResult = { uri ->
            viewModel.exportPreparedPreset(context, uri)
        }
    )

    ExpressiveLoadingDialog(
        visible = state.isSyncing,
        message = state.syncMessage.ifEmpty { stringResource(R.string.status_syncing) }
    )

    if (showNewPresetDialog) {
        NewPresetInputDialog(
            onDismiss = { showNewPresetDialog = false },
            onSave = { name ->
                viewModel.saveCurrentStateAsPreset(name)
                showNewPresetDialog = false
            }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                modifier = Modifier.background(cs.surface),
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color.Transparent,
                    scrolledContainerColor = Color.Transparent,
                    navigationIconContentColor = cs.onSurface,
                    titleContentColor = cs.onSurface,
                    actionIconContentColor = cs.onSurfaceVariant
                ),
                navigationIcon = {
                    Box(
                        modifier = Modifier
                            .padding(start = 12.dp, end = 4.dp)
                            .size(36.dp)
                            .clip(RoundedCornerShape(11.dp))
                            .background(cs.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_launcher_foreground),
                            contentDescription = "Leteciel Magivant Logo",
                            tint = cs.onPrimaryContainer,
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    scaleX = 1.45f
                                    scaleY = 1.45f
                                }
                        )
                    }
                },
                title = {
                    Column {
                        Text(
                            text = when (currentTab) {
                                MagivantTab.HOME -> "Magivant DAC"
                                MagivantTab.PRESETS -> stringResource(R.string.tab_presets)
                                MagivantTab.SETTINGS -> stringResource(R.string.tab_settings)
                                MagivantTab.ABOUT -> stringResource(R.string.tab_about)
                            },
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (state.isConnected) {
                                "CS43198 • FW v${state.firmwareVersion.ifEmpty { stringResource(R.string.status_unknown) }} • ${state.sampleRateText}"
                            } else {
                                stringResource(R.string.android_usb_disconnected_subtitle)
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (state.isConnected) {
                                cs.primary
                            } else {
                                cs.onSurfaceVariant
                            }
                        )
                    }
                },
                actions = {
                    if (state.isConnected) {
                        IconButton(onClick = { viewModel.manualResync() }) {
                            Icon(
                                imageVector = Icons.Filled.Refresh,
                                contentDescription = stringResource(R.string.action_refresh_status)
                            )
                        }
                    } else {
                        FilledTonalButton(
                            onClick = onScanUsb,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier.padding(end = 8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Usb,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.action_scan_usb),
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    }
                }
            )
        },
        bottomBar = {
            AnimatedVisibility(
                visible = !appSettings.isFloatingNavbar,
                enter = slideInVertically(
                    initialOffsetY = { it },
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = Spring.StiffnessMediumLow
                    )
                ) + expandVertically(
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = Spring.StiffnessMediumLow
                    )
                ),
                exit = slideOutVertically(
                    targetOffsetY = { it },
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = Spring.StiffnessMediumLow
                    )
                ) + shrinkVertically(
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = Spring.StiffnessMediumLow
                    )
                )
            ) {
                MagivantBottomBar(
                    currentTab = currentTab,
                    onTabSelected = { currentTab = it },
                    isFloating = false,
                    isFloatingGestureEnabled = appSettings.isFloatingNavbarGesture
                )
            }
        },
        contentWindowInsets = WindowInsets.safeDrawing.only(
            WindowInsetsSides.Top + WindowInsetsSides.Horizontal
        )
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .nestedScroll(nestedScrollConnection)
        ) {
            val bottomPadding by animateDpAsState(
                targetValue = if (appSettings.isFloatingNavbar) 96.dp else 16.dp,
                animationSpec = motion.defaultSpatialSpec(),
                label = "navigationContentPadding"
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                AnimatedVisibility(
                    visible = state.errorMessage != null,
                    enter = expandVertically(spatialSizeSpec) + fadeIn(effectsSpec),
                    exit = shrinkVertically(spatialSizeSpec) + fadeOut(effectsSpec)
                ) {
                    (state.errorMessage ?: lastErrorMessage)?.let { errMsg ->
                        ErrorStatusBanner(
                            message = errMsg,
                            isConnected = state.isConnected,
                            onRetry = {
                                if (state.isConnected) viewModel.manualResync() else onScanUsb()
                            },
                            onDismiss = { viewModel.clearError() }
                        )
                    }
                }

                AnimatedContent(
                    targetState = currentTab,
                    transitionSpec = {
                        val direction = (if (targetState.ordinal > initialState.ordinal) 1 else -1) * layoutDirection
                        (fadeIn(tabEffectsSpec) + slideInHorizontally(tabOffsetSpec) { direction * tabOffset }) togetherWith
                            (fadeOut(effectsSpec) + slideOutHorizontally(tabOffsetSpec) { -direction * tabOffset })
                    },
                    label = "magivantTabContent",
                    modifier = Modifier.weight(1f)
                ) { tab ->
                    when (tab) {
                        MagivantTab.HOME -> {
                            MagivantHomeScreen(
                                uiState = state,
                                appSettings = appSettings,
                                bottomInnerPadding = bottomPadding,
                                onScanUsb = onScanUsb,
                                onVolumeChanged = { viewModel.setVolume(it) },
                                onAdjustHalfDb = { viewModel.adjustVolumeByHalfDb(it) },
                                onBalanceChanged = { viewModel.setBalance(it) },
                                onGainChanged = { viewModel.setGain(it) },
                                onFilterChanged = { viewModel.setDigitalFilter(it) },
                                onLedChanged = { viewModel.setLed(it) },
                                onDndChanged = { onCheckDndPermission(it) },
                                onOpenPresetsTab = { currentTab = MagivantTab.PRESETS },
                                onQuickSavePreset = { showNewPresetDialog = true },
                                onScrollabilityChanged = { canScroll, isAtTop ->
                                    onTabScrollabilityChanged(tab, canScroll, isAtTop)
                                }
                            )
                        }
                        MagivantTab.PRESETS -> {
                            MagivantPresetScreen(
                                uiState = state,
                                presetList = presetList,
                                bottomInnerPadding = bottomPadding,
                                onPresetSelected = { preset ->
                                    viewModel.applyPreset(preset)
                                },
                                onNewClicked = { showNewPresetDialog = true },
                                onImportClicked = {
                                    importLauncher.launch(arrayOf("application/json", "*/*"))
                                },
                                onExportClicked = { preset ->
                                    if (viewModel.preparePresetExport(preset)) {
                                        val defaultFileName = preset?.let { "${it.name}.json" } ?: "Magivant_Custom.json"
                                        exportLauncher.launch(defaultFileName)
                                    }
                                },
                                onDeleteClicked = { toDelete ->
                                    viewModel.deletePresets(toDelete)
                                },
                                onScrollabilityChanged = { canScroll, isAtTop ->
                                    onTabScrollabilityChanged(tab, canScroll, isAtTop)
                                }
                            )
                        }
                        MagivantTab.SETTINGS -> {
                            MagivantSettingsScreen(
                                appSettings = appSettings,
                                uiState = state,
                                presets = presetList,
                                volumeTable = viewModel.appVolumeIntList,
                                bottomInnerPadding = bottomPadding,
                                onUpdateThemeMode = { mode ->
                                    prefs.edit().putInt("color_mode", mode.value).apply()
                                    onUpdateAppSettings(appSettings.copy(colorMode = mode))
                                },
                                onUpdateKeyColor = { colorInt ->
                                    prefs.edit().putInt("key_color", colorInt).apply()
                                    onUpdateAppSettings(appSettings.copy(keyColor = colorInt))
                                },
                                onUpdateDpiScale = { scale ->
                                    prefs.edit().putFloat("app_dpi", scale).apply()
                                    onUpdateAppSettings(appSettings.copy(dpiScale = scale))
                                },
                                onUpdateFloatingNavbar = { floating ->
                                    prefs.edit().putBoolean("floating_navbar", floating).apply()
                                    onUpdateAppSettings(appSettings.copy(isFloatingNavbar = floating))
                                },
                                onUpdateFloatingGesture = { gesture ->
                                    prefs.edit().putBoolean("floating_navbar_gesture", gesture).apply()
                                    onUpdateAppSettings(appSettings.copy(isFloatingNavbarGesture = gesture))
                                },
                                onUpdateClassicBanner = { classic ->
                                    prefs.edit().putBoolean("classic_banner", classic).apply()
                                    onUpdateAppSettings(appSettings.copy(isClassicBanner = classic))
                                },
                                onUpdateCustomHeaderUri = { uri ->
                                    onUpdateAppSettings(appSettings.copy(customHeaderUri = uri))
                                },
                                onUpdateMaxVolumeLimit = { maxVol ->
                                    viewModel.setMaxVolumeLimit(maxVol)
                                },
                                onUpdateStartupPreset = { presetName ->
                                    viewModel.setStartupPresetName(presetName)
                                },
                                onUpdateLanguage = { language ->
                                    prefs.edit().putString("app_language", language.tag).apply()
                                    onUpdateAppSettings(appSettings.copy(language = language))
                                },
                                onReportError = viewModel::showError,
                                onScrollabilityChanged = { canScroll, isAtTop ->
                                    onTabScrollabilityChanged(tab, canScroll, isAtTop)
                                }
                            )
                        }
                        MagivantTab.ABOUT -> {
                            MagivantAboutScreen(
                                bottomInnerPadding = bottomPadding,
                                onScrollabilityChanged = { canScroll, isAtTop ->
                                    onTabScrollabilityChanged(tab, canScroll, isAtTop)
                                }
                            )
                        }
                    }
                }
            }

            Box(modifier = Modifier.align(Alignment.BottomCenter)) {
                AnimatedVisibility(
                    visible = appSettings.isFloatingNavbar && (!isScrollingDown || !canHideNavbar),
                    enter = slideInVertically(
                        initialOffsetY = { it * 2 },
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioLowBouncy,
                            stiffness = Spring.StiffnessLow
                        )
                    ) + fadeIn(tween(400)),
                    exit = slideOutVertically(
                        targetOffsetY = { it * 2 },
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioNoBouncy,
                            stiffness = Spring.StiffnessLow
                        )
                    ) + fadeOut(tween(400))
                ) {
                    MagivantBottomBar(
                        currentTab = currentTab,
                        onTabSelected = { currentTab = it },
                        isFloating = true,
                        isFloatingGestureEnabled = appSettings.isFloatingNavbarGesture
                    )
                }
            }
        }
    }
}

@Composable
private fun ErrorStatusBanner(
    message: String,
    isConnected: Boolean,
    onRetry: () -> Unit,
    onDismiss: () -> Unit
) {
    TonalCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp),
        shape = RoundedCornerShape(16.dp),
        containerColor = MaterialTheme.colorScheme.errorContainer
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.ErrorOutline,
                contentDescription = stringResource(R.string.error_icon_desc),
                tint = MaterialTheme.colorScheme.onErrorContainer
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.weight(1f)
            )
            TextButton(onClick = onRetry) {
                Text(
                    text = stringResource(if (isConnected) R.string.action_retry else R.string.action_scan),
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    fontWeight = FontWeight.Bold
                )
            }
            TextButton(onClick = onDismiss) {
                Text(
                    text = stringResource(R.string.action_dismiss),
                    color = MaterialTheme.colorScheme.onErrorContainer
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun MagivantHomeScreen(
    uiState: DacUiState,
    appSettings: AppSettings,
    bottomInnerPadding: Dp,
    onScanUsb: () -> Unit,
    onVolumeChanged: (Int) -> Unit,
    onAdjustHalfDb: (Int) -> Unit,
    onBalanceChanged: (Int) -> Unit,
    onGainChanged: (Boolean) -> Unit,
    onFilterChanged: (Int) -> Unit,
    onLedChanged: (Int) -> Unit,
    onDndChanged: (Boolean) -> Unit,
    onOpenPresetsTab: () -> Unit,
    onQuickSavePreset: () -> Unit,
    onScrollabilityChanged: (Boolean, Boolean) -> Unit = { _, _ -> }
) {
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

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(listScrollState)
            .padding(
                start = 16.dp,
                end = 16.dp,
                top = 8.dp,
                bottom = bottomInnerPadding + 24.dp
            ),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        MagivantStatusBanner(
            uiState = uiState,
            appSettings = appSettings,
            onScanUsb = onScanUsb,
            onOpenPresetsTab = onOpenPresetsTab
        )

        AnimatedVisibility(
            visible = !uiState.isConnected,
            enter = expandVertically(MaterialTheme.motionScheme.defaultSpatialSpec()) + fadeIn(MaterialTheme.motionScheme.fastEffectsSpec()),
            exit = shrinkVertically(MaterialTheme.motionScheme.defaultSpatialSpec()) + fadeOut(MaterialTheme.motionScheme.fastEffectsSpec())
        ) {
            DisconnectedQuickCard(onScanUsb = onScanUsb)
        }

        VolumeAndBalanceCard(
            uiState = uiState,
            onVolumeChanged = onVolumeChanged,
            onAdjustHalfDb = onAdjustHalfDb,
            onBalanceChanged = onBalanceChanged,
            onQuickSavePreset = onQuickSavePreset
        )

        val filterTitles = listOf(
            stringResource(R.string.filter_title_fast_low_lat),
            stringResource(R.string.filter_title_fast_phase),
            stringResource(R.string.filter_title_slow_low_lat),
            stringResource(R.string.filter_title_slow_phase),
            stringResource(R.string.filter_title_nos)
        )
        val filterDescriptions = listOf(
            stringResource(R.string.filter_desc_fast_low_lat),
            stringResource(R.string.filter_desc_fast_phase),
            stringResource(R.string.filter_desc_slow_low_lat),
            stringResource(R.string.filter_desc_slow_phase),
            stringResource(R.string.filter_desc_nos)
        )
        ExpressiveList(
            title = stringResource(R.string.section_hardware_settings),
            content = listOf(
                {
                    ExpressiveSwitchItem(
                        icon = Icons.Filled.Bolt,
                        title = stringResource(R.string.gain_high_title),
                        summary = stringResource(
                            if (uiState.isHighGain) R.string.gain_high_summary else R.string.gain_low_summary
                        ),
                        checked = uiState.isHighGain,
                        enabled = uiState.isConnected && uiState.hasDeviceState,
                        onCheckedChange = onGainChanged
                    )
                },
                {
                    ExpressiveDropdownItem(
                        icon = Icons.Filled.GraphicEq,
                        title = stringResource(R.string.setting_digital_filter),
                        summary = filterDescriptions.getOrElse(uiState.digitalFilterPos) { "" },
                        items = filterTitles,
                        itemDescriptions = filterDescriptions,
                        enabled = uiState.isConnected && uiState.hasDeviceState,
                        selectedIndex = uiState.digitalFilterPos,
                        onItemSelected = onFilterChanged
                    )
                },
                {
                    val ledModeTitles = listOf(
                        stringResource(R.string.led_mode_on),
                        stringResource(R.string.led_mode_off_volatile),
                        stringResource(R.string.led_mode_off_persistent)
                    )
                    val ledModeDescriptions = listOf(
                        stringResource(R.string.led_mode_on_desc),
                        stringResource(R.string.led_mode_off_volatile_desc),
                        stringResource(R.string.led_mode_off_persistent_desc)
                    )
                    ExpressiveDropdownItem(
                        icon = Icons.Filled.LightMode,
                        title = stringResource(R.string.indicator_led),
                        summary = ledModeDescriptions.getOrElse(uiState.ledPos) { "" },
                        items = ledModeTitles,
                        itemDescriptions = ledModeDescriptions,
                        enabled = uiState.isConnected && uiState.hasDeviceState,
                        selectedIndex = uiState.ledPos,
                        onItemSelected = onLedChanged
                    )
                },
                {
                    ExpressiveSwitchItem(
                        icon = Icons.Filled.DoNotDisturbOn,
                        title = stringResource(R.string.setting_auto_dnd_title),
                        summary = stringResource(R.string.setting_auto_dnd_summary),
                        checked = uiState.isDndEnabled,
                        enabled = true,
                        onCheckedChange = onDndChanged
                    )
                }
            )
        )
    }
}

internal object MagivantImageLoader {
    @Volatile
    private var instance: ImageLoader? = null

    fun get(context: Context): ImageLoader {
        return instance ?: synchronized(this) {
            instance ?: ImageLoader.Builder(context.applicationContext)
                .components {
                    add(ImageDecoderDecoder.Factory())
                }
                .build()
                .also { instance = it }
        }
    }
}

@Composable
private fun MagivantStatusBanner(
    uiState: DacUiState,
    appSettings: AppSettings,
    onScanUsb: () -> Unit,
    onOpenPresetsTab: () -> Unit
) {
    val context = LocalContext.current
    val cs = MaterialTheme.colorScheme
    val imageLoader = remember(context) { MagivantImageLoader.get(context) }

    // Always use secondaryContainer for the primary status card so Light Mode retains rich accent color.
    val statusContainerColor = cs.secondaryContainer
    val statusContentColor = cs.onSecondaryContainer
    val telemetryContainerColor = cs.surfaceColorAtElevation(2.dp)

    if (appSettings.isClassicBanner) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            TonalCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(160.dp),
                shape = RoundedCornerShape(20.dp)
            ) {
                AsyncImage(
                    model = ImageRequest.Builder(context)
                        .data(appSettings.customHeaderUri ?: R.drawable.magivant_banner)
                        .crossfade(true)
                        .build(),
                    imageLoader = imageLoader,
                    contentDescription = "Leteciel Magivant Banner",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                TonalCard(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    shape = RoundedCornerShape(20.dp),
                    containerColor = statusContainerColor
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .clickable {
                                if (!uiState.isConnected) onScanUsb()
                            }
                    ) {
                        Icon(
                            imageVector = if (uiState.isConnected) Icons.Filled.GraphicEq else Icons.Filled.Usb,
                            contentDescription = null,
                            tint = statusContentColor.copy(alpha = 0.12f),
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .size(64.dp)
                                .offset(x = 8.dp, y = 8.dp)
                        )
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = if (uiState.isConnected) Icons.Filled.CheckCircle else Icons.Filled.UsbOff,
                                    contentDescription = null,
                                    tint = statusContentColor,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = stringResource(if (uiState.isConnected) R.string.status_connected else R.string.status_disconnected),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = statusContentColor
                                )
                            }
                            Text(
                                text = if (uiState.isConnected) uiState.sampleRateText else stringResource(R.string.action_tap_scan_usb),
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium,
                                color = statusContentColor.copy(alpha = 0.9f)
                            )
                            Text(
                                text = if (uiState.isConnected) {
                                    "FW v${uiState.firmwareVersion.ifEmpty { stringResource(R.string.status_unknown) }} • ${uiState.bridgeModeText}"
                                } else {
                                    "Comtrue 2FC6:F13B"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = statusContentColor.copy(alpha = 0.78f)
                            )
                        }
                    }
                }

                TonalCard(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    shape = RoundedCornerShape(20.dp),
                    containerColor = telemetryContainerColor
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .clickable { onOpenPresetsTab() }
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                            contentDescription = null,
                            tint = cs.primary.copy(alpha = 0.10f),
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .size(64.dp)
                                .offset(x = 8.dp, y = 8.dp)
                        )
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = Cs43198Spec.formatDbFs(uiState.rawVolumeReg),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = cs.onSurface
                            )
                            Text(
                                text = stringResource(R.string.status_output_format, Cs43198Spec.formatVrms(uiState.rawVolumeReg, uiState.isHighGain)),
                                style = MaterialTheme.typography.bodySmall,
                                color = cs.primary,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = if (uiState.activePresetName.isNotEmpty()) {
                                    stringResource(R.string.status_profile_format, uiState.activePresetName)
                                } else {
                                    stringResource(if (uiState.isHighGain) R.string.gain_high_compact else R.string.gain_low_compact)
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = cs.outline,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    } else {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(200.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            TonalCard(
                modifier = Modifier
                    .weight(0.58f)
                    .fillMaxHeight(),
                shape = RoundedCornerShape(20.dp)
            ) {
                AsyncImage(
                    model = ImageRequest.Builder(context)
                        .data(appSettings.customHeaderUri ?: R.drawable.magivant_banner)
                        .crossfade(true)
                        .build(),
                    imageLoader = imageLoader,
                    contentDescription = "Leteciel Magivant Banner",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }

            Column(
                modifier = Modifier
                    .weight(0.42f)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                TonalCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    shape = RoundedCornerShape(20.dp),
                    containerColor = statusContainerColor
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .clickable {
                                if (!uiState.isConnected) onScanUsb()
                            }
                    ) {
                        Icon(
                            imageVector = if (uiState.isConnected) Icons.Filled.GraphicEq else Icons.Filled.Usb,
                            contentDescription = null,
                            tint = statusContentColor.copy(alpha = 0.12f),
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .size(54.dp)
                                .offset(x = 6.dp, y = 6.dp)
                        )
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.Center
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = if (uiState.isConnected) Icons.Filled.CheckCircle else Icons.Filled.UsbOff,
                                    contentDescription = null,
                                    tint = statusContentColor,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = stringResource(if (uiState.isConnected) R.string.status_connected else R.string.status_disconnected),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = statusContentColor,
                                    maxLines = 1
                                )
                            }
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = if (uiState.isConnected) uiState.sampleRateText else stringResource(R.string.action_tap_scan_usb),
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = statusContentColor.copy(alpha = 0.9f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (uiState.isConnected) {
                                    "FW v${uiState.firmwareVersion.ifEmpty { stringResource(R.string.status_unknown) }}"
                                } else {
                                    "VID 2FC6 : PID F13B"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = statusContentColor.copy(alpha = 0.78f),
                                maxLines = 1
                            )
                        }
                    }
                }

                TonalCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    shape = RoundedCornerShape(20.dp),
                    containerColor = telemetryContainerColor
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .clickable { onOpenPresetsTab() }
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                            contentDescription = null,
                            tint = cs.primary.copy(alpha = 0.10f),
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .size(54.dp)
                                .offset(x = 6.dp, y = 6.dp)
                        )
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text(
                                text = Cs43198Spec.formatDbFs(uiState.rawVolumeReg),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = cs.onSurface,
                                maxLines = 1
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = Cs43198Spec.formatVrms(uiState.rawVolumeReg, uiState.isHighGain),
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = cs.primary,
                                maxLines = 1
                            )
                            Text(
                                text = stringResource(if (uiState.isHighGain) R.string.gain_high_compact else R.string.gain_low_compact),
                                style = MaterialTheme.typography.labelSmall,
                                color = cs.outline,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DisconnectedQuickCard(
    onScanUsb: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    TonalCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.UsbOff,
                contentDescription = null,
                tint = cs.primary,
                modifier = Modifier.size(28.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.dac_disconnected_card_title),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = cs.onSurface
                )
                Text(
                    text = stringResource(R.string.dac_disconnected_card_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.outline
                )
            }
            Button(onClick = onScanUsb) {
                Text(stringResource(R.string.action_scan_usb))
            }
        }
    }
}

@Composable
internal fun VolumeAndBalanceCard(
    uiState: DacUiState,
    onVolumeChanged: (Int) -> Unit,
    onAdjustHalfDb: (Int) -> Unit,
    onBalanceChanged: (Int) -> Unit,
    onQuickSavePreset: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val dbText = Cs43198Spec.formatDbFs(uiState.rawVolumeReg)
    val vrmsText = Cs43198Spec.formatVrms(uiState.rawVolumeReg, uiState.isHighGain)
    val regHex = String.format(Locale.US, "0x%02X", uiState.rawVolumeReg and 0xFF)

    ExpressiveList(
        title = stringResource(R.string.section_volume_balance),
        content = listOf(
            {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        itemVerticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f).widthIn(min = 160.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = if (uiState.rawVolumeReg == 0xFF) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                                contentDescription = stringResource(R.string.info_volume),
                                tint = cs.primary
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.volume_title_format, uiState.volumeIndex, uiState.maxVolumeIndex),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = cs.onSurface
                                )
                                Text(
                                    text = "$dbText • $vrmsText • Reg $regHex",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = cs.onSurfaceVariant
                                )
                            }
                        }

                        TextButton(onClick = onQuickSavePreset, enabled = uiState.hasDeviceState) {
                            Text(stringResource(R.string.action_save_preset), maxLines = 1, softWrap = false)
                        }
                    }

                    MagivantSlider(
                        value = uiState.volumeIndex.toFloat(),
                        isPending = uiState.isVolumePending,
                        onValueChange = { onVolumeChanged(it.roundToInt()) },
                        steps = (uiState.maxVolumeIndex - 1).coerceAtLeast(0),
                        valueRange = 0f..uiState.maxVolumeIndex.toFloat(),
                        enabled = uiState.isConnected && uiState.hasDeviceState
                    )

                    val stepButtonEnabled = uiState.isConnected && uiState.hasDeviceState && uiState.rawVolumeReg < 0xFF
                    val boostButtonEnabled = uiState.isConnected && uiState.hasDeviceState &&
                        uiState.rawVolumeReg > com.rapli.magivant.usb.DacVolume.registerValues[uiState.maxVolumeIndex]
                    val muteButtonEnabled = uiState.isConnected && uiState.hasDeviceState && uiState.rawVolumeReg != 0xFF
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { onAdjustHalfDb(-1) },
                            enabled = stepButtonEnabled,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Remove,
                                contentDescription = stringResource(R.string.action_attenuate_half_db),
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("-0.5 dB")
                        }

                        FilledTonalButton(
                            onClick = { onVolumeChanged(0) },
                            enabled = muteButtonEnabled,
                            modifier = Modifier.weight(0.9f)
                        ) {
                            Text(stringResource(R.string.action_mute))
                        }

                        OutlinedButton(
                            onClick = { onAdjustHalfDb(1) },
                            enabled = boostButtonEnabled,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Add,
                                contentDescription = stringResource(R.string.action_boost_half_db),
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("+0.5 dB")
                        }
                    }
                }
            },
            {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = stringResource(R.string.channel_trim_title),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = cs.onSurface
                            )
                            Text(
                                text = Cs43198Spec.formatBalanceDb(uiState.balanceBaseValue),
                                style = MaterialTheme.typography.bodySmall,
                                color = cs.onSurfaceVariant
                            )
                        }

                        if (uiState.balanceBaseValue != 0) {
                            TextButton(
                                onClick = { onBalanceChanged(0) },
                                enabled = uiState.isConnected && uiState.hasDeviceState
                            ) {
                                Text(stringResource(R.string.action_center_zero_db))
                            }
                        }
                    }

                    MagivantSlider(
                        value = uiState.balanceBaseValue.toFloat().coerceIn(-10f, 10f),
                        isPending = uiState.isBalancePending,
                        onValueChange = { onBalanceChanged(it.roundToInt()) },
                        steps = 19,
                        valueRange = -10f..10f,
                        enabled = uiState.isConnected && uiState.hasDeviceState
                    )

                    val leftEnabled = uiState.isConnected && uiState.hasDeviceState && uiState.balanceBaseValue > -10
                    val centerEnabled = uiState.isConnected && uiState.hasDeviceState && uiState.balanceBaseValue != 0
                    val rightEnabled = uiState.isConnected && uiState.hasDeviceState && uiState.balanceBaseValue < 10
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { onBalanceChanged((uiState.balanceBaseValue - 1).coerceAtLeast(-10)) },
                            enabled = leftEnabled,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(stringResource(R.string.action_left_bias))
                        }
                        FilledTonalButton(
                            onClick = { onBalanceChanged(0) },
                            enabled = centerEnabled,
                            modifier = Modifier.weight(0.9f)
                        ) {
                            Text("0.0 dB")
                        }
                        OutlinedButton(
                            onClick = { onBalanceChanged((uiState.balanceBaseValue + 1).coerceAtMost(10)) },
                            enabled = rightEnabled,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(stringResource(R.string.action_right_bias))
                        }
                    }
                }
            }
        )
    )
}
