package com.rapli.magivant.image

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

enum class CropAspectPreset(val label: String, val ratio: Float?) {
    FREE("Free", null),
    ORIGINAL("Original", null),
    BANNER_16_9("16:9", 16f / 9f),
    WIDE_21_9("21:9", 21f / 9f),
    CARD_4_3("4:3", 4f / 3f),
    SQUARE_1_1("1:1", 1f)
}

enum class CropDragHandle {
    NONE,
    MOVE,
    TOP_LEFT,
    TOP_RIGHT,
    BOTTOM_LEFT,
    BOTTOM_RIGHT,
    LEFT,
    RIGHT,
    TOP,
    BOTTOM
}

data class FrameRect(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float
) {
    val width: Float get() = right - left
    val height: Float get() = bottom - top
    val centerX: Float get() = (left + right) / 2f
    val centerY: Float get() = (top + bottom) / 2f
}

/**
 * Unified affine crop state modeled after uCrop:
 * - [offsetX], [offsetY]: crop frame center in unrotated source pixels relative to the image center.
 * - [zoom]: >= 1f multiplier on the minimum scale needed to cover the crop frame at the current angle.
 * - [rotationQuarterTurns]: 0..3 clockwise 90° steps.
 * - [fineRotationDegrees]: -45f..+45f clockwise straighten angle.
 * - [aspectPreset]: locked ratio preset, ORIGINAL, or FREE.
 * - [freeAspectRatio]: dynamic aspect ratio retained while in FREE mode.
 */
data class CropTransformState(
    val offsetX: Float = 0f,
    val offsetY: Float = 0f,
    val zoom: Float = 1f,
    val rotationQuarterTurns: Int = 0,
    val fineRotationDegrees: Float = 0f,
    val aspectPreset: CropAspectPreset = CropAspectPreset.BANNER_16_9,
    val freeAspectRatio: Float? = null
) {
    val totalRotationDegrees: Float
        get() = ImageCropMath.normalizeQuarterTurns(rotationQuarterTurns) * 90f + fineRotationDegrees
}

data class ViewportLayout(
    val frameLeft: Float,
    val frameTop: Float,
    val frameWidth: Float,
    val frameHeight: Float,
    val frameCenterX: Float,
    val frameCenterY: Float,
    val displayScale: Float,
    val totalRotationDegrees: Float,
    val offsetX: Float,
    val offsetY: Float,
    val outputWidth: Int,
    val outputHeight: Int
) {
    val frameRect: FrameRect
        get() = FrameRect(
            left = frameLeft,
            top = frameTop,
            right = frameLeft + frameWidth,
            bottom = frameTop + frameHeight
        )
}

data class ExportTransform(
    val outputWidth: Int,
    val outputHeight: Int,
    val totalRotationDegrees: Float,
    val drawScale: Float,
    val offsetX: Float,
    val offsetY: Float
)

object ImageCropMath {
    const val MIN_ZOOM = 1f
    const val MAX_ZOOM = 5f
    const val MIN_FINE_ROTATION = -45f
    const val MAX_FINE_ROTATION = 45f
    const val MIN_ASPECT = 0.2f
    const val MAX_ASPECT = 5f
    private const val ELASTIC_RESISTANCE = 0.35f

    fun normalizeQuarterTurns(quarterTurns: Int): Int {
        val mod = quarterTurns % 4
        return if (mod < 0) mod + 4 else mod
    }

    fun rotatedDimensions(srcWidth: Int, srcHeight: Int, quarterTurns: Int): Pair<Int, Int> {
        val w = srcWidth.coerceAtLeast(1)
        val h = srcHeight.coerceAtLeast(1)
        return if (normalizeQuarterTurns(quarterTurns) % 2 == 1) h to w else w to h
    }

    fun resolveAspectRatio(srcWidth: Int, srcHeight: Int, state: CropTransformState): Float {
        val (rotW, rotH) = rotatedDimensions(srcWidth, srcHeight, state.rotationQuarterTurns)
        val originalAspect = rotW.toFloat() / rotH.toFloat()
        return when (state.aspectPreset) {
            CropAspectPreset.FREE -> (state.freeAspectRatio ?: originalAspect).coerceIn(MIN_ASPECT, MAX_ASPECT)
            CropAspectPreset.ORIGINAL -> originalAspect.coerceIn(MIN_ASPECT, MAX_ASPECT)
            else -> (state.aspectPreset.ratio ?: originalAspect).coerceIn(MIN_ASPECT, MAX_ASPECT)
        }
    }

    /**
     * Exact minimum scale required so the rotated source image completely covers
     * a crop frame of size ([frameWidth], [frameHeight]) with zero empty corners.
     */
    fun minScaleForFrame(
        srcWidth: Int,
        srcHeight: Int,
        frameWidth: Float,
        frameHeight: Float,
        totalAngleDeg: Float
    ): Float {
        val w = srcWidth.coerceAtLeast(1).toFloat()
        val h = srcHeight.coerceAtLeast(1).toFloat()
        val fw = frameWidth.coerceAtLeast(1e-4f)
        val fh = frameHeight.coerceAtLeast(1e-4f)
        val rad = totalAngleDeg.toDouble() * (PI / 180.0)
        val c = abs(cos(rad)).toFloat()
        val s = abs(sin(rad)).toFloat()
        val neededSrcW = fw * c + fh * s
        val neededSrcH = fw * s + fh * c
        return max(neededSrcW / w, neededSrcH / h)
    }

    private fun maxOffsets(
        srcWidth: Int,
        srcHeight: Int,
        frameWidth: Float,
        frameHeight: Float,
        scale: Float,
        totalAngleDeg: Float
    ): Pair<Float, Float> {
        val w = srcWidth.coerceAtLeast(1).toFloat()
        val h = srcHeight.coerceAtLeast(1).toFloat()
        val rad = totalAngleDeg.toDouble() * (PI / 180.0)
        val c = abs(cos(rad)).toFloat()
        val s = abs(sin(rad)).toFloat()
        val safeScale = scale.coerceAtLeast(1e-6f)
        val reqHalfW = (frameWidth * c + frameHeight * s) / (2f * safeScale)
        val reqHalfH = (frameWidth * s + frameHeight * c) / (2f * safeScale)
        return (w / 2f - reqHalfW).coerceAtLeast(0f) to (h / 2f - reqHalfH).coerceAtLeast(0f)
    }

    fun clampOffset(
        srcWidth: Int,
        srcHeight: Int,
        frameWidth: Float,
        frameHeight: Float,
        scale: Float,
        totalAngleDeg: Float,
        offsetX: Float,
        offsetY: Float
    ): Pair<Float, Float> {
        val (maxX, maxY) = maxOffsets(srcWidth, srcHeight, frameWidth, frameHeight, scale, totalAngleDeg)
        return offsetX.coerceIn(-maxX, maxX) to offsetY.coerceIn(-maxY, maxY)
    }

    private fun elasticClamp(value: Float, maxAbs: Float): Float {
        if (value > maxAbs) return maxAbs + (value - maxAbs) * ELASTIC_RESISTANCE
        if (value < -maxAbs) return -maxAbs + (value + maxAbs) * ELASTIC_RESISTANCE
        return value
    }

    fun clamp(srcWidth: Int, srcHeight: Int, state: CropTransformState): CropTransformState {
        val normalizedTurns = normalizeQuarterTurns(state.rotationQuarterTurns)
        val fineDeg = state.fineRotationDegrees.coerceIn(MIN_FINE_ROTATION, MAX_FINE_ROTATION)
        val zoom = state.zoom.coerceIn(MIN_ZOOM, MAX_ZOOM)
        val aspect = resolveAspectRatio(srcWidth, srcHeight, state.copy(rotationQuarterTurns = normalizedTurns))
        val freeRatio = if (state.aspectPreset == CropAspectPreset.FREE) aspect else state.freeAspectRatio

        val refH = 1f
        val refW = aspect
        val totalAngle = normalizedTurns * 90f + fineDeg
        val minScale = minScaleForFrame(srcWidth, srcHeight, refW, refH, totalAngle)
        val actualScale = minScale * zoom
        val (cx, cy) = clampOffset(srcWidth, srcHeight, refW, refH, actualScale, totalAngle, state.offsetX, state.offsetY)

        return CropTransformState(
            offsetX = cx,
            offsetY = cy,
            zoom = zoom,
            rotationQuarterTurns = normalizedTurns,
            fineRotationDegrees = fineDeg,
            aspectPreset = state.aspectPreset,
            freeAspectRatio = freeRatio
        )
    }

    fun applyPanAndZoom(
        srcWidth: Int,
        srcHeight: Int,
        state: CropTransformState,
        layout: ViewportLayout,
        panDeltaPxX: Float,
        panDeltaPxY: Float,
        zoomFactor: Float,
        focalPxX: Float = layout.frameCenterX,
        focalPxY: Float = layout.frameCenterY,
        allowElasticOverscroll: Boolean = false
    ): CropTransformState {
        val safeZoom = (state.zoom * zoomFactor).coerceIn(MIN_ZOOM, MAX_ZOOM)
        val totalAngle = state.totalRotationDegrees
        val rad = totalAngle.toDouble() * (PI / 180.0)
        val cosA = cos(rad).toFloat()
        val sinA = sin(rad).toFloat()

        val oldScale = layout.displayScale.coerceAtLeast(1e-6f)
        val minScale = minScaleForFrame(srcWidth, srcHeight, layout.frameWidth, layout.frameHeight, totalAngle)
        val newScale = minScale * safeZoom

        // Inverse-rotate screen vector (x, y) by -totalAngle to source space.
        fun screenToSourceDelta(sx: Float, sy: Float): Pair<Float, Float> {
            return (sx * cosA + sy * sinA) to (-sx * sinA + sy * cosA)
        }

        // Keep the image point under (focalPxX, focalPxY) stationary while zooming.
        val focalRelX = focalPxX - layout.frameCenterX
        val focalRelY = focalPxY - layout.frameCenterY
        val (focalSrcX, focalSrcY) = screenToSourceDelta(focalRelX, focalRelY)
        val zoomShiftX = focalSrcX * (1f / oldScale - 1f / newScale)
        val zoomShiftY = focalSrcY * (1f / oldScale - 1f / newScale)

        // Panning moves the image with the finger/cursor, shifting crop center oppositely.
        val (panSrcX, panSrcY) = screenToSourceDelta(panDeltaPxX, panDeltaPxY)
        val rawOffsetX = state.offsetX + zoomShiftX - panSrcX / newScale
        val rawOffsetY = state.offsetY + zoomShiftY - panSrcY / newScale

        val (maxX, maxY) = maxOffsets(srcWidth, srcHeight, layout.frameWidth, layout.frameHeight, newScale, totalAngle)
        val nextOffsetX = if (allowElasticOverscroll) {
            elasticClamp(rawOffsetX, maxX)
        } else {
            rawOffsetX.coerceIn(-maxX, maxX)
        }
        val nextOffsetY = if (allowElasticOverscroll) {
            elasticClamp(rawOffsetY, maxY)
        } else {
            rawOffsetY.coerceIn(-maxY, maxY)
        }

        return state.copy(
            offsetX = nextOffsetX,
            offsetY = nextOffsetY,
            zoom = safeZoom
        )
    }

    fun withZoom(
        srcWidth: Int,
        srcHeight: Int,
        state: CropTransformState,
        zoom: Float
    ): CropTransformState = clamp(srcWidth, srcHeight, state.copy(zoom = zoom))

    fun withFineRotation(
        srcWidth: Int,
        srcHeight: Int,
        state: CropTransformState,
        fineDegrees: Float
    ): CropTransformState = clamp(
        srcWidth,
        srcHeight,
        state.copy(fineRotationDegrees = fineDegrees.coerceIn(MIN_FINE_ROTATION, MAX_FINE_ROTATION))
    )

    fun rotateByQuarterTurns(
        srcWidth: Int,
        srcHeight: Int,
        state: CropTransformState,
        deltaTurns: Int
    ): CropTransformState = clamp(
        srcWidth,
        srcHeight,
        state.copy(rotationQuarterTurns = normalizeQuarterTurns(state.rotationQuarterTurns + deltaTurns))
    )

    fun withAspectPreset(
        srcWidth: Int,
        srcHeight: Int,
        state: CropTransformState,
        preset: CropAspectPreset
    ): CropTransformState {
        val nextFreeRatio = if (preset == CropAspectPreset.FREE) {
            resolveAspectRatio(srcWidth, srcHeight, state)
        } else {
            state.freeAspectRatio
        }
        return clamp(
            srcWidth,
            srcHeight,
            state.copy(aspectPreset = preset, freeAspectRatio = nextFreeRatio)
        )
    }

    fun computeOutputDimensions(
        srcWidth: Int,
        srcHeight: Int,
        state: CropTransformState,
        maxWidth: Int = 1600,
        maxHeight: Int = 1600
    ): Pair<Int, Int> {
        val clamped = clamp(srcWidth, srcHeight, state)
        val aspect = resolveAspectRatio(srcWidth, srcHeight, clamped)
        val minScale = minScaleForFrame(srcWidth, srcHeight, aspect, 1f, clamped.totalRotationDegrees)
        val actualScale = minScale * clamped.zoom
        val rawCropH = 1f / actualScale
        val rawCropW = aspect / actualScale

        var outW = rawCropW
        var outH = rawCropH
        if (outW > maxWidth) {
            val factor = maxWidth.toFloat() / outW
            outW *= factor
            outH *= factor
        }
        if (outH > maxHeight) {
            val factor = maxHeight.toFloat() / outH
            outW *= factor
            outH *= factor
        }
        return outW.roundToInt().coerceAtLeast(1) to outH.roundToInt().coerceAtLeast(1)
    }

    fun computeViewportLayout(
        srcWidth: Int,
        srcHeight: Int,
        state: CropTransformState,
        canvasWidthPx: Float,
        canvasHeightPx: Float,
        framePaddingPx: Float,
        overrideAspectRatio: Float? = null,
        useClampedOffsets: Boolean = true
    ): ViewportLayout {
        val activeState = if (useClampedOffsets) clamp(srcWidth, srcHeight, state) else state
        val aspect = (overrideAspectRatio ?: resolveAspectRatio(srcWidth, srcHeight, activeState))
            .coerceIn(MIN_ASPECT, MAX_ASPECT)
        val availW = max(1f, canvasWidthPx - framePaddingPx * 2f)
        val availH = max(1f, canvasHeightPx - framePaddingPx * 2f)

        val frameW: Float
        val frameH: Float
        if (availW / availH >= aspect) {
            frameH = availH
            frameW = frameH * aspect
        } else {
            frameW = availW
            frameH = frameW / aspect
        }

        val frameLeft = (canvasWidthPx - frameW) / 2f
        val frameTop = (canvasHeightPx - frameH) / 2f
        val frameCenterX = canvasWidthPx / 2f
        val frameCenterY = canvasHeightPx / 2f
        val totalAngle = activeState.totalRotationDegrees
        val minScale = minScaleForFrame(srcWidth, srcHeight, frameW, frameH, totalAngle)
        val displayScale = minScale * activeState.zoom.coerceIn(MIN_ZOOM, MAX_ZOOM)
        val (outW, outH) = computeOutputDimensions(srcWidth, srcHeight, activeState)

        return ViewportLayout(
            frameLeft = frameLeft,
            frameTop = frameTop,
            frameWidth = frameW,
            frameHeight = frameH,
            frameCenterX = frameCenterX,
            frameCenterY = frameCenterY,
            displayScale = displayScale,
            totalRotationDegrees = totalAngle,
            offsetX = activeState.offsetX,
            offsetY = activeState.offsetY,
            outputWidth = outW,
            outputHeight = outH
        )
    }

    fun computeExportTransform(
        srcWidth: Int,
        srcHeight: Int,
        state: CropTransformState,
        maxWidth: Int = 1600,
        maxHeight: Int = 1600
    ): ExportTransform {
        val clamped = clamp(srcWidth, srcHeight, state)
        val (outW, outH) = computeOutputDimensions(srcWidth, srcHeight, clamped, maxWidth, maxHeight)
        val totalAngle = clamped.totalRotationDegrees
        val minScale = minScaleForFrame(srcWidth, srcHeight, outW.toFloat(), outH.toFloat(), totalAngle)
        val drawScale = minScale * clamped.zoom
        return ExportTransform(
            outputWidth = outW,
            outputHeight = outH,
            totalRotationDegrees = totalAngle,
            drawScale = drawScale,
            offsetX = clamped.offsetX,
            offsetY = clamped.offsetY
        )
    }

    fun screenToSourcePoint(
        screenX: Float,
        screenY: Float,
        layout: ViewportLayout
    ): Pair<Float, Float> {
        val rad = layout.totalRotationDegrees.toDouble() * (PI / 180.0)
        val cosA = cos(rad).toFloat()
        val sinA = sin(rad).toFloat()
        val dx = screenX - layout.frameCenterX
        val dy = screenY - layout.frameCenterY
        val safeScale = layout.displayScale.coerceAtLeast(1e-6f)
        val sx = (dx * cosA + dy * sinA) / safeScale + layout.offsetX
        val sy = (-dx * sinA + dy * cosA) / safeScale + layout.offsetY
        return sx to sy
    }

    fun isFrameInsideImage(
        srcWidth: Int,
        srcHeight: Int,
        layout: ViewportLayout,
        frame: FrameRect,
        epsilon: Float = 0.01f
    ): Boolean {
        val halfW = srcWidth / 2f + epsilon
        val halfH = srcHeight / 2f + epsilon
        val corners = listOf(
            frame.left to frame.top,
            frame.right to frame.top,
            frame.left to frame.bottom,
            frame.right to frame.bottom
        )
        return corners.all { (cx, cy) ->
            val (sx, sy) = screenToSourcePoint(cx, cy, layout)
            sx in -halfW..halfW && sy in -halfH..halfH
        }
    }

    fun hitTestHandle(
        x: Float,
        y: Float,
        frame: FrameRect,
        handleRadiusPx: Float
    ): CropDragHandle {
        val r = handleRadiusPx.coerceAtLeast(8f)
        val nearLeft = abs(x - frame.left) <= r
        val nearRight = abs(x - frame.right) <= r
        val nearTop = abs(y - frame.top) <= r
        val nearBottom = abs(y - frame.bottom) <= r

        return when {
            nearLeft && nearTop -> CropDragHandle.TOP_LEFT
            nearRight && nearTop -> CropDragHandle.TOP_RIGHT
            nearLeft && nearBottom -> CropDragHandle.BOTTOM_LEFT
            nearRight && nearBottom -> CropDragHandle.BOTTOM_RIGHT
            nearLeft && y in (frame.top - r)..(frame.bottom + r) -> CropDragHandle.LEFT
            nearRight && y in (frame.top - r)..(frame.bottom + r) -> CropDragHandle.RIGHT
            nearTop && x in (frame.left - r)..(frame.right + r) -> CropDragHandle.TOP
            nearBottom && x in (frame.left - r)..(frame.right + r) -> CropDragHandle.BOTTOM
            x in frame.left..frame.right && y in frame.top..frame.bottom -> CropDragHandle.MOVE
            else -> CropDragHandle.NONE
        }
    }

    fun dragLiveFreeFrame(
        srcWidth: Int,
        srcHeight: Int,
        layout: ViewportLayout,
        currentFrame: FrameRect,
        handle: CropDragHandle,
        deltaPxX: Float,
        deltaPxY: Float,
        minFramePx: Float = 48f
    ): FrameRect {
        if (handle == CropDragHandle.NONE || handle == CropDragHandle.MOVE) return currentFrame

        val candidate = when (handle) {
            CropDragHandle.TOP_LEFT -> currentFrame.copy(
                left = min(currentFrame.left + deltaPxX, currentFrame.right - minFramePx),
                top = min(currentFrame.top + deltaPxY, currentFrame.bottom - minFramePx)
            )
            CropDragHandle.TOP_RIGHT -> currentFrame.copy(
                right = max(currentFrame.right + deltaPxX, currentFrame.left + minFramePx),
                top = min(currentFrame.top + deltaPxY, currentFrame.bottom - minFramePx)
            )
            CropDragHandle.BOTTOM_LEFT -> currentFrame.copy(
                left = min(currentFrame.left + deltaPxX, currentFrame.right - minFramePx),
                bottom = max(currentFrame.bottom + deltaPxY, currentFrame.top + minFramePx)
            )
            CropDragHandle.BOTTOM_RIGHT -> currentFrame.copy(
                right = max(currentFrame.right + deltaPxX, currentFrame.left + minFramePx),
                bottom = max(currentFrame.bottom + deltaPxY, currentFrame.top + minFramePx)
            )
            CropDragHandle.LEFT -> currentFrame.copy(
                left = min(currentFrame.left + deltaPxX, currentFrame.right - minFramePx)
            )
            CropDragHandle.RIGHT -> currentFrame.copy(
                right = max(currentFrame.right + deltaPxX, currentFrame.left + minFramePx)
            )
            CropDragHandle.TOP -> currentFrame.copy(
                top = min(currentFrame.top + deltaPxY, currentFrame.bottom - minFramePx)
            )
            CropDragHandle.BOTTOM -> currentFrame.copy(
                bottom = max(currentFrame.bottom + deltaPxY, currentFrame.top + minFramePx)
            )
            CropDragHandle.NONE, CropDragHandle.MOVE -> currentFrame
        }

        if (isFrameInsideImage(srcWidth, srcHeight, layout, candidate)) {
            return candidate
        }

        // Binary-search the largest valid fraction t in [0..1] along the drag so handles glide cleanly along rotated edges.
        var lo = 0f
        var hi = 1f
        var best = currentFrame
        repeat(10) {
            val mid = (lo + hi) / 2f
            val interp = FrameRect(
                left = currentFrame.left + (candidate.left - currentFrame.left) * mid,
                top = currentFrame.top + (candidate.top - currentFrame.top) * mid,
                right = currentFrame.right + (candidate.right - currentFrame.right) * mid,
                bottom = currentFrame.bottom + (candidate.bottom - currentFrame.bottom) * mid
            )
            if (isFrameInsideImage(srcWidth, srcHeight, layout, interp)) {
                best = interp
                lo = mid
            } else {
                hi = mid
            }
        }
        return best
    }

    /**
     * Converts a live Free crop frame into exact affine [CropTransformState] so the viewport
     * can smoothly spring-animate the framed pixels to fill the centered crop window.
     */
    fun commitFreeFrame(
        srcWidth: Int,
        srcHeight: Int,
        state: CropTransformState,
        layout: ViewportLayout,
        liveFrame: FrameRect
    ): CropTransformState {
        val newAspect = (liveFrame.width / liveFrame.height.coerceAtLeast(1f)).coerceIn(MIN_ASPECT, MAX_ASPECT)
        val (newOffsetX, newOffsetY) = screenToSourcePoint(liveFrame.centerX, liveFrame.centerY, layout)
        val minScaleForLive = minScaleForFrame(
            srcWidth = srcWidth,
            srcHeight = srcHeight,
            frameWidth = liveFrame.width,
            frameHeight = liveFrame.height,
            totalAngleDeg = state.totalRotationDegrees
        )
        val newZoom = (layout.displayScale / minScaleForLive.coerceAtLeast(1e-6f)).coerceIn(MIN_ZOOM, MAX_ZOOM)
        return clamp(
            srcWidth = srcWidth,
            srcHeight = srcHeight,
            state = state.copy(
                offsetX = newOffsetX,
                offsetY = newOffsetY,
                zoom = newZoom,
                aspectPreset = CropAspectPreset.FREE,
                freeAspectRatio = newAspect
            )
        )
    }
}
