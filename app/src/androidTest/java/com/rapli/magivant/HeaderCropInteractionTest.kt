package com.rapli.magivant

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.platform.app.InstrumentationRegistry
import com.rapli.magivant.image.CropAspectPreset
import com.rapli.magivant.image.CropTransformState
import com.rapli.magivant.ui.components.MagivantImageCropDialog
import com.rapli.magivant.ui.util.clearCustomHeaderImage
import com.rapli.magivant.ui.util.cropBitmap
import com.rapli.magivant.ui.util.getHeaderImage
import com.rapli.magivant.ui.util.saveCroppedHeaderBitmap
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.io.File

class HeaderCropInteractionTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    @After
    fun tearDown() {
        runBlocking { context.clearCustomHeaderImage() }
    }

    @Test
    fun cropDialog_confirmsAndSaves16By9Header() {
        val source = Bitmap.createBitmap(640, 480, Bitmap.Config.ARGB_8888).apply {
            eraseColor(android.graphics.Color.BLUE)
        }
        var confirmedState: CropTransformState? = null
        try {
            composeRule.setContent {
                MaterialTheme {
                    MagivantImageCropDialog(
                        sourceBitmap = source,
                        isSaving = false,
                        onDismiss = {},
                        onConfirm = { confirmedState = it }
                    )
                }
            }
            composeRule.onNodeWithText("Crop banner").assertIsDisplayed()
            composeRule.onNodeWithText("Apply").performClick()
            composeRule.waitForIdle()

            val state = requireNotNull(confirmedState)
            assertEquals(CropAspectPreset.BANNER_16_9, state.aspectPreset)

            val savedUri = runBlocking { context.saveCroppedHeaderBitmap(source, state) }
            val savedFile = File(requireNotNull(Uri.parse(savedUri).path))
            assertTrue(savedFile.isFile && savedFile.length() > 0)
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(savedFile.absolutePath, bounds)
            assertEquals(640, bounds.outWidth)
            assertEquals(360, bounds.outHeight)
            assertEquals(savedUri, context.getHeaderImage())
        } finally {
            source.recycle()
        }
    }

    @Test
    fun cropDialog_cancelLeavesHeaderUnchanged() {
        val source = Bitmap.createBitmap(640, 480, Bitmap.Config.ARGB_8888).apply {
            eraseColor(android.graphics.Color.RED)
        }
        var dismissed = false
        var confirmed = false
        try {
            composeRule.setContent {
                MaterialTheme {
                    MagivantImageCropDialog(
                        sourceBitmap = source,
                        isSaving = false,
                        onDismiss = { dismissed = true },
                        onConfirm = { confirmed = true }
                    )
                }
            }
            composeRule.onNodeWithContentDescription("Cancel crop").performClick()
            composeRule.waitForIdle()

            assertTrue(dismissed)
            assertFalse(confirmed)
        } finally {
            source.recycle()
        }
    }

    @Test
    fun cropBitmap_supportsRotationAndSquareAspect() {
        val source = Bitmap.createBitmap(800, 400, Bitmap.Config.ARGB_8888).apply {
            eraseColor(android.graphics.Color.GREEN)
        }
        val cropped = cropBitmap(
            source = source,
            state = CropTransformState(
                rotationQuarterTurns = 1,
                aspectPreset = CropAspectPreset.SQUARE_1_1
            )
        )
        try {
            assertEquals(400, cropped.width)
            assertEquals(400, cropped.height)
        } finally {
            cropped.recycle()
            source.recycle()
        }
    }

    @Test
    fun cropBitmap_supportsFreeCropAndFineRotation() {
        val source = Bitmap.createBitmap(1000, 500, Bitmap.Config.ARGB_8888).apply {
            eraseColor(android.graphics.Color.YELLOW)
        }
        val cropped = cropBitmap(
            source = source,
            state = CropTransformState(
                aspectPreset = CropAspectPreset.FREE,
                freeAspectRatio = 2f,
                fineRotationDegrees = 15f
            )
        )
        try {
            assertEquals(2f, cropped.width.toFloat() / cropped.height.toFloat(), 0.02f)
        } finally {
            cropped.recycle()
            source.recycle()
        }
    }
}
