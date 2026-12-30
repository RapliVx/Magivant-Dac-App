package com.rapli.magivant.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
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
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.rapli.magivant.R
import com.rapli.magivant.ui.DacPreset
import com.rapli.magivant.ui.DacUiState
import com.rapli.magivant.usb.Cs43198Spec

@Composable
private fun localizedFilterShortLabels(): List<String> = listOf(
    stringResource(R.string.filter_fast_low_latency),
    stringResource(R.string.filter_fast_phase_comp),
    stringResource(R.string.filter_slow_low_latency),
    stringResource(R.string.filter_slow_phase_comp),
    stringResource(R.string.filter_nos)
)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MagivantPresetScreen(
    uiState: DacUiState,
    presetList: List<DacPreset>,
    bottomInnerPadding: Dp,
    onPresetSelected: (DacPreset) -> Unit,
    onNewClicked: () -> Unit,
    onImportClicked: () -> Unit,
    onExportClicked: (DacPreset?) -> Unit,
    onDeleteClicked: (List<DacPreset>) -> Unit,
    onScrollabilityChanged: (Boolean, Boolean) -> Unit = { _, _ -> }
) {
    val cs = MaterialTheme.colorScheme
    var selectedItems by remember(presetList) { mutableStateOf(setOf<DacPreset>()) }
    val isSelectionMode = selectedItems.isNotEmpty()
    val lazyListState = rememberLazyListState()
    val density = LocalDensity.current
    val minOverflowPx = with(density) { 48.dp.roundToPx() }
    val navbarClearancePx = with(density) { (bottomInnerPadding + 24.dp).roundToPx() }
    val canScroll by remember(lazyListState, presetList.size, minOverflowPx, navbarClearancePx) {
        derivedStateOf {
            if (presetList.isEmpty()) return@derivedStateOf false
            val info = lazyListState.layoutInfo
            if (info.totalItemsCount == 0) return@derivedStateOf false
            val visible = info.visibleItemsInfo
            if (visible.isEmpty()) return@derivedStateOf false
            if (visible.size < info.totalItemsCount) return@derivedStateOf true
            val viewportHeight = info.viewportEndOffset - info.viewportStartOffset
            val lastItemBottom = visible.last().offset + visible.last().size
            val hasMeaningfulOverflow = lastItemBottom > (viewportHeight - navbarClearancePx + minOverflowPx)
            (lazyListState.canScrollForward || lazyListState.canScrollBackward) && hasMeaningfulOverflow
        }
    }
    val isAtTop by remember(lazyListState, presetList.size) {
        derivedStateOf {
            presetList.isEmpty() ||
                (lazyListState.firstVisibleItemIndex == 0 && lazyListState.firstVisibleItemScrollOffset == 0)
        }
    }
    LaunchedEffect(presetList.isEmpty(), canScroll, isAtTop) {
        if (presetList.isEmpty()) {
            onScrollabilityChanged(false, true)
        } else {
            onScrollabilityChanged(canScroll, isAtTop)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
        PresetActionHeader(
            uiState = uiState,
            isSelectionMode = isSelectionMode,
            selectedCount = selectedItems.size,
            onClearSelection = { selectedItems = emptySet() },
            onDeleteSelected = {
                onDeleteClicked(selectedItems.toList())
                selectedItems = emptySet()
            },
            onExportSelected = {
                if (selectedItems.size == 1) {
                    onExportClicked(selectedItems.first())
                    selectedItems = emptySet()
                }
            },
            onNewClicked = onNewClicked,
            onImportClicked = onImportClicked,
            onExportCurrentClicked = { onExportClicked(null) }
        )

        Spacer(modifier = Modifier.height(12.dp))

        if (presetList.isEmpty()) {
            EmptyPresetStateCard(
                canSave = uiState.hasDeviceState,
                onNewClicked = onNewClicked,
                onImportClicked = onImportClicked
            )
        } else {
            ExpressiveLazyList(
                modifier = Modifier.weight(1f),
                items = presetList,
                state = lazyListState,
                key = { it.name },
                contentPadding = PaddingValues(bottom = bottomInnerPadding + 24.dp),
                header = {
                    Text(
                        text = stringResource(R.string.presets_saved_header, presetList.size),
                        style = MaterialTheme.typography.titleSmall,
                        color = cs.primary,
                        modifier = Modifier.padding(start = 8.dp, bottom = 4.dp)
                    )
                }
            ) { _, preset ->
                val filterShortLabels = localizedFilterShortLabels()
                val isSelected = selectedItems.contains(preset)
                val isActive = uiState.activePresetName == preset.name
                val isStartup = uiState.startupPresetName == preset.name
                val regByte = preset.volumeRegister
                val dbText = Cs43198Spec.formatDbFs(regByte)
                val gainText = stringResource(if (preset.isHighGain) R.string.gain_high_compact else R.string.gain_low_compact)
                val filterText = filterShortLabels.getOrElse(preset.digitalFilterPos) {
                    "${stringResource(R.string.info_filter)} ${preset.digitalFilterPos}"
                }

                ExpressiveListItem(
                    onClick = {
                        if (isSelectionMode) {
                            selectedItems = if (isSelected) selectedItems - preset else selectedItems + preset
                        } else if (uiState.hasDeviceState) {
                            onPresetSelected(preset)
                        }
                    },
                    onLongClick = {
                        selectedItems = if (isSelected) selectedItems - preset else selectedItems + preset
                    },
                    leadingContent = {
                        Icon(
                            imageVector = if (isActive) Icons.Filled.CheckCircle else Icons.Outlined.Tune,
                            contentDescription = preset.name,
                            tint = if (isActive) cs.primary else cs.onSurfaceVariant
                        )
                    },
                    headlineContent = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = preset.name,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                                color = cs.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            if (isStartup) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = cs.secondaryContainer
                                ) {
                                    Text(
                                        text = stringResource(R.string.preset_auto_start_badge),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = cs.onSecondaryContainer,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                    },
                    supportingContent = {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "Vol ${preset.volumeIndex}/60 ($dbText) • $gainText",
                                style = MaterialTheme.typography.bodySmall,
                                color = cs.onSurfaceVariant
                            )
                            Text(
                                text = "$filterText • ${stringResource(R.string.info_balance)} ${Cs43198Spec.formatBalanceDb(preset.balanceBaseValue)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = cs.onSurfaceVariant
                            )
                        }
                    },
                    trailingContent = {
                        if (isSelectionMode) {
                            Checkbox(
                                checked = isSelected,
                                onCheckedChange = { checked ->
                                    selectedItems = if (checked) selectedItems + preset else selectedItems - preset
                                }
                            )
                        } else {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                IconButton(
                                    onClick = { onExportClicked(preset) },
                                    modifier = Modifier.size(40.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.FileUpload,
                                        contentDescription = stringResource(R.string.action_export_preset, preset.name),
                                        tint = cs.onSurfaceVariant
                                    )
                                }
                                FilledTonalButton(
                                    onClick = { onPresetSelected(preset) },
                                    enabled = uiState.hasDeviceState && !uiState.isSyncing,
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                ) {
                                    Text(
                                        text = stringResource(if (isActive) R.string.preset_active_button else R.string.action_apply),
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                }
                            }
                        }
                    }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun PresetActionHeader(
    uiState: DacUiState,
    isSelectionMode: Boolean,
    selectedCount: Int,
    onClearSelection: () -> Unit,
    onDeleteSelected: () -> Unit,
    onExportSelected: () -> Unit,
    onNewClicked: () -> Unit,
    onImportClicked: () -> Unit,
    onExportCurrentClicked: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    TonalCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp)
    ) {
        AnimatedContent(
            targetState = if (isSelectionMode) selectedCount else 0,
            contentKey = { it > 0 },
            transitionSpec = {
                (fadeIn(motion.fastEffectsSpec()) togetherWith fadeOut(motion.fastEffectsSpec()))
                    .using(SizeTransform(sizeAnimationSpec = { _, _ -> motion.defaultSpatialSpec() }))
            },
            label = "presetSelectionToolbar"
        ) { selectionCount ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (selectionCount > 0) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.presets_selected_count, selectionCount),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = cs.onSurface
                        )
                        TextButton(onClick = onClearSelection) {
                            Text(stringResource(R.string.action_cancel))
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = onDeleteSelected,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Delete,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.action_delete))
                        }
                        if (selectionCount == 1) {
                            OutlinedButton(
                                onClick = onExportSelected,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.FileUpload,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(stringResource(R.string.action_export_json))
                            }
                        }
                    }
                } else {
                    val filterShortLabels = localizedFilterShortLabels()
                    val currentDb = Cs43198Spec.formatDbFs(uiState.rawVolumeReg)
                    val currentGain = stringResource(if (uiState.isHighGain) R.string.gain_high_compact else R.string.gain_low_compact)
                    Text(
                        text = stringResource(R.string.preset_current_settings),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = cs.onSurface
                    )
                    Text(
                        text = "Vol ${uiState.volumeIndex}/60 ($currentDb) • $currentGain • ${filterShortLabels.getOrElse(uiState.digitalFilterPos) { "${stringResource(R.string.info_filter)} 0" }}",
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant
                    )
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = onNewClicked,
                            enabled = uiState.hasDeviceState
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Add,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.action_save_preset), maxLines = 1, softWrap = false)
                        }
                        FilledTonalButton(
                            onClick = onImportClicked
                        ) {
                            Icon(
                                imageVector = Icons.Filled.FileDownload,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.action_import))
                        }
                        OutlinedButton(
                            onClick = onExportCurrentClicked,
                            enabled = uiState.hasDeviceState
                        ) {
                            Text(stringResource(R.string.action_export))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyPresetStateCard(
    canSave: Boolean,
    onNewClicked: () -> Unit,
    onImportClicked: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    TonalCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.GraphicEq,
                contentDescription = null,
                tint = cs.primary,
                modifier = Modifier.size(44.dp)
            )
            Text(
                text = stringResource(R.string.presets_empty_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = cs.onSurface
            )
            Text(
                text = stringResource(R.string.presets_android_empty_desc),
                style = MaterialTheme.typography.bodyMedium,
                color = cs.outline
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Button(onClick = onNewClicked, enabled = canSave) {
                    Text(stringResource(R.string.action_save_current_state))
                }
                OutlinedButton(onClick = onImportClicked) {
                    Text(stringResource(R.string.action_import_json))
                }
            }
        }
    }
}

@Composable
fun NewPresetInputDialog(
    onDismiss: () -> Unit,
    onSave: (String) -> Unit
) {
    val cs = MaterialTheme.colorScheme
    var presetName by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = cs.surfaceContainerHigh,
        titleContentColor = cs.onSurface,
        textContentColor = cs.onSurfaceVariant,
        title = { Text(stringResource(R.string.action_save_preset)) },
        text = {
            OutlinedTextField(
                value = presetName,
                onValueChange = { presetName = it.take(80) },
                label = { Text(stringResource(R.string.preset_name_label)) },
                placeholder = { Text(stringResource(R.string.preset_name_placeholder_example)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            Button(
                onClick = {
                    if (presetName.isNotBlank()) onSave(presetName.trim())
                },
                enabled = presetName.isNotBlank()
            ) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}
