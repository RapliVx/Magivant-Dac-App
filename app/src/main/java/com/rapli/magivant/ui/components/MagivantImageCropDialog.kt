package com.rapli.magivant.ui.components

import android.graphics.Bitmap
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.RotateLeft
import androidx.compose.material.icons.automirrored.filled.RotateRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.rapli.magivant.R
import com.rapli.magivant.image.CropAspectPreset
import com.rapli.magivant.image.CropDragHandle
import com.rapli.magivant.image.CropTransformState
import com.rapli.magivant.image.FrameRect
import com.rapli.magivant.image.ImageCropMath
import com.rapli.magivant.image.ViewportLayout
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

private enum class CropControlTab(val labelRes: Int, val icon: ImageVector) {
    RATIO(R.string.crop_tab_ratio, Icons.Filled.AspectRatio),
    ROTATE(R.string.crop_tab_rotate, Icons.Filled.Tune),
    SCALE(R.string.crop_tab_scale, Icons.Filled.ZoomIn)
}

@Composable
fun MagivantImageCropDialog(
    sourceBitmap: Bitmap,
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (CropTransformState) -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val imageBitmap = remember(sourceBitmap) { sourceBitmap.asImageBitmap() }
    val density = LocalDensity.current
    val haptics = LocalHapticFeedback.current
    val framePaddingPx = with(density) { 24.dp.toPx() }
    val handleRadiusPx = with(density) { 32.dp.toPx() }
    val minFramePx = with(density) { 56.dp.toPx() }

    var activeTab by remember { mutableStateOf(CropControlTab.RATIO) }
    var cropState by remember(sourceBitmap) {
        mutableStateOf(
            ImageCropMath.clamp(
                srcWidth = sourceBitmap.width,
                srcHeight = sourceBitmap.height,
                state = CropTransformState(aspectPreset = CropAspectPreset.BANNER_16_9)
            )
        )
    }
    // Monotonic visual angle prevents 270° -> 0° spin-back when pressing +90° four times.
    var baseQuarterTurns by remember(sourceBitmap) { mutableStateOf(0) }
    var isInteracting by remember { mutableStateOf(false) }
    var liveFreeFrame by remember { mutableStateOf<FrameRect?>(null) }
    var frozenFreeLayout by remember { mutableStateOf<ViewportLayout?>(null) }
    var canvasSize by remember { mutableStateOf(IntSize.Zero) }

    val latestState by rememberUpdatedState(cropState)
    val latestCanvasSize by rememberUpdatedState(canvasSize)
    val isFreeMode = cropState.aspectPreset == CropAspectPreset.FREE

    val targetAspect = ImageCropMath.resolveAspectRatio(sourceBitmap.width, sourceBitmap.height, cropState)
    val targetTotalAngle = baseQuarterTurns * 90f + cropState.fineRotationDegrees

    val motionSpec = if (isInteracting || liveFreeFrame != null) {
        snap<Float>()
    } else {
        spring(dampingRatio = 0.85f, stiffness = 420f)
    }
    val animOffsetX by animateFloatAsState(cropState.offsetX, motionSpec, label = "cropOffsetX")
    val animOffsetY by animateFloatAsState(cropState.offsetY, motionSpec, label = "cropOffsetY")
    val animZoom by animateFloatAsState(cropState.zoom, motionSpec, label = "cropZoom")
    val animAngle by animateFloatAsState(targetTotalAngle, motionSpec, label = "cropAngle")
    val animAspect by animateFloatAsState(targetAspect, motionSpec, label = "cropAspect")

    val scrimAlpha by animateFloatAsState(
        targetValue = if (isInteracting || liveFreeFrame != null) 0.50f else 0.68f,
        animationSpec = spring(dampingRatio = 0.9f, stiffness = 500f),
        label = "cropScrimAlpha"
    )
    val gridAlpha by animateFloatAsState(
        targetValue = if (isInteracting || liveFreeFrame != null) 0.55f else 0.22f,
        animationSpec = spring(dampingRatio = 0.9f, stiffness = 500f),
        label = "cropGridAlpha"
    )

    val (outputW, outputH) = ImageCropMath.computeOutputDimensions(
        srcWidth = sourceBitmap.width,
        srcHeight = sourceBitmap.height,
        state = ImageCropMath.clamp(sourceBitmap.width, sourceBitmap.height, cropState)
    )

    Dialog(
        onDismissRequest = { if (!isSaving) onDismiss() },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnClickOutside = false,
            decorFitsSystemWindows = false
        )
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = cs.surfaceContainerLowest
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onDismiss, enabled = !isSaving) {
                        Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.crop_cancel))
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.crop_banner_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = cs.onSurface
                        )
                        Text(
                            text = "$outputW × $outputH px",
                            style = MaterialTheme.typography.labelSmall,
                            color = cs.primary
                        )
                    }
                    IconButton(
                        enabled = !isSaving,
                        onClick = {
                            baseQuarterTurns = 0
                            liveFreeFrame = null
                            frozenFreeLayout = null
                            cropState = ImageCropMath.clamp(
                                sourceBitmap.width,
                                sourceBitmap.height,
                                CropTransformState(aspectPreset = cropState.aspectPreset)
                            )
                        }
                    ) {
                        Icon(Icons.Filled.RestartAlt, contentDescription = stringResource(R.string.crop_reset))
                    }
                    Spacer(Modifier.width(4.dp))
                    Button(
                        enabled = !isSaving,
                        onClick = {
                            val finalState = ImageCropMath.clamp(sourceBitmap.width, sourceBitmap.height, cropState)
                            onConfirm(finalState)
                        },
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                        modifier = Modifier.padding(end = 8.dp)
                    ) {
                        if (isSaving) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = cs.onPrimary
                            )
                        } else {
                            Text(stringResource(R.string.crop_apply))
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .background(Color(0xFF0B0B0E))
                        .onSizeChanged { canvasSize = it }
                        .pointerInput(sourceBitmap, framePaddingPx, isSaving) {
                            if (isSaving) return@pointerInput
                            detectTapGestures(
                                onDoubleTap = { tapOffset ->
                                    val cSize = latestCanvasSize
                                    if (cSize.width <= 0 || cSize.height <= 0) return@detectTapGestures
                                    val current = ImageCropMath.clamp(sourceBitmap.width, sourceBitmap.height, latestState)
                                    val layout = ImageCropMath.computeViewportLayout(
                                        srcWidth = sourceBitmap.width,
                                        srcHeight = sourceBitmap.height,
                                        state = current,
                                        canvasWidthPx = cSize.width.toFloat(),
                                        canvasHeightPx = cSize.height.toFloat(),
                                        framePaddingPx = framePaddingPx
                                    )
                                    val targetZoom = if (current.zoom > 1.35f) 1f else 2.2f
                                    cropState = ImageCropMath.applyPanAndZoom(
                                        srcWidth = sourceBitmap.width,
                                        srcHeight = sourceBitmap.height,
                                        state = current,
                                        layout = layout,
                                        panDeltaPxX = 0f,
                                        panDeltaPxY = 0f,
                                        zoomFactor = targetZoom / current.zoom,
                                        focalPxX = tapOffset.x,
                                        focalPxY = tapOffset.y,
                                        allowElasticOverscroll = false
                                    )
                                }
                            )
                        }
                        .pointerInput(sourceBitmap, framePaddingPx, handleRadiusPx, isFreeMode, isSaving) {
                            if (isSaving) return@pointerInput
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                val cSize = latestCanvasSize
                                if (cSize.width <= 0 || cSize.height <= 0) return@awaitEachGesture

                                val initialLayout = ImageCropMath.computeViewportLayout(
                                    srcWidth = sourceBitmap.width,
                                    srcHeight = sourceBitmap.height,
                                    state = latestState,
                                    canvasWidthPx = cSize.width.toFloat(),
                                    canvasHeightPx = cSize.height.toFloat(),
                                    framePaddingPx = framePaddingPx,
                                    useClampedOffsets = false
                                )
                                val initialHandle = if (isFreeMode) {
                                    ImageCropMath.hitTestHandle(down.position.x, down.position.y, initialLayout.frameRect, handleRadiusPx)
                                } else {
                                    CropDragHandle.NONE
                                }
                                val resizingFreeFrame = initialHandle != CropDragHandle.NONE && initialHandle != CropDragHandle.MOVE

                                if (resizingFreeFrame) {
                                    frozenFreeLayout = initialLayout
                                    liveFreeFrame = initialLayout.frameRect
                                } else {
                                    isInteracting = true
                                }

                                try {
                                    while (true) {
                                        val event = awaitPointerEvent()
                                        val pressed = event.changes.filter { it.pressed }
                                        if (pressed.isEmpty()) break

                                        if (resizingFreeFrame) {
                                            if (pressed.size == 1) {
                                                val change = pressed.first()
                                                val delta = change.position - change.previousPosition
                                                val baseLayout = frozenFreeLayout ?: initialLayout
                                                val currentFrame = liveFreeFrame ?: initialLayout.frameRect
                                                if (delta != Offset.Zero) {
                                                    liveFreeFrame = ImageCropMath.dragLiveFreeFrame(
                                                        srcWidth = sourceBitmap.width,
                                                        srcHeight = sourceBitmap.height,
                                                        layout = baseLayout,
                                                        currentFrame = currentFrame,
                                                        handle = initialHandle,
                                                        deltaPxX = delta.x,
                                                        deltaPxY = delta.y,
                                                        minFramePx = minFramePx
                                                    )
                                                    change.consume()
                                                }
                                            }
                                        } else {
                                            val zoomChange = event.calculateZoom()
                                            val panChange = event.calculatePan()
                                            val centroid = event.calculateCentroid(useCurrent = true)
                                            if (zoomChange != 1f || panChange != Offset.Zero) {
                                                val activeLayout = ImageCropMath.computeViewportLayout(
                                                    srcWidth = sourceBitmap.width,
                                                    srcHeight = sourceBitmap.height,
                                                    state = latestState,
                                                    canvasWidthPx = cSize.width.toFloat(),
                                                    canvasHeightPx = cSize.height.toFloat(),
                                                    framePaddingPx = framePaddingPx,
                                                    useClampedOffsets = false
                                                )
                                                val focalX = if (centroid == Offset.Unspecified) activeLayout.frameCenterX else centroid.x
                                                val focalY = if (centroid == Offset.Unspecified) activeLayout.frameCenterY else centroid.y
                                                cropState = ImageCropMath.applyPanAndZoom(
                                                    srcWidth = sourceBitmap.width,
                                                    srcHeight = sourceBitmap.height,
                                                    state = latestState,
                                                    layout = activeLayout,
                                                    panDeltaPxX = panChange.x,
                                                    panDeltaPxY = panChange.y,
                                                    zoomFactor = zoomChange,
                                                    focalPxX = focalX,
                                                    focalPxY = focalY,
                                                    allowElasticOverscroll = true
                                                )
                                                event.changes.forEach { it.consume() }
                                            }
                                        }
                                    }
                                } finally {
                                    if (resizingFreeFrame) {
                                        val finalFrame = liveFreeFrame
                                        val baseLayout = frozenFreeLayout
                                        if (finalFrame != null && baseLayout != null) {
                                            cropState = ImageCropMath.commitFreeFrame(
                                                srcWidth = sourceBitmap.width,
                                                srcHeight = sourceBitmap.height,
                                                state = latestState,
                                                layout = baseLayout,
                                                liveFrame = finalFrame
                                            )
                                        }
                                        liveFreeFrame = null
                                        frozenFreeLayout = null
                                    } else {
                                        isInteracting = false
                                        cropState = ImageCropMath.clamp(sourceBitmap.width, sourceBitmap.height, latestState)
                                    }
                                }
                            }
                        }
                ) {
                    if (canvasSize.width > 0 && canvasSize.height > 0) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val frozen = frozenFreeLayout
                            val layout = frozen ?: ImageCropMath.computeViewportLayout(
                                srcWidth = sourceBitmap.width,
                                srcHeight = sourceBitmap.height,
                                state = cropState.copy(
                                    offsetX = animOffsetX,
                                    offsetY = animOffsetY,
                                    zoom = animZoom
                                ),
                                canvasWidthPx = size.width,
                                canvasHeightPx = size.height,
                                framePaddingPx = framePaddingPx,
                                overrideAspectRatio = animAspect,
                                useClampedOffsets = false
                            )
                            val drawAngle = frozen?.totalRotationDegrees ?: animAngle
                            val frame = liveFreeFrame ?: layout.frameRect

                            clipRect {
                                withTransform({
                                    translate(left = layout.frameCenterX, top = layout.frameCenterY)
                                    rotate(degrees = drawAngle, pivot = Offset.Zero)
                                    scale(scaleX = layout.displayScale, scaleY = layout.displayScale, pivot = Offset.Zero)
                                    translate(left = -layout.offsetX, top = -layout.offsetY)
                                }) {
                                    drawImage(
                                        image = imageBitmap,
                                        dstOffset = IntOffset(
                                            x = (-sourceBitmap.width / 2f).roundToInt(),
                                            y = (-sourceBitmap.height / 2f).roundToInt()
                                        ),
                                        dstSize = IntSize(sourceBitmap.width, sourceBitmap.height)
                                    )
                                }
                            }

                            clipRect(
                                left = frame.left,
                                top = frame.top,
                                right = frame.right,
                                bottom = frame.bottom,
                                clipOp = ClipOp.Difference
                            ) {
                                drawRect(color = Color.Black.copy(alpha = scrimAlpha))
                            }

                            val gridColor = Color.White.copy(alpha = gridAlpha)
                            val thirdW = frame.width / 3f
                            val thirdH = frame.height / 3f
                            drawLine(gridColor, Offset(frame.left + thirdW, frame.top), Offset(frame.left + thirdW, frame.bottom), 1.dp.toPx())
                            drawLine(gridColor, Offset(frame.left + thirdW * 2f, frame.top), Offset(frame.left + thirdW * 2f, frame.bottom), 1.dp.toPx())
                            drawLine(gridColor, Offset(frame.left, frame.top + thirdH), Offset(frame.right, frame.top + thirdH), 1.dp.toPx())
                            drawLine(gridColor, Offset(frame.left, frame.top + thirdH * 2f), Offset(frame.right, frame.top + thirdH * 2f), 1.dp.toPx())

                            drawRoundRect(
                                color = Color.White.copy(alpha = 0.88f),
                                topLeft = Offset(frame.left, frame.top),
                                size = Size(frame.width, frame.height),
                                cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx()),
                                style = Stroke(width = 1.5.dp.toPx())
                            )

                            val bracketLen = 20.dp.toPx().coerceAtMost(minOf(frame.width, frame.height) * 0.25f)
                            val bracketStroke = 3.dp.toPx()
                            val accent = cs.primary
                            drawLine(accent, Offset(frame.left, frame.top), Offset(frame.left + bracketLen, frame.top), bracketStroke)
                            drawLine(accent, Offset(frame.left, frame.top), Offset(frame.left, frame.top + bracketLen), bracketStroke)
                            drawLine(accent, Offset(frame.right, frame.top), Offset(frame.right - bracketLen, frame.top), bracketStroke)
                            drawLine(accent, Offset(frame.right, frame.top), Offset(frame.right, frame.top + bracketLen), bracketStroke)
                            drawLine(accent, Offset(frame.left, frame.bottom), Offset(frame.left + bracketLen, frame.bottom), bracketStroke)
                            drawLine(accent, Offset(frame.left, frame.bottom), Offset(frame.left, frame.bottom - bracketLen), bracketStroke)
                            drawLine(accent, Offset(frame.right, frame.bottom), Offset(frame.right - bracketLen, frame.bottom), bracketStroke)
                            drawLine(accent, Offset(frame.right, frame.bottom), Offset(frame.right, frame.bottom - bracketLen), bracketStroke)

                            if (isFreeMode) {
                                val edgeHalf = 12.dp.toPx().coerceAtMost(minOf(frame.width, frame.height) * 0.16f)
                                val midX = frame.centerX
                                val midY = frame.centerY
                                drawLine(Color.White, Offset(midX - edgeHalf, frame.top), Offset(midX + edgeHalf, frame.top), bracketStroke)
                                drawLine(Color.White, Offset(midX - edgeHalf, frame.bottom), Offset(midX + edgeHalf, frame.bottom), bracketStroke)
                                drawLine(Color.White, Offset(frame.left, midY - edgeHalf), Offset(frame.left, midY + edgeHalf), bracketStroke)
                                drawLine(Color.White, Offset(frame.right, midY - edgeHalf), Offset(frame.right, midY + edgeHalf), bracketStroke)
                            }
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(cs.surfaceContainerLow)
                        .padding(top = 10.dp, bottom = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AnimatedContent(
                        targetState = activeTab,
                        transitionSpec = { fadeIn() togetherWith fadeOut() },
                        label = "cropTabControls",
                        modifier = Modifier.fillMaxWidth().height(76.dp)
                    ) { tab ->
                        when (tab) {
                            CropControlTab.RATIO -> {
                                Box(
                                    modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
                                    contentAlignment = Alignment.CenterStart
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        CropAspectPreset.entries.forEach { preset ->
                                            FilterChip(
                                                selected = cropState.aspectPreset == preset,
                                                enabled = !isSaving,
                                                onClick = {
                                                    cropState = ImageCropMath.withAspectPreset(
                                                        sourceBitmap.width,
                                                        sourceBitmap.height,
                                                        cropState,
                                                        preset
                                                    )
                                                },
                                                shape = RoundedCornerShape(12.dp),
                                                label = {
                                                    val presetLabel = when (preset) {
                                                        CropAspectPreset.FREE -> stringResource(R.string.crop_aspect_free)
                                                        CropAspectPreset.ORIGINAL -> stringResource(R.string.crop_aspect_original)
                                                        else -> preset.label
                                                    }
                                                    Text(presetLabel)
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                            CropControlTab.ROTATE -> {
                                Column(
                                    modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = String.format(Locale.US, "%.1f°", cropState.fineRotationDegrees),
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.SemiBold,
                                            color = cs.primary
                                        )
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            IconButton(
                                                enabled = !isSaving,
                                                onClick = {
                                                    baseQuarterTurns -= 1
                                                    cropState = ImageCropMath.rotateByQuarterTurns(
                                                        sourceBitmap.width,
                                                        sourceBitmap.height,
                                                        cropState,
                                                        -1
                                                    )
                                                },
                                                modifier = Modifier.size(34.dp)
                                            ) {
                                                Icon(Icons.AutoMirrored.Filled.RotateLeft, contentDescription = stringResource(R.string.crop_rotate_left), modifier = Modifier.size(20.dp))
                                            }
                                            TextButton(
                                                enabled = !isSaving && abs(cropState.fineRotationDegrees) > 0.05f,
                                                onClick = {
                                                    cropState = ImageCropMath.withFineRotation(
                                                        sourceBitmap.width,
                                                        sourceBitmap.height,
                                                        cropState,
                                                        0f
                                                    )
                                                },
                                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                            ) {
                                                Text("0°", style = MaterialTheme.typography.labelMedium)
                                            }
                                            IconButton(
                                                enabled = !isSaving,
                                                onClick = {
                                                    baseQuarterTurns += 1
                                                    cropState = ImageCropMath.rotateByQuarterTurns(
                                                        sourceBitmap.width,
                                                        sourceBitmap.height,
                                                        cropState,
                                                        +1
                                                    )
                                                },
                                                modifier = Modifier.size(34.dp)
                                            ) {
                                                Icon(Icons.AutoMirrored.Filled.RotateRight, contentDescription = stringResource(R.string.crop_rotate_right), modifier = Modifier.size(20.dp))
                                            }
                                        }
                                    }
                                    CropRulerWheel(
                                        value = cropState.fineRotationDegrees,
                                        minValue = ImageCropMath.MIN_FINE_ROTATION,
                                        maxValue = ImageCropMath.MAX_FINE_ROTATION,
                                        stepPerTick = 1f,
                                        snapCenterZero = true,
                                        enabled = !isSaving,
                                        onDragStateChanged = { isInteracting = it },
                                        onValueChange = { nextAngle, snappedZero ->
                                            if (snappedZero) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            cropState = ImageCropMath.withFineRotation(
                                                sourceBitmap.width,
                                                sourceBitmap.height,
                                                cropState,
                                                nextAngle
                                            )
                                        },
                                        modifier = Modifier.fillMaxWidth().height(34.dp)
                                    )
                                }
                            }
                            CropControlTab.SCALE -> {
                                Column(
                                    modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = String.format(Locale.US, "%.2fx", cropState.zoom),
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.SemiBold,
                                            color = cs.primary
                                        )
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            IconButton(
                                                enabled = !isSaving && cropState.zoom > ImageCropMath.MIN_ZOOM + 0.01f,
                                                onClick = {
                                                    cropState = ImageCropMath.withZoom(
                                                        sourceBitmap.width,
                                                        sourceBitmap.height,
                                                        cropState,
                                                        cropState.zoom - 0.25f
                                                    )
                                                },
                                                modifier = Modifier.size(34.dp)
                                            ) {
                                                Icon(Icons.Filled.Remove, contentDescription = stringResource(R.string.crop_zoom_out), modifier = Modifier.size(20.dp))
                                            }
                                            IconButton(
                                                enabled = !isSaving && cropState.zoom < ImageCropMath.MAX_ZOOM - 0.01f,
                                                onClick = {
                                                    cropState = ImageCropMath.withZoom(
                                                        sourceBitmap.width,
                                                        sourceBitmap.height,
                                                        cropState,
                                                        cropState.zoom + 0.25f
                                                    )
                                                },
                                                modifier = Modifier.size(34.dp)
                                            ) {
                                                Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.crop_zoom_in), modifier = Modifier.size(20.dp))
                                            }
                                        }
                                    }
                                    CropRulerWheel(
                                        value = cropState.zoom,
                                        minValue = ImageCropMath.MIN_ZOOM,
                                        maxValue = ImageCropMath.MAX_ZOOM,
                                        stepPerTick = 0.08f,
                                        snapCenterZero = false,
                                        enabled = !isSaving,
                                        onDragStateChanged = { isInteracting = it },
                                        onValueChange = { nextZoom, _ ->
                                            cropState = ImageCropMath.withZoom(
                                                sourceBitmap.width,
                                                sourceBitmap.height,
                                                cropState,
                                                nextZoom
                                            )
                                        },
                                        modifier = Modifier.fillMaxWidth().height(34.dp)
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CropControlTab.entries.forEach { tab ->
                            val selected = activeTab == tab
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(if (selected) cs.primaryContainer else Color.Transparent)
                                    .clickable(enabled = !isSaving) { activeTab = tab }
                                    .padding(vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = tab.icon,
                                    contentDescription = null,
                                    tint = if (selected) cs.onPrimaryContainer else cs.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = stringResource(tab.labelRes),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                    color = if (selected) cs.onPrimaryContainer else cs.onSurfaceVariant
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
private fun CropRulerWheel(
    value: Float,
    minValue: Float,
    maxValue: Float,
    stepPerTick: Float,
    snapCenterZero: Boolean,
    enabled: Boolean,
    onDragStateChanged: (Boolean) -> Unit,
    onValueChange: (Float, Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val cs = MaterialTheme.colorScheme
    val latestValue by rememberUpdatedState(value)
    var wasSnappedZero by remember { mutableStateOf(false) }

    Canvas(
        modifier = modifier
            .pointerInput(enabled, minValue, maxValue, stepPerTick, snapCenterZero) {
                if (!enabled) return@pointerInput
                val tickSpacingPx = 10.dp.toPx()
                detectHorizontalDragGestures(
                    onDragStart = { onDragStateChanged(true) },
                    onDragEnd = { onDragStateChanged(false) },
                    onDragCancel = { onDragStateChanged(false) },
                    onHorizontalDrag = { change, dragAmount ->
                        change.consume()
                        val delta = -(dragAmount / tickSpacingPx) * stepPerTick
                        var next = (latestValue + delta).coerceIn(minValue, maxValue)
                        var snappedNow = false
                        if (snapCenterZero && abs(next) < stepPerTick * 0.45f) {
                            next = 0f
                            if (!wasSnappedZero) {
                                snappedNow = true
                                wasSnappedZero = true
                            }
                        } else if (abs(next) >= stepPerTick * 0.6f) {
                            wasSnappedZero = false
                        }
                        onValueChange(next, snappedNow)
                    }
                )
            }
    ) {
        val tickSpacingPx = 10.dp.toPx()
        val centerX = size.width / 2f
        val valueOffsetTicks = value / stepPerTick
        val minTick = (minValue / stepPerTick).roundToInt()
        val maxTick = (maxValue / stepPerTick).roundToInt()

        for (tick in minTick..maxTick) {
            val x = centerX + (tick - valueOffsetTicks) * tickSpacingPx
            if (x < 0f || x > size.width) continue
            val isMajor = tick % 5 == 0
            val distFraction = (abs(x - centerX) / centerX).coerceIn(0f, 1f)
            val alpha = (1f - distFraction * 0.8f).coerceIn(0.15f, 1f)
            val tickHeight = if (isMajor) size.height * 0.62f else size.height * 0.34f
            drawLine(
                color = (if (isMajor) cs.onSurface else cs.onSurfaceVariant).copy(alpha = alpha),
                start = Offset(x, size.height - tickHeight),
                end = Offset(x, size.height - 2.dp.toPx()),
                strokeWidth = if (isMajor) 2.dp.toPx() else 1.2.dp.toPx()
            )
        }

        drawLine(
            color = cs.primary,
            start = Offset(centerX, 0f),
            end = Offset(centerX, size.height),
            strokeWidth = 2.5.dp.toPx()
        )
    }
}
