package com.rapli.magivant.desktop

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.w3c.dom.NamedNodeMap
import org.w3c.dom.Node
import java.awt.AlphaComposite
import java.awt.image.BufferedImage
import java.io.File
import java.io.IOException
import java.nio.file.Files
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

            val decoded = runCatching { ImageIO.read(source) }.getOrNull()
                ?: throw IOException("Unsupported or unreadable image file.")
            decoded.flush()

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
                Files.move(
                    temp.toPath(),
                    target.toPath(),
                    StandardCopyOption.ATOMIC_MOVE,
                    StandardCopyOption.REPLACE_EXISTING
                )
            } catch (error: Exception) {
                temp.delete()
                target.delete()
                throw error
            }

            val previousPath = preferences.get(KEY_CUSTOM_BANNER, null)
            preferences.put(KEY_CUSTOM_BANNER, target.absolutePath)
            runCatching { preferences.flush() }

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
            deleteOldBannerFiles(keep = null)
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
        val supportedExtensions = setOf("jpg", "jpeg", "png", "gif", "bmp", "webp")

        private fun defaultBannerDirectory(): File {
            val dataHome = System.getenv("XDG_DATA_HOME")?.takeIf(String::isNotBlank)
                ?: File(System.getProperty("user.home"), ".local/share").absolutePath
            return File(dataHome, "magivant-dac/banner")
        }
    }
}

private const val DEFAULT_BANNER_RESOURCE = "magivant_banner.jpg"
private const val MAX_GIF_FRAMES = 240

suspend fun loadBannerFrames(customPath: String?): List<DesktopBannerFrame> = withContext(Dispatchers.IO) {
    val customFile = customPath?.takeIf(String::isNotBlank)?.let(::File)?.takeIf(File::isFile)
    if (customFile != null) {
        val frames = runCatching {
            if (customFile.extension.equals("gif", ignoreCase = true)) {
                decodeGifFrames(customFile)
            } else {
                decodeSingleFrame(customFile)
            }
        }.getOrNull()
        if (!frames.isNullOrEmpty()) return@withContext frames
    }
    loadDefaultBannerFrames()
}

private fun decodeSingleFrame(file: File): List<DesktopBannerFrame> {
    val image = ImageIO.read(file) ?: return emptyList()
    return listOf(DesktopBannerFrame(image.toComposeImageBitmap(), 0L))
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
    val stream = Thread.currentThread().contextClassLoader.getResourceAsStream(DEFAULT_BANNER_RESOURCE)
        ?: return emptyList()
    stream.use { input ->
        val image = ImageIO.read(input) ?: return emptyList()
        listOf(DesktopBannerFrame(image.toComposeImageBitmap(), 0L))
    }
}.getOrDefault(emptyList())
