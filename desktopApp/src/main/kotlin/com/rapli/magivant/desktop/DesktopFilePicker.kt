package com.rapli.magivant.desktop

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.awt.FileDialog as AwtFileDialog
import java.awt.Frame
import java.io.File
import java.io.FilenameFilter
import java.io.IOException
import java.util.concurrent.atomic.AtomicBoolean
import javax.swing.JFileChooser
import javax.swing.SwingUtilities
import javax.swing.filechooser.FileNameExtensionFilter

internal enum class LinuxDialogBackend {
    KDIALOG,
    ZENITY,
    YAD,
    QARMA
}

internal sealed interface NativePickResult {
    data class Selected(val file: File) : NativePickResult
    data object Cancelled : NativePickResult
    data object Unavailable : NativePickResult
}

internal data class FileFilterSpec(
    val label: String,
    val extensions: List<String>
)

internal fun preferredLinuxBackends(desktopEnv: String?): List<LinuxDialogBackend> {
    val lower = desktopEnv?.lowercase().orEmpty()
    return if ("kde" in lower || "plasma" in lower) {
        listOf(LinuxDialogBackend.KDIALOG, LinuxDialogBackend.ZENITY, LinuxDialogBackend.YAD, LinuxDialogBackend.QARMA)
    } else {
        listOf(LinuxDialogBackend.ZENITY, LinuxDialogBackend.KDIALOG, LinuxDialogBackend.YAD, LinuxDialogBackend.QARMA)
    }
}

private fun expandCaseGlobs(extensions: List<String>): List<String> = buildList {
    for (ext in extensions) {
        val clean = ext.trim().removePrefix("*.").removePrefix(".")
        if (clean.isEmpty()) continue
        val lower = clean.lowercase()
        val upper = clean.uppercase()
        add("*.$lower")
        if (upper != lower) add("*.$upper")
    }
}

internal fun buildZenityArgs(
    title: String,
    save: Boolean,
    startPath: String,
    filters: List<FileFilterSpec>
): List<String> = buildList {
    add("zenity")
    add("--file-selection")
    add("--title=$title")
    if (save) add("--save")
    if (startPath.isNotBlank()) add("--filename=$startPath")
    for (filter in filters) {
        val globs = expandCaseGlobs(filter.extensions).joinToString(" ")
        if (globs.isNotEmpty()) {
            add("--file-filter=${filter.label} | $globs")
        }
    }
    add("--file-filter=All files | *")
}

internal fun buildKdialogArgs(
    title: String,
    save: Boolean,
    startPath: String,
    filters: List<FileFilterSpec>
): List<String> = buildList {
    add("kdialog")
    add("--title")
    add(title)
    add(if (save) "--getsavefilename" else "--getopenfilename")
    add(startPath.ifBlank { System.getProperty("user.home") ?: "." })
    val qtFilters = buildList {
        for (filter in filters) {
            val globs = expandCaseGlobs(filter.extensions).joinToString(" ")
            if (globs.isNotEmpty()) add("${filter.label} ($globs)")
        }
        add("All files (*)")
    }.joinToString(";;")
    add(qtFilters)
}

internal fun buildYadArgs(
    title: String,
    save: Boolean,
    startPath: String,
    filters: List<FileFilterSpec>
): List<String> = buildList {
    add("yad")
    add("--file")
    add("--title=$title")
    if (save) {
        add("--save")
        add("--confirm-overwrite")
    }
    if (startPath.isNotBlank()) add("--filename=$startPath")
    for (filter in filters) {
        val globs = expandCaseGlobs(filter.extensions).joinToString(" ")
        if (globs.isNotEmpty()) {
            add("--file-filter=${filter.label} | $globs")
        }
    }
    add("--file-filter=All files | *")
}

internal fun buildQarmaArgs(
    title: String,
    save: Boolean,
    startPath: String,
    filters: List<FileFilterSpec>
): List<String> = buildList {
    add("qarma")
    add("--file-selection")
    add("--title=$title")
    if (save) add("--save")
    if (startPath.isNotBlank()) add("--filename=$startPath")
    for (filter in filters) {
        val globs = expandCaseGlobs(filter.extensions).joinToString(" ")
        if (globs.isNotEmpty()) {
            add("--file-filter=${filter.label} | $globs")
        }
    }
    add("--file-filter=All files | *")
}

object DesktopFilePicker {
    private val isDialogOpen = AtomicBoolean(false)

    @Volatile
    private var lastImageDirectory: File? = null

    @Volatile
    private var lastPresetDirectory: File? = null

    private val bannerFilter = FileFilterSpec(
        label = "Image files",
        extensions = listOf("png", "jpg", "jpeg", "gif", "webp", "bmp", "tif", "tiff", "ico")
    )

    private val jsonFilter = FileFilterSpec(
        label = "JSON presets",
        extensions = listOf("json")
    )

    suspend fun pickBannerImage(title: String = "Select Magivant DAC banner"): File? {
        val startDir = defaultImageDirectory()
        val chosen = pickFile(
            title = title,
            save = false,
            startDirectory = startDir,
            suggestedName = null,
            filters = listOf(bannerFilter)
        )
        chosen?.parentFile?.takeIf(File::isDirectory)?.let { lastImageDirectory = it }
        return chosen
    }

    suspend fun pickPresetToImport(title: String = "Import Magivant preset"): File? {
        val startDir = defaultPresetDirectory()
        val chosen = pickFile(
            title = title,
            save = false,
            startDirectory = startDir,
            suggestedName = null,
            filters = listOf(jsonFilter)
        )
        chosen?.parentFile?.takeIf(File::isDirectory)?.let { lastPresetDirectory = it }
        return chosen
    }

    suspend fun pickPresetToExport(
        title: String = "Export Magivant preset",
        suggestedName: String = "preset.json"
    ): File? {
        val startDir = defaultPresetDirectory()
        val chosen = pickFile(
            title = title,
            save = true,
            startDirectory = startDir,
            suggestedName = suggestedName,
            filters = listOf(jsonFilter)
        )
        chosen?.parentFile?.takeIf(File::isDirectory)?.let { lastPresetDirectory = it }
        return chosen
    }

    private suspend fun pickFile(
        title: String,
        save: Boolean,
        startDirectory: File,
        suggestedName: String?,
        filters: List<FileFilterSpec>
    ): File? {
        if (!isDialogOpen.compareAndSet(false, true)) return null
        return try {
            withContext(Dispatchers.IO) {
                if (DesktopPlatform.isLinux) {
                    val startPath = buildStartPath(startDirectory, suggestedName)
                    val backends = preferredLinuxBackends(System.getenv("XDG_CURRENT_DESKTOP"))
                    for (backend in backends) {
                        val args = when (backend) {
                            LinuxDialogBackend.KDIALOG -> buildKdialogArgs(title, save, startPath, filters)
                            LinuxDialogBackend.ZENITY -> buildZenityArgs(title, save, startPath, filters)
                            LinuxDialogBackend.YAD -> buildYadArgs(title, save, startPath, filters)
                            LinuxDialogBackend.QARMA -> buildQarmaArgs(title, save, startPath, filters)
                        }
                        when (val result = runNativeDialog(args)) {
                            is NativePickResult.Selected -> return@withContext result.file
                            NativePickResult.Cancelled -> return@withContext null
                            NativePickResult.Unavailable -> continue
                        }
                    }
                }
                runCatching {
                    fallbackAwtDialogOrThrow(title, save, startDirectory, suggestedName, filters)
                }.getOrElse {
                    fallbackSwingDialog(title, save, startDirectory, suggestedName, filters)
                }
            }
        } finally {
            isDialogOpen.set(false)
        }
    }

    private fun buildStartPath(directory: File, suggestedName: String?): String {
        val dirPath = directory.absolutePath
        if (!suggestedName.isNullOrBlank()) {
            return File(directory, suggestedName).absolutePath
        }
        return if (dirPath.endsWith(File.separator)) dirPath else "$dirPath${File.separator}"
    }

    private fun runNativeDialog(command: List<String>): NativePickResult {
        return try {
            val process = ProcessBuilder(command)
                .redirectErrorStream(false)
                .start()
            val output = process.inputStream.bufferedReader().use { it.readText() }.trim()
            val exitCode = process.waitFor()
            when (exitCode) {
                0 -> {
                    val path = output.lineSequence().firstOrNull()?.trim().orEmpty()
                    if (path.isNotEmpty()) NativePickResult.Selected(File(path)) else NativePickResult.Cancelled
                }
                1 -> NativePickResult.Cancelled
                else -> NativePickResult.Unavailable
            }
        } catch (_: IOException) {
            NativePickResult.Unavailable
        } catch (_: SecurityException) {
            NativePickResult.Unavailable
        }
    }

    private fun fallbackAwtDialogOrThrow(
        title: String,
        save: Boolean,
        startDirectory: File,
        suggestedName: String?,
        filters: List<FileFilterSpec>
    ): File? {
        val allowedExts = filters.flatMap { it.extensions }.map { it.lowercase() }.toSet()
        val mode = if (save) AwtFileDialog.SAVE else AwtFileDialog.LOAD
        val dialog = AwtFileDialog(null as Frame?, title, mode).apply {
            isMultipleMode = false
            directory = startDirectory.absolutePath
            if (save && !suggestedName.isNullOrBlank()) file = suggestedName
            if (allowedExts.isNotEmpty()) {
                filenameFilter = FilenameFilter { _, name ->
                    val ext = name.substringAfterLast('.', missingDelimiterValue = "").lowercase()
                    ext in allowedExts
                }
            }
        }
        dialog.isVisible = true
        return dialog.file?.let { File(dialog.directory ?: startDirectory.absolutePath, it) }
    }

    private fun fallbackSwingDialog(
        title: String,
        save: Boolean,
        startDirectory: File,
        suggestedName: String?,
        filters: List<FileFilterSpec>
    ): File? = runCatching {
        var selected: File? = null
        SwingUtilities.invokeAndWait {
            val chooser = JFileChooser(startDirectory).apply {
                dialogTitle = title
                isMultiSelectionEnabled = false
                if (save && !suggestedName.isNullOrBlank()) {
                    selectedFile = File(startDirectory, suggestedName)
                }
                for (filter in filters) {
                    val exts = filter.extensions.map { it.trim().removePrefix("*.").removePrefix(".").lowercase() }
                        .filter(String::isNotEmpty)
                        .toTypedArray()
                    if (exts.isNotEmpty()) {
                        addChoosableFileFilter(FileNameExtensionFilter(filter.label, *exts))
                    }
                }
            }
            val result = if (save) chooser.showSaveDialog(null) else chooser.showOpenDialog(null)
            if (result == JFileChooser.APPROVE_OPTION) {
                selected = chooser.selectedFile
            }
        }
        selected
    }.getOrNull()

    private fun defaultImageDirectory(): File {
        lastImageDirectory?.takeIf(File::isDirectory)?.let { return it }
        val home = File(System.getProperty("user.home") ?: ".")
        val pictures = File(home, "Pictures")
        return if (pictures.isDirectory) pictures else home
    }

    private fun defaultPresetDirectory(): File {
        lastPresetDirectory?.takeIf(File::isDirectory)?.let { return it }
        return File(System.getProperty("user.home") ?: ".")
    }
}
