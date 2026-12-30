package com.rapli.magivant.image

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

class ImageCropMathTest {
    @Test
    fun banner16By9On4By3ImageOutputs640x360() {
        val (outW, outH) = ImageCropMath.computeOutputDimensions(
            srcWidth = 640,
            srcHeight = 480,
            state = CropTransformState(aspectPreset = CropAspectPreset.BANNER_16_9)
        )
        assertEquals(640, outW)
        assertEquals(360, outH)
    }

    @Test
    fun fineRotationGuaranteesZeroBlackCornersAtArbitraryAngles() {
        listOf(-45f, -30f, -15f, 15f, 30f, 45f).forEach { angle ->
            val state = CropTransformState(
                aspectPreset = CropAspectPreset.BANNER_16_9,
                fineRotationDegrees = angle,
                offsetX = 5000f,
                offsetY = -5000f
            )
            val export = ImageCropMath.computeExportTransform(1200, 800, state)
            val rad = export.totalRotationDegrees.toDouble() * (PI / 180.0)
            val cosA = cos(rad).toFloat()
            val sinA = sin(rad).toFloat()
            val hw = export.outputWidth / 2f
            val hh = export.outputHeight / 2f
            val corners = listOf(-hw to -hh, hw to -hh, -hw to hh, hw to hh)
            corners.forEach { (cx, cy) ->
                val sx = (cx * cosA + cy * sinA) / export.drawScale + export.offsetX
                val sy = (-cx * sinA + cy * cosA) / export.drawScale + export.offsetY
                assertTrue("Angle $angle sx=$sx out of bounds", sx in -600.5f..600.5f)
                assertTrue("Angle $angle sy=$sy out of bounds", sy in -400.5f..400.5f)
            }
        }
    }

    @Test
    fun focalPointZoomKeepsPointUnderCursorStationary() {
        val initial = CropTransformState(zoom = 1.5f, aspectPreset = CropAspectPreset.SQUARE_1_1)
        val layoutBefore = ImageCropMath.computeViewportLayout(1000, 1000, initial, 500f, 500f, 20f)
        val focalX = layoutBefore.frameLeft + layoutBefore.frameWidth * 0.25f
        val focalY = layoutBefore.frameTop + layoutBefore.frameHeight * 0.75f
        val srcBefore = ImageCropMath.screenToSourcePoint(focalX, focalY, layoutBefore)

        val zoomed = ImageCropMath.applyPanAndZoom(
            srcWidth = 1000,
            srcHeight = 1000,
            state = initial,
            layout = layoutBefore,
            panDeltaPxX = 0f,
            panDeltaPxY = 0f,
            zoomFactor = 1.5f,
            focalPxX = focalX,
            focalPxY = focalY
        )
        val layoutAfter = ImageCropMath.computeViewportLayout(1000, 1000, zoomed, 500f, 500f, 20f)
        val srcAfter = ImageCropMath.screenToSourcePoint(focalX, focalY, layoutAfter)

        assertEquals(srcBefore.first, srcAfter.first, 0.5f)
        assertEquals(srcBefore.second, srcAfter.second, 0.5f)
    }

    @Test
    fun quarterTurnRotationUpdatesTotalAngleAndOriginalOutputDims() {
        val initial = CropTransformState(aspectPreset = CropAspectPreset.ORIGINAL)
        val cw = ImageCropMath.rotateByQuarterTurns(1000, 500, initial, +1)
        assertEquals(90f, cw.totalRotationDegrees, 0.001f)
        assertEquals(500 to 1000, ImageCropMath.computeOutputDimensions(1000, 500, cw))

        val ccw = ImageCropMath.rotateByQuarterTurns(1000, 500, initial, -1)
        assertEquals(270f, ccw.totalRotationDegrees, 0.001f)
    }

    @Test
    fun dragLiveFreeFrameStaysInsideRotatedImageAndCommitsCleanly() {
        val state = CropTransformState(
            aspectPreset = CropAspectPreset.FREE,
            freeAspectRatio = 1f,
            fineRotationDegrees = 20f,
            zoom = 1.2f
        )
        val layout = ImageCropMath.computeViewportLayout(1000, 800, state, 600f, 600f, 40f)
        val dragged = ImageCropMath.dragLiveFreeFrame(
            srcWidth = 1000,
            srcHeight = 800,
            layout = layout,
            currentFrame = layout.frameRect,
            handle = CropDragHandle.TOP_LEFT,
            deltaPxX = 60f,
            deltaPxY = 40f,
            minFramePx = 48f
        )
        assertTrue(ImageCropMath.isFrameInsideImage(1000, 800, layout, dragged, epsilon = 0.5f))

        val committed = ImageCropMath.commitFreeFrame(1000, 800, state, layout, dragged)
        assertEquals(CropAspectPreset.FREE, committed.aspectPreset)
        assertEquals(dragged.width / dragged.height, committed.freeAspectRatio!!, 0.01f)
    }

    @Test
    fun elasticOverscrollSnapsBackOnClamp() {
        val state = CropTransformState(zoom = 2f, aspectPreset = CropAspectPreset.SQUARE_1_1)
        val layout = ImageCropMath.computeViewportLayout(1000, 1000, state, 400f, 400f, 0f)
        val elastic = ImageCropMath.applyPanAndZoom(
            srcWidth = 1000,
            srcHeight = 1000,
            state = state,
            layout = layout,
            panDeltaPxX = 1000f,
            panDeltaPxY = 0f,
            zoomFactor = 1f,
            allowElasticOverscroll = true
        )
        assertTrue(elastic.offsetX < -250f)
        val snapped = ImageCropMath.clamp(1000, 1000, elastic)
        assertEquals(-250f, snapped.offsetX, 0.5f)
    }

    @Test
    fun hitTestHandlePrioritizesCornersOverEdgesOverMove() {
        val frame = FrameRect(100f, 100f, 300f, 300f)
        assertEquals(CropDragHandle.TOP_LEFT, ImageCropMath.hitTestHandle(100f, 100f, frame, 18f))
        assertEquals(CropDragHandle.BOTTOM_RIGHT, ImageCropMath.hitTestHandle(300f, 300f, frame, 18f))
        assertEquals(CropDragHandle.LEFT, ImageCropMath.hitTestHandle(100f, 200f, frame, 18f))
        assertEquals(CropDragHandle.BOTTOM, ImageCropMath.hitTestHandle(200f, 300f, frame, 18f))
        assertEquals(CropDragHandle.MOVE, ImageCropMath.hitTestHandle(200f, 200f, frame, 18f))
        assertEquals(CropDragHandle.NONE, ImageCropMath.hitTestHandle(20f, 20f, frame, 18f))
    }
}
