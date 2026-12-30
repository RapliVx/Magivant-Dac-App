package com.rapli.magivant.desktop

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
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.onPointerEvent
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.rapli.magivant.image.CropAspectPreset
import com.rapli.magivant.image.CropDragHandle
import com.rapli.magivant.image.CropTransformState
import com.rapli.magivant.image.FrameRect
import com.rapli.magivant.image.ImageCropMath
import com.rapli.magivant.image.ViewportLayout
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

private enum class DesktopCropTab(val labelKey: String, val icon: ImageVector) {
    RATIO("crop_tab_ratio", Icons.Filled.AspectRatio),
    ROTATE("crop_tab_rotate", Icons.Filled.Tune),
    SCALE("crop_tab_scale", Icons.Filled.ZoomIn)
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun DesktopImageCropDialog(
    sourceBitmap: ImageBitmap,
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (CropTransformState) -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val strings = LocalDesktopStrings.current
    val density = LocalDensity.current
    val framePaddingPx = with(density) { 28.dp.toPx() }
    val handleRadiusPx = with(density) { 18.dp.toPx() }
    val minFramePx = with(density) { 56.dp.toPx() }

    var activeTab by remember { mutableStateOf(DesktopCropTab.RATIO) }
    var cropState by remember(sourceBitmap) {
        mutableStateOf(
            ImageCropMath.clamp(
                srcWidth = sourceBitmap.width,
                srcHeight = sourceBitmap.height,
                state = CropTransformState(aspectPreset = CropAspectPreset.BANNER_16_9)
            )
        )
    }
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
    val animOffsetX by animateFloatAsState(cropState.offsetX, motionSpec, label = "deskCropOffsetX")
    val animOffsetY by animateFloatAsState(cropState.offsetY, motionSpec, label = "deskCropOffsetY")
    val animZoom by animateFloatAsState(cropState.zoom, motionSpec, label = "deskCropZoom")
    val animAngle by animateFloatAsState(targetTotalAngle, motionSpec, label = "deskCropAngle")
    val animAspect by animateFloatAsState(targetAspect, motionSpec, label = "deskCropAspect")

    val scrimAlpha by animateFloatAsState(
        targetValue = if (isInteracting || liveFreeFrame != null) 0.50f else 0.68f,
        animationSpec = spring(dampingRatio = 0.9f, stiffness = 500f),
        label = "deskCropScrim"
    )
    val gridAlpha by animateFloatAsState(
        targetValue = if (isInteracting || liveFreeFrame != null) 0.55f else 0.22f,
        animationSpec = spring(dampingRatio = 0.9f, stiffness = 500f),
        label = "deskCropGrid"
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
            dismissOnClickOutside = false
        )
    ) {
        Surface(
            modifier = Modifier
                .widthIn(max = 920.dp)
                .fillMaxWidth(0.92f)
                .height(690.dp)
                .onPreviewKeyEvent { event ->
                    if (event.type != KeyEventType.KeyDown || isSaving) return@onPreviewKeyEvent false
                    when (event.key) {
                        Key.Escape -> {
                            onDismiss()
                            true
                        }
                        Key.Enter -> {
                            onConfirm(ImageCropMath.clamp(sourceBitmap.width, sourceBitmap.height, latestState))
                            true
                        }
                        Key.R -> {
                            val delta = if (event.isShiftPressed) -1 else +1
                            baseQuarterTurns += delta
                            cropState = ImageCropMath.rotateByQuarterTurns(
                                sourceBitmap.width,
                                sourceBitmap.height,
                                latestState,
                                delta
                            )
                            true
                        }
                        Key.Zero -> {
                            baseQuarterTurns = 0
                            liveFreeFrame = null
                            frozenFreeLayout = null
                            cropState = ImageCropMath.clamp(
                                sourceBitmap.width,
                                sourceBitmap.height,
                                CropTransformState(aspectPreset = latestState.aspectPreset)
                            )
                            true
                        }
                        else -> false
                    }
                },
            shape = RoundedCornerShape(24.dp),
            color = cs.surfaceContainerLow,
            tonalElevation = 6.dp
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onDismiss,
                        enabled = !isSaving,
                        modifier = Modifier.pointerHoverIcon(PointerIcon.Hand)
                    ) {
                        Icon(Icons.Filled.Close, contentDescription = strings.get("crop_cancel"))
                    }
                    Column(modifier = Modifier.weight(1f).padding(start = 4.dp)) {
                        Text(
                            text = strings.get("crop_banner_title"),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = cs.onSurface
                        )
                        Text(
                            text = "$outputW × $outputH px  ·  " +
                                if (isFreeMode) strings.get("crop_hint_free") else strings.get("crop_hint_locked_desktop"),
                            style = MaterialTheme.typography.labelSmall,
                            color = cs.onSurfaceVariant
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
                        },
                        modifier = Modifier.pointerHoverIcon(PointerIcon.Hand)
                    ) {
                        Icon(Icons.Filled.RestartAlt, contentDescription = strings.get("crop_reset"))
                    }
                    Spacer(Modifier.width(6.dp))
                    Button(
                        enabled = !isSaving,
                        onClick = {
                            onConfirm(ImageCropMath.clamp(sourceBitmap.width, sourceBitmap.height, cropState))
                        },
                        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 8.dp),
                        modifier = Modifier.padding(end = 6.dp).pointerHoverIcon(PointerIcon.Hand)
                    ) {
                        if (isSaving) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = cs.onPrimary
                            )
                        } else {
                            Text(strings.get("crop_apply"))
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .background(Color(0xFF0B0B0E))
                        .onSizeChanged { canvasSize = it }
                        .onPointerEvent(PointerEventType.Scroll) { event ->
                            if (isSaving || canvasSize.width <= 0 || canvasSize.height <= 0) return@onPointerEvent
                            val change = event.changes.firstOrNull() ?: return@onPointerEvent
                            val deltaY = change.scrollDelta.y
                            if (deltaY == 0f) return@onPointerEvent
                            event.changes.forEach { it.consume() }
                            val factor = if (deltaY < 0f) 1.12f else 1f / 1.12f
                            val layout = ImageCropMath.computeViewportLayout(
                                srcWidth = sourceBitmap.width,
                                srcHeight = sourceBitmap.height,
                                state = latestState,
                                canvasWidthPx = canvasSize.width.toFloat(),
                                canvasHeightPx = canvasSize.height.toFloat(),
                                framePaddingPx = framePaddingPx
                            )
                            cropState = ImageCropMath.applyPanAndZoom(
                                srcWidth = sourceBitmap.width,
                                srcHeight = sourceBitmap.height,
                                state = ImageCropMath.clamp(sourceBitmap.width, sourceBitmap.height, latestState),
                                layout = layout,
                                panDeltaPxX = 0f,
                                panDeltaPxY = 0f,
                                zoomFactor = factor,
                                focalPxX = change.position.x,
                                focalPxY = change.position.y,
                                allowElasticOverscroll = false
                            )
                        }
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
                            var activeHandle = CropDragHandle.NONE
                            var resizingFree = false
                            detectDragGestures(
                                onDragStart = { startOffset ->
                                    val cSize = latestCanvasSize
                                    if (cSize.width <= 0 || cSize.height <= 0) return@detectDragGestures
                                    val layout = ImageCropMath.computeViewportLayout(
                                        srcWidth = sourceBitmap.width,
                                        srcHeight = sourceBitmap.height,
                                        state = latestState,
                                        canvasWidthPx = cSize.width.toFloat(),
                                        canvasHeightPx = cSize.height.toFloat(),
                                        framePaddingPx = framePaddingPx,
                                        useClampedOffsets = false
                                    )
                                    activeHandle = if (isFreeMode) {
                                        ImageCropMath.hitTestHandle(startOffset.x, startOffset.y, layout.frameRect, handleRadiusPx)
                                    } else {
                                        CropDragHandle.MOVE
                                    }
                                    resizingFree = activeHandle != CropDragHandle.NONE && activeHandle != CropDragHandle.MOVE
                                    if (resizingFree) {
                                        frozenFreeLayout = layout
                                        liveFreeFrame = layout.frameRect
                                    } else {
                                        isInteracting = true
                                    }
                                },
                                onDragEnd = {
                                    if (resizingFree) {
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
                                    activeHandle = CropDragHandle.NONE
                                    resizingFree = false
                                },
                                onDragCancel = {
                                    liveFreeFrame = null
                                    frozenFreeLayout = null
                                    isInteracting = false
                                    cropState = ImageCropMath.clamp(sourceBitmap.width, sourceBitmap.height, latestState)
                                    activeHandle = CropDragHandle.NONE
                                    resizingFree = false
                                },
                                onDrag = { change, dragAmount ->
                                    val cSize = latestCanvasSize
                                    if (cSize.width <= 0 || cSize.height <= 0) return@detectDragGestures
                                    if (resizingFree) {
                                        val baseLayout = frozenFreeLayout ?: return@detectDragGestures
                                        val currentFrame = liveFreeFrame ?: baseLayout.frameRect
                                        change.consume()
                                        liveFreeFrame = ImageCropMath.dragLiveFreeFrame(
                                            srcWidth = sourceBitmap.width,
                                            srcHeight = sourceBitmap.height,
                                            layout = baseLayout,
                                            currentFrame = currentFrame,
                                            handle = activeHandle,
                                            deltaPxX = dragAmount.x,
                                            deltaPxY = dragAmount.y,
                                            minFramePx = minFramePx
                                        )
                                    } else if (activeHandle == CropDragHandle.MOVE || !isFreeMode) {
                                        change.consume()
                                        val activeLayout = ImageCropMath.computeViewportLayout(
                                            srcWidth = sourceBitmap.width,
                                            srcHeight = sourceBitmap.height,
                                            state = latestState,
                                            canvasWidthPx = cSize.width.toFloat(),
                                            canvasHeightPx = cSize.height.toFloat(),
                                            framePaddingPx = framePaddingPx,
                                            useClampedOffsets = false
                                        )
                                        cropState = ImageCropMath.applyPanAndZoom(
                                            srcWidth = sourceBitmap.width,
                                            srcHeight = sourceBitmap.height,
                                            state = latestState,
                                            layout = activeLayout,
                                            panDeltaPxX = dragAmount.x,
                                            panDeltaPxY = dragAmount.y,
                                            zoomFactor = 1f,
                                            allowElasticOverscroll = true
                                        )
                                    }
                                }
                            )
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
                                        image = sourceBitmap,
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

                            val bracketLen = 22.dp.toPx().coerceAtMost(minOf(frame.width, frame.height) * 0.25f)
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
                        .padding(top = 10.dp, bottom = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AnimatedContent(
                        targetState = activeTab,
                        transitionSpec = { fadeIn(DesktopMotion.fastEffectsSpec()) togetherWith fadeOut(DesktopMotion.fastEffectsSpec()) },
                        label = "deskCropTabControls",
                        modifier = Modifier.fillMaxWidth().height(76.dp)
                    ) { tab ->
                        when (tab) {
                            DesktopCropTab.RATIO -> {
                                Box(
                                    modifier = Modifier.fillMaxSize().padding(horizontal = 18.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Row(
                                        modifier = Modifier.horizontalScroll(rememberScrollState()),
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
                                                label = { Text(strings.cropAspectLabel(preset)) },
                                                modifier = Modifier.pointerHoverIcon(PointerIcon.Hand)
                                            )
                                        }
                                    }
                                }
                            }
                            DesktopCropTab.ROTATE -> {
                                Column(
                                    modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp),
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
                                                modifier = Modifier.size(34.dp).pointerHoverIcon(PointerIcon.Hand)
                                            ) {
                                                Icon(Icons.AutoMirrored.Filled.RotateLeft, contentDescription = strings.get("crop_rotate_left"), modifier = Modifier.size(20.dp))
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
                                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                                modifier = Modifier.pointerHoverIcon(PointerIcon.Hand)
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
                                                modifier = Modifier.size(34.dp).pointerHoverIcon(PointerIcon.Hand)
                                            ) {
                                                Icon(Icons.AutoMirrored.Filled.RotateRight, contentDescription = strings.get("crop_rotate_right"), modifier = Modifier.size(20.dp))
                                            }
                                        }
                                    }
                                    DesktopCropRulerWheel(
                                        value = cropState.fineRotationDegrees,
                                        minValue = ImageCropMath.MIN_FINE_ROTATION,
                                        maxValue = ImageCropMath.MAX_FINE_ROTATION,
                                        stepPerTick = 1f,
                                        snapCenterZero = true,
                                        enabled = !isSaving,
                                        onDragStateChanged = { isInteracting = it },
                                        onValueChange = { nextAngle ->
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
                            DesktopCropTab.SCALE -> {
                                Column(
                                    modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp),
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
                                                modifier = Modifier.size(34.dp).pointerHoverIcon(PointerIcon.Hand)
                                            ) {
                                                Icon(Icons.Filled.Remove, contentDescription = strings.get("crop_zoom_out"), modifier = Modifier.size(20.dp))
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
                                                modifier = Modifier.size(34.dp).pointerHoverIcon(PointerIcon.Hand)
                                            ) {
                                                Icon(Icons.Filled.Add, contentDescription = strings.get("crop_zoom_in"), modifier = Modifier.size(20.dp))
                                            }
                                        }
                                    }
                                    DesktopCropRulerWheel(
                                        value = cropState.zoom,
                                        minValue = ImageCropMath.MIN_ZOOM,
                                        maxValue = ImageCropMath.MAX_ZOOM,
                                        stepPerTick = 0.08f,
                                        snapCenterZero = false,
                                        enabled = !isSaving,
                                        onDragStateChanged = { isInteracting = it },
                                        onValueChange = { nextZoom ->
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
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        DesktopCropTab.entries.forEach { tab ->
                            val selected = activeTab == tab
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(if (selected) cs.primaryContainer else Color.Transparent)
                                    .clickable(enabled = !isSaving) { activeTab = tab }
                                    .pointerHoverIcon(PointerIcon.Hand)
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
                                    text = strings.get(tab.labelKey),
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

@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun DesktopCropRulerWheel(
    value: Float,
    minValue: Float,
    maxValue: Float,
    stepPerTick: Float,
    snapCenterZero: Boolean,
    enabled: Boolean,
    onDragStateChanged: (Boolean) -> Unit,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val cs = MaterialTheme.colorScheme
    val latestValue by rememberUpdatedState(value)

    Canvas(
        modifier = modifier
            .pointerHoverIcon(PointerIcon.Hand)
            .onPointerEvent(PointerEventType.Scroll) { event ->
                if (!enabled) return@onPointerEvent
                val deltaY = event.changes.firstOrNull()?.scrollDelta?.y ?: 0f
                if (deltaY == 0f) return@onPointerEvent
                event.changes.forEach { it.consume() }
                val step = if (deltaY < 0f) stepPerTick else -stepPerTick
                var next = (latestValue + step).coerceIn(minValue, maxValue)
                if (snapCenterZero && abs(next) < stepPerTick * 0.45f) next = 0f
                onValueChange(next)
            }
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
                        if (snapCenterZero && abs(next) < stepPerTick * 0.45f) next = 0f
                        onValueChange(next)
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
