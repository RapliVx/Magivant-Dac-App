package com.rapli.magivant.ui.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ImageDecoder
import android.graphics.Paint
import android.net.Uri
import com.rapli.magivant.image.CropTransformState
import com.rapli.magivant.image.ImageCropMath
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import kotlin.coroutines.coroutineContext
import kotlin.math.max
import kotlin.math.roundToInt

private const val HEADER_IMAGE_KEY = "header_image_uri"
private const val PREFS_NAME = "settings"
private const val MAX_IMAGE_BYTES = 20 * 1024 * 1024
private val headerMutex = Mutex()

fun Context.getHeaderImage(): String? =
    getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).getString(HEADER_IMAGE_KEY, null)

private fun Context.deleteOldHeaderImages(keep: File? = null) {
    filesDir.listFiles()?.filter {
        it != keep && (it.name.startsWith("custom_header_image_") || it.name.startsWith("cropped_header_")) &&
            it.canonicalFile.parentFile == filesDir.canonicalFile
    }?.forEach { it.delete() }
}

suspend fun Context.saveHeaderImage(uri: String): String = withContext(Dispatchers.IO) {
    headerMutex.withLock {
        val savedUri = copyUriToInternalStorage(Uri.parse(uri))
        val file = File(requireNotNull(savedUri.path))
        val prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (!prefs.edit().putString(HEADER_IMAGE_KEY, savedUri.toString()).commit()) {
            file.delete()
            throw IOException("Cannot save the header image setting.")
        }
        deleteOldHeaderImages(keep = file)
        savedUri.toString()
    }
}

suspend fun Context.clearCustomHeaderImage() = withContext(Dispatchers.IO) {
    headerMutex.withLock {
        val prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (!prefs.edit().remove(HEADER_IMAGE_KEY).commit()) throw IOException("Cannot clear the header image setting.")
        deleteOldHeaderImages()
    }
}

suspend fun Context.copyUriToInternalStorage(uri: Uri): Uri = withContext(Dispatchers.IO) {
    val file = File.createTempFile("custom_header_image_", ".img", filesDir)
    try {
        val input = contentResolver.openInputStream(uri) ?: throw IOException("Cannot open the selected image.")
        input.use { source ->
            file.outputStream().use { destination ->
                val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                var total = 0
                while (true) {
                    coroutineContext.ensureActive()
                    val count = source.read(buffer)
                    if (count < 0) break
                    total += count
                    if (total > MAX_IMAGE_BYTES) throw IOException("Header image must be no larger than 20 MB.")
                    destination.write(buffer, 0, count)
                }
                if (total == 0) throw IOException("The selected image is empty.")
            }
        }
        Uri.fromFile(file)
    } catch (e: Exception) {
        file.delete()
        throw e
    }
}

private fun Context.imageDecoderSource(uri: Uri): ImageDecoder.Source {
    return if (uri.scheme == "file" && !uri.path.isNullOrBlank()) {
        ImageDecoder.createSource(File(uri.path!!))
    } else {
        ImageDecoder.createSource(contentResolver, uri)
    }
}

suspend fun Context.isAnimatedHeaderUri(uri: Uri): Boolean = withContext(Dispatchers.IO) {
    val probed = runCatching {
        val source = imageDecoderSource(uri)
        var animated = false
        val drawable = ImageDecoder.decodeDrawable(source) { decoder, info, _ ->
            animated = info.isAnimated
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            decoder.setTargetSize(1, 1)
        }
        if (drawable is android.graphics.drawable.AnimatedImageDrawable) {
            animated = true
        }
        animated
    }.getOrNull()
    if (probed != null) return@withContext probed

    val mimeType = runCatching { contentResolver.getType(uri) }.getOrNull()
    mimeType?.contains("gif", ignoreCase = true) == true
}

suspend fun Context.decodeHeaderBitmapForCrop(
    uri: Uri,
    maxDimension: Int = 2048
): Bitmap = withContext(Dispatchers.IO) {
    val source = imageDecoderSource(uri)
    ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
        decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        val width = info.size.width
        val height = info.size.height
        val largest = max(width, height)
        if (largest > maxDimension && maxDimension > 0) {
            val scale = maxDimension.toFloat() / largest.toFloat()
            val targetW = (width * scale).roundToInt().coerceAtLeast(1)
            val targetH = (height * scale).roundToInt().coerceAtLeast(1)
            decoder.setTargetSize(targetW, targetH)
        }
    }
}

fun cropBitmap(
    source: Bitmap,
    state: CropTransformState,
    maxWidth: Int = 1600,
    maxHeight: Int = 1600
): Bitmap {
    val export = ImageCropMath.computeExportTransform(
        srcWidth = source.width,
        srcHeight = source.height,
        state = state,
        maxWidth = maxWidth,
        maxHeight = maxHeight
    )
    val result = Bitmap.createBitmap(export.outputWidth, export.outputHeight, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(result)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG or Paint.DITHER_FLAG)
    canvas.save()
    canvas.translate(export.outputWidth / 2f, export.outputHeight / 2f)
    canvas.rotate(export.totalRotationDegrees)
    canvas.scale(export.drawScale, export.drawScale)
    canvas.translate(-export.offsetX, -export.offsetY)
    canvas.drawBitmap(source, -source.width / 2f, -source.height / 2f, paint)
    canvas.restore()
    return result
}

suspend fun Context.saveCroppedHeaderBitmap(
    source: Bitmap,
    state: CropTransformState
): String = withContext(Dispatchers.IO) {
    headerMutex.withLock {
        val cropped = cropBitmap(source, state)
        val usePng = source.hasAlpha()
        val ext = if (usePng) ".png" else ".jpg"
        val file = File.createTempFile("cropped_header_", ext, filesDir)
        try {
            file.outputStream().use { out ->
                val ok = if (usePng) {
                    cropped.compress(Bitmap.CompressFormat.PNG, 100, out)
                } else {
                    cropped.compress(Bitmap.CompressFormat.JPEG, 92, out)
                }
                if (!ok) throw IOException("Cannot encode cropped header image.")
            }
            val savedUri = Uri.fromFile(file)
            val prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            if (!prefs.edit().putString(HEADER_IMAGE_KEY, savedUri.toString()).commit()) {
                file.delete()
                throw IOException("Cannot save the header image setting.")
            }
            deleteOldHeaderImages(keep = file)
            savedUri.toString()
        } catch (e: Exception) {
            file.delete()
            throw e
        } finally {
            cropped.recycle()
        }
    }
}
