package com.rapli.magivant.desktop

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import com.rapli.magivant.image.CropTransformState
import com.rapli.magivant.image.ImageCropMath
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.Codec
import org.jetbrains.skia.Data
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image as SkiaImage
import org.jetbrains.skia.ImageInfo
import org.jetbrains.skia.Rect
import org.jetbrains.skia.SamplingMode
import org.jetbrains.skia.Surface
import org.w3c.dom.NamedNodeMap
import org.w3c.dom.Node
import java.awt.AlphaComposite
import java.awt.RenderingHints
import java.awt.image.BufferedImage
import java.io.File
import java.io.IOException
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.util.UUID
import java.util.prefs.Preferences
import javax.imageio.ImageIO
import javax.imageio.metadata.IIOMetadataNode

data class DesktopBannerFrame(
    val bitmap: ImageBitmap,
    val delayMs: Long
)

class DesktopBannerStorage(
    private val bannerDir: File = defaultBannerDirectory(),
    private val preferences: Preferences = Preferences.userRoot().node("com/rapli/magivant-dac")
) {
    private val mutex = Mutex()

    fun getBannerPath(): String? {
        val path = preferences.get(KEY_CUSTOM_BANNER, null)?.takeIf(String::isNotBlank) ?: return null
        return path.takeIf { File(it).isFile }
    }

    suspend fun saveBanner(source: File): String = withContext(Dispatchers.IO) {
        mutex.withLock {
            if (!source.isFile) throw IOException("Selected banner file does not exist.")
            val length = source.length()
            if (length <= 0L) throw IOException("Selected image file is empty.")
            if (length > MAX_BANNER_BYTES) throw IOException("Banner image must be no larger than 20 MB.")

            if (!canDecodeBanner(source)) {
                throw IOException("Unsupported or unreadable image file.")
            }

            if (!bannerDir.exists() && !bannerDir.mkdirs()) {
                throw IOException("Cannot create banner storage directory.")
            }

            val ext = source.extension.lowercase().takeIf { it in supportedExtensions } ?: "img"
            val target = File(bannerDir, "${FILE_PREFIX}${UUID.randomUUID()}.$ext")
            val temp = File.createTempFile(FILE_PREFIX, ".tmp", bannerDir)
            try {
                source.inputStream().use { input ->
                    temp.outputStream().use { output -> input.copyTo(output) }
                }
                moveReplacing(temp.toPath(), target.toPath())
            } catch (error: Exception) {
                temp.delete()
                target.delete()
                throw error
            }

            val previousPath = preferences.get(KEY_CUSTOM_BANNER, null)
            preferences.put(KEY_CUSTOM_BANNER, target.absolutePath)
            runCatching { preferences.flush() }

            cachedCustomBanner = null
            deleteOldBannerFiles(keep = target)
            if (!previousPath.isNullOrBlank() && previousPath != target.absolutePath) {
                val prevFile = File(previousPath)
                if (prevFile.parentFile?.canonicalFile == bannerDir.canonicalFile) {
                    prevFile.delete()
                }
            }

            target.absolutePath
        }
    }

    suspend fun saveCroppedBanner(source: File, state: CropTransformState): String = withContext(Dispatchers.IO) {
        mutex.withLock {
            if (!source.isFile) throw IOException("Selected banner file does not exist.")
            val length = source.length()
            if (length <= 0L) throw IOException("Selected image file is empty.")
            if (length > MAX_BANNER_BYTES) throw IOException("Banner image must be no larger than 20 MB.")

            val decoded = decodeSourceToSkiaBitmap(source)
                ?: throw IOException("Unsupported or unreadable image file.")
            val croppedBytes: ByteArray
            val ext: String
            try {
                val sourceExt = source.extension.lowercase()
                val usePng = !decoded.isOpaque || sourceExt in setOf("png", "webp", "ico")
                ext = if (usePng) "png" else "jpg"
                val format = if (usePng) EncodedImageFormat.PNG else EncodedImageFormat.JPEG
                val quality = if (usePng) 100 else 92
                croppedBytes = cropSkiaBitmapToBytes(decoded, state, format, quality)
            } finally {
                decoded.close()
            }

            if (!bannerDir.exists() && !bannerDir.mkdirs()) {
                throw IOException("Cannot create banner storage directory.")
            }

            val target = File(bannerDir, "${FILE_PREFIX}${UUID.randomUUID()}.$ext")
            val temp = File.createTempFile(FILE_PREFIX, ".tmp", bannerDir)
            try {
                temp.writeBytes(croppedBytes)
                moveReplacing(temp.toPath(), target.toPath())
            } catch (error: Exception) {
                temp.delete()
                target.delete()
                throw error
            }

            val previousPath = preferences.get(KEY_CUSTOM_BANNER, null)
            preferences.put(KEY_CUSTOM_BANNER, target.absolutePath)
            runCatching { preferences.flush() }

            cachedCustomBanner = null
            deleteOldBannerFiles(keep = target)
            if (!previousPath.isNullOrBlank() && previousPath != target.absolutePath) {
                val prevFile = File(previousPath)
                if (prevFile.parentFile?.canonicalFile == bannerDir.canonicalFile) {
                    prevFile.delete()
                }
            }

            target.absolutePath
        }
    }

    suspend fun clearBanner() = withContext(Dispatchers.IO) {
        mutex.withLock {
            preferences.remove(KEY_CUSTOM_BANNER)
            runCatching { preferences.flush() }
            cachedCustomBanner = null
            deleteOldBannerFiles(keep = null)
        }
    }

    private fun moveReplacing(source: Path, target: Path) {
        try {
            Files.move(source, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
        } catch (_: AtomicMoveNotSupportedException) {
            Files.move(source, target, StandardCopyOption.REPLACE_EXISTING)
        } catch (_: UnsupportedOperationException) {
            Files.move(source, target, StandardCopyOption.REPLACE_EXISTING)
        }
    }

    private fun deleteOldBannerFiles(keep: File?) {
        val canonicalDir = runCatching { bannerDir.canonicalFile }.getOrNull() ?: return
        bannerDir.listFiles()?.filter { file ->
            file != keep &&
                file.name.startsWith(FILE_PREFIX) &&
                runCatching { file.canonicalFile.parentFile == canonicalDir }.getOrDefault(false)
        }?.forEach { it.delete() }
    }

    companion object {
        const val KEY_CUSTOM_BANNER = "custom_banner_path"
        const val MAX_BANNER_BYTES = 20L * 1024L * 1024L
        private const val FILE_PREFIX = "custom_banner_"
        val supportedExtensions = setOf("jpg", "jpeg", "png", "gif", "webp", "bmp", "tif", "tiff", "ico")

        private fun defaultBannerDirectory(): File {
            val dataHome = System.getenv("XDG_DATA_HOME")?.takeIf(String::isNotBlank)
                ?: File(System.getProperty("user.home"), ".local/share").absolutePath
            return File(dataHome, "magivant-dac/banner")
        }
    }
}

private const val DEFAULT_BANNER_RESOURCE = "magivant_banner.jpg"
private const val MAX_GIF_FRAMES = 240
private const val MAX_BANNER_DECODE_WIDTH = 1280

private data class BannerCacheKey(
    val path: String,
    val lastModified: Long,
    val length: Long
)

private data class CachedBannerEntry(
    val key: BannerCacheKey,
    val frames: List<DesktopBannerFrame>
)

@Volatile
private var cachedCustomBanner: CachedBannerEntry? = null

@Volatile
private var cachedDefaultBanner: List<DesktopBannerFrame>? = null

fun peekCachedBannerFrames(customPath: String?): List<DesktopBannerFrame>? {
    val customFile = customPath?.takeIf(String::isNotBlank)?.let(::File)?.takeIf(File::isFile)
    if (customFile != null) {
        val key = BannerCacheKey(customFile.absolutePath, customFile.lastModified(), customFile.length())
        val cached = cachedCustomBanner
        if (cached != null && cached.key == key) return cached.frames
        return null
    }
    return cachedDefaultBanner
}

suspend fun loadBannerFrames(customPath: String?): List<DesktopBannerFrame> = withContext(Dispatchers.IO) {
    val customFile = customPath?.takeIf(String::isNotBlank)?.let(::File)?.takeIf(File::isFile)
    if (customFile != null) {
        val key = BannerCacheKey(customFile.absolutePath, customFile.lastModified(), customFile.length())
        val cached = cachedCustomBanner
        if (cached != null && cached.key == key) return@withContext cached.frames

        val frames = runCatching {
            if (customFile.length() !in 1L..DesktopBannerStorage.MAX_BANNER_BYTES) return@runCatching emptyList()
            val bytes = customFile.readBytes()
            decodeWithSkia(bytes).ifEmpty {
                if (customFile.extension.equals("gif", ignoreCase = true)) {
                    decodeGifFrames(customFile)
                } else {
                    decodeSingleFrame(customFile)
                }
            }
        }.getOrNull()
        if (!frames.isNullOrEmpty()) {
            cachedCustomBanner = CachedBannerEntry(key, frames)
            return@withContext frames
        }
    }
    cachedDefaultBanner ?: loadDefaultBannerFrames().also { frames ->
        if (frames.isNotEmpty()) cachedDefaultBanner = frames
    }
}

suspend fun isAnimatedImageFile(file: File): Boolean = withContext(Dispatchers.IO) {
    if (!file.isFile || file.length() !in 1L..DesktopBannerStorage.MAX_BANNER_BYTES) return@withContext false
    runCatching {
        val bytes = file.readBytes()
        Data.makeFromBytes(bytes).use { data ->
            Codec.makeFromData(data).use { codec ->
                codec.frameCount > 1
            }
        }
    }.getOrDefault(false)
}

suspend fun decodeBannerForCrop(
    file: File,
    maxDimension: Int = 2048
): ImageBitmap? = withContext(Dispatchers.IO) {
    if (!file.isFile || file.length() !in 1L..DesktopBannerStorage.MAX_BANNER_BYTES) return@withContext null
    val bitmap = decodeSourceToSkiaBitmap(file) ?: return@withContext null
    try {
        SkiaImage.makeFromBitmap(bitmap).use { image ->
            val largest = maxOf(image.width, image.height)
            if (largest <= maxDimension || maxDimension <= 0) {
                return@withContext image.toComposeImageBitmap()
            }
            val scale = maxDimension.toFloat() / largest.toFloat()
            val targetW = (image.width * scale).toInt().coerceAtLeast(1)
            val targetH = (image.height * scale).toInt().coerceAtLeast(1)
            Surface.makeRasterN32Premul(targetW, targetH).use { surface ->
                surface.canvas.drawImageRect(
                    image = image,
                    src = Rect.makeWH(image.width.toFloat(), image.height.toFloat()),
                    dst = Rect.makeWH(targetW.toFloat(), targetH.toFloat()),
                    samplingMode = SamplingMode.LINEAR,
                    paint = null,
                    strict = false
                )
                surface.makeImageSnapshot().use { snapshot ->
                    snapshot.toComposeImageBitmap()
                }
            }
        }
    } finally {
        bitmap.close()
    }
}

private fun decodeSourceToSkiaBitmap(file: File): Bitmap? {
    if (!file.isFile || file.length() !in 1L..DesktopBannerStorage.MAX_BANNER_BYTES) return null
    val skiaBitmap = runCatching {
        val bytes = file.readBytes()
        if (bytes.isEmpty()) return null
        Data.makeFromBytes(bytes).use { data ->
            Codec.makeFromData(data).use { codec ->
                if (codec.width <= 0 || codec.height <= 0) return null
                codec.readPixels()
            }
        }
    }.getOrNull()
    if (skiaBitmap != null) return skiaBitmap

    return runCatching {
        val awt = ImageIO.read(file) ?: return null
        val pngBytes = java.io.ByteArrayOutputStream().use { out ->
            if (!ImageIO.write(awt, "png", out)) return null
            out.toByteArray()
        }
        awt.flush()
        Data.makeFromBytes(pngBytes).use { data ->
            Codec.makeFromData(data).use { codec ->
                codec.readPixels()
            }
        }
    }.getOrNull()
}

private fun cropSkiaBitmapToBytes(
    source: Bitmap,
    state: CropTransformState,
    format: EncodedImageFormat,
    quality: Int,
    maxWidth: Int = 1600,
    maxHeight: Int = 1600
): ByteArray {
    val export = ImageCropMath.computeExportTransform(
        srcWidth = source.width,
        srcHeight = source.height,
        state = state,
        maxWidth = maxWidth,
        maxHeight = maxHeight
    )

    SkiaImage.makeFromBitmap(source).use { sourceImage ->
        Surface.makeRasterN32Premul(export.outputWidth, export.outputHeight).use { outSurface ->
            val canvas = outSurface.canvas
            canvas.save()
            canvas.translate(export.outputWidth / 2f, export.outputHeight / 2f)
            canvas.rotate(export.totalRotationDegrees)
            canvas.scale(export.drawScale, export.drawScale)
            canvas.translate(-export.offsetX, -export.offsetY)
            canvas.drawImageRect(
                image = sourceImage,
                src = Rect.makeWH(source.width.toFloat(), source.height.toFloat()),
                dst = Rect.makeXYWH(
                    -source.width / 2f,
                    -source.height / 2f,
                    source.width.toFloat(),
                    source.height.toFloat()
                ),
                samplingMode = SamplingMode.LINEAR,
                paint = null,
                strict = false
            )
            canvas.restore()

            outSurface.makeImageSnapshot().use { finalImage ->
                val encoded = finalImage.encodeToData(format, quality)
                    ?: throw IOException("Cannot encode cropped banner image.")
                encoded.use { return it.bytes }
            }
        }
    }
}

private fun canDecodeBanner(file: File): Boolean {
    val skiaOk = runCatching {
        val bytes = file.readBytes()
        Data.makeFromBytes(bytes).use { data ->
            Codec.makeFromData(data).use { codec ->
                codec.width > 0 && codec.height > 0
            }
        }
    }.getOrDefault(false)
    if (skiaOk) return true
    return runCatching {
        val decoded = ImageIO.read(file) ?: return false
        val valid = decoded.width > 0 && decoded.height > 0
        decoded.flush()
        valid
    }.getOrDefault(false)
}

private fun decodeWithSkia(bytes: ByteArray): List<DesktopBannerFrame> {
    if (bytes.isEmpty()) return emptyList()
    return Data.makeFromBytes(bytes).use { data ->
        Codec.makeFromData(data).use { codec ->
            if (codec.width <= 0 || codec.height <= 0) return emptyList()
            val frameCount = codec.frameCount
            if (frameCount <= 1) {
                val bitmap = codec.readPixels()
                try {
                    return listOf(DesktopBannerFrame(bitmapToScaledImageBitmap(bitmap, MAX_BANNER_DECODE_WIDTH), 0L))
                } finally {
                    bitmap.close()
                }
            }

            val limitedCount = frameCount.coerceAtMost(MAX_GIF_FRAMES)
            val info = ImageInfo.makeN32Premul(codec.width, codec.height)
            val decodedBitmaps = ArrayList<Bitmap>(limitedCount)
            val frames = ArrayList<DesktopBannerFrame>(limitedCount)
            try {
                for (i in 0 until limitedCount) {
                    val frameInfo = codec.getFrameInfo(i)
                    val requiredIndex = frameInfo.requiredFrame
                    val target = Bitmap()
                    if (requiredIndex in 0 until i) {
                        val prev = decodedBitmaps[requiredIndex]
                        target.allocPixels(info)
                        val bytesCopy = prev.readPixels(info, info.minRowBytes, 0, 0)
                        if (bytesCopy != null) {
                            target.installPixels(info, bytesCopy, info.minRowBytes)
                        }
                        codec.readPixels(target, i, requiredIndex)
                    } else {
                        target.allocPixels(info)
                        codec.readPixels(target, i)
                    }
                    decodedBitmaps.add(target)

                    val delayMs = frameInfo.duration.toLong()
                        .let { if (it <= 0L) 100L else it }
                        .coerceIn(20L, 5000L)
                    frames.add(DesktopBannerFrame(bitmapToScaledImageBitmap(target, MAX_BANNER_DECODE_WIDTH), delayMs))
                }
            } finally {
                for (bitmap in decodedBitmaps) {
                    bitmap.close()
                }
            }
            frames
        }
    }
}

private fun bitmapToScaledImageBitmap(source: Bitmap, maxWidth: Int): ImageBitmap {
    SkiaImage.makeFromBitmap(source).use { image ->
        if (image.width <= maxWidth || maxWidth <= 0) {
            return image.toComposeImageBitmap()
        }
        val targetWidth = maxWidth
        val targetHeight = (image.height.toLong() * targetWidth / image.width).toInt().coerceAtLeast(1)
        Surface.makeRasterN32Premul(targetWidth, targetHeight).use { surface ->
            surface.canvas.drawImageRect(
                image = image,
                src = Rect.makeWH(image.width.toFloat(), image.height.toFloat()),
                dst = Rect.makeWH(targetWidth.toFloat(), targetHeight.toFloat()),
                samplingMode = SamplingMode.LINEAR,
                paint = null,
                strict = false
            )
            surface.makeImageSnapshot().use { snapshot ->
                return snapshot.toComposeImageBitmap()
            }
        }
    }
}

private fun decodeSingleFrame(file: File): List<DesktopBannerFrame> {
    val image = ImageIO.read(file) ?: return emptyList()
    val scaled = downscaleIfNeeded(image, MAX_BANNER_DECODE_WIDTH)
    val bitmap = scaled.toComposeImageBitmap()
    if (scaled !== image) scaled.flush()
    image.flush()
    return listOf(DesktopBannerFrame(bitmap, 0L))
}

private fun downscaleIfNeeded(src: BufferedImage, maxWidth: Int): BufferedImage {
    if (src.width <= maxWidth || maxWidth <= 0) return src
    val targetWidth = maxWidth
    val targetHeight = (src.height.toLong() * targetWidth / src.width).toInt().coerceAtLeast(1)
    val type = if (src.colorModel.hasAlpha()) BufferedImage.TYPE_INT_ARGB else BufferedImage.TYPE_INT_RGB
    val scaled = BufferedImage(targetWidth, targetHeight, type)
    val g = scaled.createGraphics()
    g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR)
    g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY)
    g.drawImage(src, 0, 0, targetWidth, targetHeight, null)
    g.dispose()
    return scaled
}

private fun decodeGifFrames(file: File): List<DesktopBannerFrame> {
    val readers = ImageIO.getImageReadersByFormatName("gif")
    if (!readers.hasNext()) return decodeSingleFrame(file)
    val reader = readers.next()
    try {
        ImageIO.createImageInputStream(file).use { stream ->
            reader.input = stream
            val count = reader.getNumImages(true).coerceAtMost(MAX_GIF_FRAMES)
            if (count <= 1) return decodeSingleFrame(file)

            val firstImage = reader.read(0)
            var canvasWidth = firstImage.width
            var canvasHeight = firstImage.height
            runCatching {
                val streamMeta = reader.streamMetadata
                if (streamMeta != null) {
                    val root = streamMeta.getAsTree("javax_imageio_gif_stream_1.0") as? IIOMetadataNode
                    val descriptor = root?.getElementsByTagName("LogicalScreenDescriptor")?.item(0)
                    val attrs = descriptor?.attributes
                    canvasWidth = attrs?.getIntAttr("logicalScreenWidth") ?: canvasWidth
                    canvasHeight = attrs?.getIntAttr("logicalScreenHeight") ?: canvasHeight
                }
            }

            val canvas = BufferedImage(canvasWidth.coerceAtLeast(1), canvasHeight.coerceAtLeast(1), BufferedImage.TYPE_INT_ARGB)
            val result = ArrayList<DesktopBannerFrame>(count)

            for (i in 0 until count) {
                val frameImage = if (i == 0) firstImage else reader.read(i)
                var left = 0
                var top = 0
                var delayMs = 100L
                var disposal = "none"

                runCatching {
                    val meta = reader.getImageMetadata(i)
                    val root = meta.getAsTree("javax_imageio_gif_image_1.0") as? IIOMetadataNode
                    val descriptor = root?.getElementsByTagName("ImageDescriptor")?.item(0)
                    descriptor?.attributes?.let { attrs ->
                        left = attrs.getIntAttr("imageLeftPosition") ?: 0
                        top = attrs.getIntAttr("imageTopPosition") ?: 0
                    }
                    val gce = root?.getElementsByTagName("GraphicControlExtension")?.item(0)
                    gce?.attributes?.let { attrs ->
                        val rawDelay = attrs.getIntAttr("delayTime") ?: 10
                        delayMs = (rawDelay * 10L).coerceIn(20L, 5000L)
                        disposal = attrs.getNamedItem("disposalMethod")?.nodeValue ?: "none"
                    }
                }

                val backup = if (disposal == "restoreToPrevious") copyImage(canvas) else null
                val g = canvas.createGraphics()
                g.drawImage(frameImage, left, top, null)
                g.dispose()

                result.add(DesktopBannerFrame(copyImage(canvas).toComposeImageBitmap(), delayMs))

                when (disposal) {
                    "restoreToBackgroundColor" -> {
                        val cg = canvas.createGraphics()
                        cg.composite = AlphaComposite.Clear
                        cg.fillRect(left, top, frameImage.width, frameImage.height)
                        cg.dispose()
                    }
                    "restoreToPrevious" -> if (backup != null) {
                        val cg = canvas.createGraphics()
                        cg.composite = AlphaComposite.Src
                        cg.drawImage(backup, 0, 0, null)
                        cg.dispose()
                    }
                }
            }
            return result
        }
    } finally {
        reader.dispose()
    }
}

private fun copyImage(src: BufferedImage): BufferedImage {
    val copy = BufferedImage(src.width, src.height, BufferedImage.TYPE_INT_ARGB)
    val g = copy.createGraphics()
    g.drawImage(src, 0, 0, null)
    g.dispose()
    return copy
}

private fun NamedNodeMap.getIntAttr(name: String): Int? =
    getNamedItem(name)?.let(Node::getNodeValue)?.toIntOrNull()

private fun loadDefaultBannerFrames(): List<DesktopBannerFrame> = runCatching {
    val classLoader = Thread.currentThread().contextClassLoader
        ?: DesktopBannerStorage::class.java.classLoader
        ?: ClassLoader.getSystemClassLoader()
    val stream = classLoader.getResourceAsStream(DEFAULT_BANNER_RESOURCE)
        ?: return emptyList()
    stream.use { input ->
        val image = ImageIO.read(input) ?: return emptyList()
        val scaled = downscaleIfNeeded(image, MAX_BANNER_DECODE_WIDTH)
        val bitmap = scaled.toComposeImageBitmap()
        if (scaled !== image) scaled.flush()
        image.flush()
        listOf(DesktopBannerFrame(bitmap, 0L))
    }
}.getOrDefault(emptyList())
