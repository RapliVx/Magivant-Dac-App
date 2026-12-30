package com.rapli.magivant.desktop

import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.awt.Color as AwtColor
import java.awt.image.BufferedImage
import java.io.File
import java.nio.file.Files
import java.util.UUID
import java.util.prefs.Preferences
import javax.imageio.ImageIO
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Surface
import com.rapli.magivant.image.CropAspectPreset
import com.rapli.magivant.image.CropTransformState

class DesktopBannerStorageTest {
    private lateinit var tempDir: File
    private lateinit var prefs: Preferences
    private lateinit var storage: DesktopBannerStorage

    @Before
    fun setUp() {
        tempDir = Files.createTempDirectory("magivant-banner-test-").toFile()
        prefs = Preferences.userRoot().node("com/rapli/magivant-dac-banner-test-${UUID.randomUUID()}")
        storage = DesktopBannerStorage(bannerDir = File(tempDir, "banner"), preferences = prefs)
    }

    @After
    fun tearDown() {
        runCatching { prefs.removeNode() }
        tempDir.deleteRecursively()
    }

    private fun writePng(name: String, color: AwtColor): File {
        val file = File(tempDir, name)
        val image = BufferedImage(4, 4, BufferedImage.TYPE_INT_RGB)
        val g = image.createGraphics()
        g.color = color
        g.fillRect(0, 0, 4, 4)
        g.dispose()
        assertTrue(ImageIO.write(image, "png", file))
        return file
    }

    @Test
    fun saveAndReplaceBannerCopiesBytesAndDeletesPreviousFile() = runBlocking {
        val firstSource = writePng("first.png", AwtColor.RED)
        val secondSource = writePng("second.png", AwtColor.BLUE)

        val firstSaved = File(storage.saveBanner(firstSource))
        assertTrue(firstSaved.isFile)
        assertEquals(firstSaved.absolutePath, storage.getBannerPath())

        val secondSaved = File(storage.saveBanner(secondSource))
        assertTrue(secondSaved.isFile)
        assertFalse(firstSaved.exists())
        assertEquals(secondSaved.absolutePath, storage.getBannerPath())
        assertEquals(secondSource.readBytes().toList(), secondSaved.readBytes().toList())
    }

    @Test
    fun clearBannerRemovesFileAndClearsPreference() = runBlocking {
        val source = writePng("banner.png", AwtColor.GREEN)
        val saved = File(storage.saveBanner(source))
        assertTrue(saved.isFile)

        storage.clearBanner()
        assertNull(storage.getBannerPath())
        assertFalse(saved.exists())
    }

    @Test
    fun invalidOrEmptyFileIsRejectedWithoutClobberingExistingBanner() = runBlocking {
        val valid = writePng("valid.png", AwtColor.CYAN)
        val savedPath = storage.saveBanner(valid)

        val empty = File(tempDir, "empty.png").apply { writeBytes(byteArrayOf()) }
        assertTrue(runCatching { storage.saveBanner(empty) }.isFailure)
        assertEquals(savedPath, storage.getBannerPath())

        val corrupt = File(tempDir, "corrupt.png").apply { writeText("not an image") }
        assertTrue(runCatching { storage.saveBanner(corrupt) }.isFailure)
        assertEquals(savedPath, storage.getBannerPath())
    }

    @Test
    fun loadBannerFramesLoadsBundledDefaultBanner() = runBlocking {
        val frames = loadBannerFrames(null)
        assertEquals(1, frames.size)
        val bitmap = frames.first().bitmap
        assertNotNull(bitmap)
        assertTrue(bitmap.width > 0 && bitmap.height > 0)
    }

    @Test
    fun saveAndLoadWebpBannerWorksEndToEnd() = runBlocking {
        val webpFile = File(tempDir, "sample.webp")
        Surface.makeRasterN32Premul(32, 16).use { surface ->
            surface.canvas.clear(0xFF336699.toInt())
            surface.makeImageSnapshot().use { image ->
                val encoded = image.encodeToData(EncodedImageFormat.WEBP, 90)
                assertNotNull(encoded)
                encoded!!.use { webpFile.writeBytes(it.bytes) }
            }
        }

        val savedPath = storage.saveBanner(webpFile)
        val frames = loadBannerFrames(savedPath)
        assertEquals(1, frames.size)
        assertEquals(32, frames.first().bitmap.width)
        assertEquals(16, frames.first().bitmap.height)
    }

    @Test
    fun oversizedBannerIsDownscaledToMaxDecodeWidth() = runBlocking {
        val file = File(tempDir, "wide.png")
        val image = BufferedImage(1600, 400, BufferedImage.TYPE_INT_RGB)
        val g = image.createGraphics()
        g.color = AwtColor.MAGENTA
        g.fillRect(0, 0, 1600, 400)
        g.dispose()
        assertTrue(ImageIO.write(image, "png", file))

        val savedPath = storage.saveBanner(file)
        val frames = loadBannerFrames(savedPath)
        assertEquals(1, frames.size)
        assertEquals(1280, frames.first().bitmap.width)
        assertEquals(320, frames.first().bitmap.height)
    }

    @Test
    fun saveCroppedBannerCrops16By9AndSupportsRotation() = runBlocking {
        val source = File(tempDir, "crop_src.png")
        val image = BufferedImage(640, 480, BufferedImage.TYPE_INT_RGB)
        val g = image.createGraphics()
        g.color = AwtColor.ORANGE
        g.fillRect(0, 0, 640, 480)
        g.dispose()
        assertTrue(ImageIO.write(image, "png", source))

        assertFalse(isAnimatedImageFile(source))

        val croppedPath = storage.saveCroppedBanner(
            source = source,
            state = CropTransformState(aspectPreset = CropAspectPreset.BANNER_16_9)
        )
        val croppedFrames = loadBannerFrames(croppedPath)
        assertEquals(1, croppedFrames.size)
        assertEquals(640, croppedFrames.first().bitmap.width)
        assertEquals(360, croppedFrames.first().bitmap.height)

        val rotatedPath = storage.saveCroppedBanner(
            source = source,
            state = CropTransformState(rotationQuarterTurns = 1, aspectPreset = CropAspectPreset.SQUARE_1_1)
        )
        val rotatedFrames = loadBannerFrames(rotatedPath)
        assertEquals(1, rotatedFrames.size)
        assertEquals(480, rotatedFrames.first().bitmap.width)
        assertEquals(480, rotatedFrames.first().bitmap.height)
    }

    @Test
    fun saveCroppedBannerSupportsFreeAspectAndFineRotation() = runBlocking {
        val source = File(tempDir, "free_src.png")
        val image = BufferedImage(1000, 500, BufferedImage.TYPE_INT_RGB)
        val g = image.createGraphics()
        g.color = AwtColor.PINK
        g.fillRect(0, 0, 1000, 500)
        g.dispose()
        assertTrue(ImageIO.write(image, "png", source))

        val croppedPath = storage.saveCroppedBanner(
            source = source,
            state = CropTransformState(
                aspectPreset = CropAspectPreset.FREE,
                freeAspectRatio = 2f,
                fineRotationDegrees = 15f
            )
        )
        val croppedFrames = loadBannerFrames(croppedPath)
        assertEquals(1, croppedFrames.size)
        val bmp = croppedFrames.first().bitmap
        assertEquals(2f, bmp.width.toFloat() / bmp.height.toFloat(), 0.02f)
    }
}
