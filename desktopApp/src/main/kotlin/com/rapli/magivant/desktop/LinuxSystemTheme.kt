package com.rapli.magivant.desktop

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt

data class SystemAccentInfo(
    val color: Color?,
    val sourceLabel: String
)

data class LinuxSystemAppearance(
    val accent: SystemAccentInfo = SystemAccentInfo(null, "Default"),
    val prefersDark: Boolean? = null
)

object LinuxSystemThemeDetector {
    private const val COMMAND_TIMEOUT_MS = 800L

    private val portalTupleRegex = Regex(
        """\(\s*([0-9]*\.?[0-9]+)\s*,\s*([0-9]*\.?[0-9]+)\s*,\s*([0-9]*\.?[0-9]+)\s*\)"""
    )
    private val portalUintRegex = Regex("""uint32\s+(\d+)""")
    private val gtkMediaLightRegex = Regex(
        """@media\s*\(\s*prefers-color-scheme\s*:\s*light\s*\)\s*\{([^}]*)}""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )
    private val gtkDefineAccentRegex = Regex(
        """@define-color\s+(accent_bg_color|accent_color)\s+([^;]+);""",
        RegexOption.IGNORE_CASE
    )
    private val hex6Regex = Regex("""#([0-9a-fA-F]{6})\b""")
    private val hex3Regex = Regex("""#([0-9a-fA-F]{3})\b""")
    private val rgbFuncRegex = Regex(
        """rgba?\(\s*(\d{1,3})\s*,\s*(\d{1,3})\s*,\s*(\d{1,3})(?:\s*,\s*[0-9.]+)?\s*\)""",
        RegexOption.IGNORE_CASE
    )
    private val rgbCsvRegex = Regex("""^\s*(\d{1,3})\s*,\s*(\d{1,3})\s*,\s*(\d{1,3})\s*$""")
    private val pywalColorRegex = Regex(""""(color4|color1)"\s*:\s*"(#[0-9a-fA-F]{6})"""")

    private val gnomeAccentPalette = mapOf(
        "blue" to Color(0xFF3584E4),
        "teal" to Color(0xFF2190A4),
        "green" to Color(0xFF3A944A),
        "yellow" to Color(0xFFC88800),
        "orange" to Color(0xFFED5B00),
        "red" to Color(0xFFE62D42),
        "pink" to Color(0xFFD56199),
        "purple" to Color(0xFF9141AC),
        "slate" to Color(0xFF6F8396)
    )

    fun detect(
        configHome: File = defaultConfigHome(),
        cacheHome: File = defaultCacheHome(),
        desktopEnv: String? = System.getenv("XDG_CURRENT_DESKTOP")
    ): LinuxSystemAppearance {
        val prefersDark = readPortalColorScheme()
            ?: readFallbackPrefersDark(configHome, desktopEnv)

        val accent = detectAccent(configHome, cacheHome, desktopEnv)
        return LinuxSystemAppearance(accent = accent, prefersDark = prefersDark)
    }

    internal fun readFallbackPrefersDark(configHome: File, desktopEnv: String?): Boolean? {
        readFileSafely(File(configHome, "gtk-4.0/settings.ini"))
            ?.let(::parseGtkSettingsPrefersDark)
            ?.let { return it }

        readFileSafely(File(configHome, "gtk-3.0/settings.ini"))
            ?.let(::parseGtkSettingsPrefersDark)
            ?.let { return it }

        readFileSafely(File(configHome, "kdeglobals"))
            ?.let(::parseKdeGlobalsPrefersDark)
            ?.let { return it }

        readGnomeColorScheme(desktopEnv)?.let { return it }
        return null
    }

    private fun detectAccent(
        configHome: File,
        cacheHome: File,
        desktopEnv: String?
    ): SystemAccentInfo {
        runCommand(
            listOf(
                "gdbus", "call", "--session",
                "--dest", "org.freedesktop.portal.Desktop",
                "--object-path", "/org/freedesktop/portal/desktop",
                "--method", "org.freedesktop.portal.Settings.Read",
                "org.freedesktop.appearance", "accent-color"
            )
        )?.let(::parsePortalAccentColor)?.let { color ->
            return SystemAccentInfo(color, "XDG Portal")
        }

        readFileSafely(File(configHome, "gtk-4.0/gtk.css"))
            ?.let(::parseGtkCssAccent)
            ?.let { color -> return SystemAccentInfo(color, "GTK 4") }

        readFileSafely(File(configHome, "gtk-3.0/gtk.css"))
            ?.let(::parseGtkCssAccent)
            ?.let { color -> return SystemAccentInfo(color, "GTK 3") }

        readFileSafely(File(configHome, "kdeglobals"))
            ?.let(::parseKdeGlobalsAccent)
            ?.let { color -> return SystemAccentInfo(color, "KDE") }

        readFileSafely(File(cacheHome, "wal/colors.json"))
            ?.let(::parsePywalColorsJson)
            ?.let { color -> return SystemAccentInfo(color, "Pywal") }

        val lowerDe = desktopEnv?.lowercase().orEmpty()
        val isGnomeFamily = listOf("gnome", "ubuntu", "budgie", "cinnamon", "pantheon").any { it in lowerDe }
        if (isGnomeFamily) {
            runCommand(listOf("gsettings", "get", "org.gnome.desktop.interface", "accent-color"))
                ?.let(::parseGnomeAccentName)
                ?.let { color -> return SystemAccentInfo(color, "GNOME") }
        }

        return SystemAccentInfo(null, "Default")
    }

    internal fun defaultConfigHome(): File {
        val xdg = System.getenv("XDG_CONFIG_HOME")?.takeIf(String::isNotBlank)
        return if (xdg != null) File(xdg) else File(System.getProperty("user.home"), ".config")
    }

    internal fun defaultCacheHome(): File {
        val xdg = System.getenv("XDG_CACHE_HOME")?.takeIf(String::isNotBlank)
        return if (xdg != null) File(xdg) else File(System.getProperty("user.home"), ".cache")
    }

    internal fun readPortalColorScheme(): Boolean? = runCommand(
        listOf(
            "gdbus", "call", "--session",
            "--dest", "org.freedesktop.portal.Desktop",
            "--object-path", "/org/freedesktop/portal/desktop",
            "--method", "org.freedesktop.portal.Settings.Read",
            "org.freedesktop.appearance", "color-scheme"
        )
    )?.let(::parsePortalColorScheme)

    internal fun readPortalAccentColor(): Color? = runCommand(
        listOf(
            "gdbus", "call", "--session",
            "--dest", "org.freedesktop.portal.Desktop",
            "--object-path", "/org/freedesktop/portal/desktop",
            "--method", "org.freedesktop.portal.Settings.Read",
            "org.freedesktop.appearance", "accent-color"
        )
    )?.let(::parsePortalAccentColor)

    internal fun readGnomeColorScheme(desktopEnv: String?): Boolean? {
        val lowerDe = desktopEnv?.lowercase().orEmpty()
        val isGnomeFamily = listOf("gnome", "ubuntu", "budgie", "cinnamon", "mate", "pantheon").any { it in lowerDe }
        if (!isGnomeFamily) return null
        return runCommand(listOf("gsettings", "get", "org.gnome.desktop.interface", "color-scheme"))
            ?.let(::parseGnomeColorScheme)
    }

    internal fun readGnomeAccent(desktopEnv: String?): Color? {
        val lowerDe = desktopEnv?.lowercase().orEmpty()
        val isGnomeFamily = listOf("gnome", "ubuntu", "budgie", "cinnamon", "pantheon").any { it in lowerDe }
        if (!isGnomeFamily) return null
        return runCommand(listOf("gsettings", "get", "org.gnome.desktop.interface", "accent-color"))
            ?.let(::parseGnomeAccentName)
    }

    internal fun readFileSafely(file: File): String? = runCatching {
        if (file.isFile && file.length() in 1..(256 * 1024)) file.readText() else null
    }.getOrNull()

    fun parsePortalAccentColor(output: String): Color? {
        val match = portalTupleRegex.find(output) ?: return null
        val r = match.groupValues[1].toFloatOrNull() ?: return null
        val g = match.groupValues[2].toFloatOrNull() ?: return null
        val b = match.groupValues[3].toFloatOrNull() ?: return null
        if (r !in 0f..1f || g !in 0f..1f || b !in 0f..1f) return null
        return Color(
            red = (r * 255f).roundToInt().coerceIn(0, 255),
            green = (g * 255f).roundToInt().coerceIn(0, 255),
            blue = (b * 255f).roundToInt().coerceIn(0, 255)
        )
    }

    fun parsePortalColorScheme(output: String): Boolean? {
        val match = portalUintRegex.find(output) ?: return null
        return when (match.groupValues[1].toIntOrNull()) {
            1 -> true
            2 -> false
            else -> null
        }
    }

    fun parseGtkSettingsPrefersDark(ini: String): Boolean? {
        var preferDark: Boolean? = null
        var themeName: String? = null
        for (rawLine in ini.lineSequence()) {
            val line = rawLine.trim()
            if (line.isEmpty() || line.startsWith("#") || line.startsWith(";") || line.startsWith("[")) continue
            val eq = line.indexOf('=')
            if (eq <= 0) continue
            val key = line.substring(0, eq).trim().lowercase()
            val value = line.substring(eq + 1).trim()
            when (key) {
                "gtk-application-prefer-dark-theme" -> {
                    preferDark = when (value.lowercase()) {
                        "1", "true", "yes" -> true
                        "0", "false", "no" -> false
                        else -> null
                    }
                }
                "gtk-theme-name" -> themeName = value
            }
        }
        if (preferDark == true) return true
        if (themeName?.contains("dark", ignoreCase = true) == true) return true
        return preferDark
    }

    fun parseKdeGlobalsPrefersDark(content: String): Boolean? {
        var section = ""
        for (rawLine in content.lineSequence()) {
            val line = rawLine.trim()
            if (line.isEmpty() || line.startsWith("#") || line.startsWith(";")) continue
            if (line.startsWith("[") && line.endsWith("]")) {
                section = line.substring(1, line.length - 1).trim()
                continue
            }
            val eq = line.indexOf('=')
            if (eq <= 0) continue
            val key = line.substring(0, eq).trim()
            val value = line.substring(eq + 1).trim()
            if (section.equals("Colors:Window", ignoreCase = true) && key.equals("BackgroundNormal", ignoreCase = true)) {
                val color = parseKdeColor(value) ?: return null
                val luminance = 0.2126f * (color.red * 255f) +
                    0.7152f * (color.green * 255f) +
                    0.0722f * (color.blue * 255f)
                return when {
                    luminance < 115f -> true
                    luminance > 140f -> false
                    else -> null
                }
            }
        }
        return null
    }

    fun parseGnomeColorScheme(output: String): Boolean? {
        val cleaned = output.trim().trim('\'', '"').lowercase()
        return when (cleaned) {
            "prefer-dark" -> true
            "prefer-light" -> false
            else -> null
        }
    }

    fun parseGtkCssAccent(css: String): Color? {
        // Prefer the light media block when present (e.g. Matugen) because it holds the saturated mid-tone seed.
        val lightBlock = gtkMediaLightRegex.find(css)?.groupValues?.get(1)
        if (lightBlock != null) {
            findGtkAccentInBlock(lightBlock)?.let { return it }
        }
        return findGtkAccentInBlock(css)
    }

    private fun findGtkAccentInBlock(block: String): Color? {
        val matches = gtkDefineAccentRegex.findAll(block).toList()
        val preferred = matches.firstOrNull { it.groupValues[1].equals("accent_bg_color", ignoreCase = true) }
            ?: matches.firstOrNull()
            ?: return null
        return parseCssColor(preferred.groupValues[2].trim())
    }

    fun parseKdeGlobalsAccent(content: String): Color? {
        var section = ""
        var accentColor: Color? = null
        var lastCustomAccent: Color? = null
        var selectionBg: Color? = null

        for (rawLine in content.lineSequence()) {
            val line = rawLine.trim()
            if (line.isEmpty() || line.startsWith("#") || line.startsWith(";")) continue
            if (line.startsWith("[") && line.endsWith("]")) {
                section = line.substring(1, line.length - 1).trim()
                continue
            }
            val eq = line.indexOf('=')
            if (eq <= 0) continue
            val key = line.substring(0, eq).trim()
            val value = line.substring(eq + 1).trim()
            when {
                section.equals("General", ignoreCase = true) && key.equals("AccentColor", ignoreCase = true) -> {
                    accentColor = parseKdeColor(value)
                }
                section.equals("General", ignoreCase = true) && key.equals("LastUsedCustomAccentColor", ignoreCase = true) -> {
                    lastCustomAccent = parseKdeColor(value)
                }
                section.equals("Colors:Selection", ignoreCase = true) && key.equals("BackgroundNormal", ignoreCase = true) -> {
                    selectionBg = parseKdeColor(value)
                }
            }
        }
        return accentColor ?: lastCustomAccent ?: selectionBg
    }

    fun parseGnomeAccentName(output: String): Color? {
        val cleaned = output.trim().trim('\'', '"').lowercase()
        return gnomeAccentPalette[cleaned]
    }

    fun parsePywalColorsJson(json: String): Color? {
        val matches = pywalColorRegex.findAll(json).associate {
            it.groupValues[1] to it.groupValues[2]
        }
        val hex = matches["color4"] ?: matches["color1"] ?: return null
        return parseHexColor(hex)
    }

    private fun parseKdeColor(raw: String): Color? {
        if (raw.startsWith("#")) return parseHexColor(raw)
        val csv = rgbCsvRegex.matchEntire(raw) ?: return null
        val r = csv.groupValues[1].toIntOrNull() ?: return null
        val g = csv.groupValues[2].toIntOrNull() ?: return null
        val b = csv.groupValues[3].toIntOrNull() ?: return null
        if (r !in 0..255 || g !in 0..255 || b !in 0..255) return null
        return Color(r, g, b)
    }

    private fun parseCssColor(raw: String): Color? {
        parseHexColor(raw)?.let { return it }
        val rgb = rgbFuncRegex.find(raw) ?: return null
        val r = rgb.groupValues[1].toIntOrNull() ?: return null
        val g = rgb.groupValues[2].toIntOrNull() ?: return null
        val b = rgb.groupValues[3].toIntOrNull() ?: return null
        if (r !in 0..255 || g !in 0..255 || b !in 0..255) return null
        return Color(r, g, b)
    }

    private fun parseHexColor(raw: String): Color? {
        hex6Regex.find(raw)?.let { match ->
            val value = match.groupValues[1].toIntOrNull(16) ?: return null
            return Color(0xFF000000.toInt() or value)
        }
        hex3Regex.find(raw)?.let { match ->
            val s = match.groupValues[1]
            val r = "${s[0]}${s[0]}".toIntOrNull(16) ?: return null
            val g = "${s[1]}${s[1]}".toIntOrNull(16) ?: return null
            val b = "${s[2]}${s[2]}".toIntOrNull(16) ?: return null
            return Color(r, g, b)
        }
        return null
    }

    private fun runCommand(command: List<String>): String? = runCatching {
        val process = ProcessBuilder(command)
            .redirectErrorStream(false)
            .start()
        val finished = process.waitFor(COMMAND_TIMEOUT_MS, TimeUnit.MILLISECONDS)
        if (!finished) {
            process.destroyForcibly()
            return null
        }
        if (process.exitValue() != 0) return null
        process.inputStream.bufferedReader().use { it.readText().trim() }
    }.getOrNull()
}

internal class LinuxSystemThemePoller(
    private val configHome: File = LinuxSystemThemeDetector.defaultConfigHome(),
    private val cacheHome: File = LinuxSystemThemeDetector.defaultCacheHome(),
    private val desktopEnv: String? = System.getenv("XDG_CURRENT_DESKTOP"),
    private val colorSchemeIntervalMs: Long = 5000L,
    private val portalAccentRetryMs: Long = 60_000L
) {
    private data class FileStamp(val exists: Boolean, val lastModified: Long, val length: Long)

    private val gtk4File = File(configHome, "gtk-4.0/gtk.css")
    private val gtk3File = File(configHome, "gtk-3.0/gtk.css")
    private val gtk4SettingsFile = File(configHome, "gtk-4.0/settings.ini")
    private val gtk3SettingsFile = File(configHome, "gtk-3.0/settings.ini")
    private val kdeFile = File(configHome, "kdeglobals")
    private val pywalFile = File(cacheHome, "wal/colors.json")

    private var lastStamps: List<FileStamp>? = null
    private var cachedFileAccent: SystemAccentInfo = SystemAccentInfo(null, "Default")
    private var cachedFallbackPrefersDark: Boolean? = null
    private var lastColorSchemeCheckMs: Long = -1L
    private var cachedPrefersDark: Boolean? = null
    private var lastPortalAccentCheckMs: Long = -1L
    private var portalAccentSupported: Boolean = true
    private var cachedPortalAccent: Color? = null

    fun poll(nowMs: Long = System.currentTimeMillis()): LinuxSystemAppearance {
        if (lastColorSchemeCheckMs < 0L || nowMs - lastColorSchemeCheckMs >= colorSchemeIntervalMs) {
            cachedPrefersDark = LinuxSystemThemeDetector.readPortalColorScheme()
            lastColorSchemeCheckMs = nowMs
        }

        val currentStamps = listOf(
            stamp(gtk4File),
            stamp(gtk3File),
            stamp(gtk4SettingsFile),
            stamp(gtk3SettingsFile),
            stamp(kdeFile),
            stamp(pywalFile)
        )
        if (currentStamps != lastStamps) {
            lastStamps = currentStamps
            cachedFileAccent = resolveFileOrGnomeAccent()
            cachedFallbackPrefersDark = LinuxSystemThemeDetector.readFallbackPrefersDark(configHome, desktopEnv)
        }

        val effectivePrefersDark = cachedPrefersDark ?: cachedFallbackPrefersDark

        val shouldCheckPortalAccent = lastPortalAccentCheckMs < 0L ||
            (portalAccentSupported && nowMs - lastPortalAccentCheckMs >= colorSchemeIntervalMs) ||
            (!portalAccentSupported && nowMs - lastPortalAccentCheckMs >= portalAccentRetryMs)

        if (shouldCheckPortalAccent) {
            val portalColor = LinuxSystemThemeDetector.readPortalAccentColor()
            cachedPortalAccent = portalColor
            portalAccentSupported = portalColor != null
            lastPortalAccentCheckMs = nowMs
        }

        cachedPortalAccent?.let { color ->
            return LinuxSystemAppearance(
                accent = SystemAccentInfo(color, "XDG Portal"),
                prefersDark = effectivePrefersDark
            )
        }

        return LinuxSystemAppearance(
            accent = cachedFileAccent,
            prefersDark = effectivePrefersDark
        )
    }

    private fun resolveFileOrGnomeAccent(): SystemAccentInfo {
        LinuxSystemThemeDetector.readFileSafely(gtk4File)
            ?.let(LinuxSystemThemeDetector::parseGtkCssAccent)
            ?.let { color -> return SystemAccentInfo(color, "GTK 4") }

        LinuxSystemThemeDetector.readFileSafely(gtk3File)
            ?.let(LinuxSystemThemeDetector::parseGtkCssAccent)
            ?.let { color -> return SystemAccentInfo(color, "GTK 3") }

        LinuxSystemThemeDetector.readFileSafely(kdeFile)
            ?.let(LinuxSystemThemeDetector::parseKdeGlobalsAccent)
            ?.let { color -> return SystemAccentInfo(color, "KDE") }

        LinuxSystemThemeDetector.readFileSafely(pywalFile)
            ?.let(LinuxSystemThemeDetector::parsePywalColorsJson)
            ?.let { color -> return SystemAccentInfo(color, "Pywal") }

        LinuxSystemThemeDetector.readGnomeAccent(desktopEnv)
            ?.let { color -> return SystemAccentInfo(color, "GNOME") }

        return SystemAccentInfo(null, "Default")
    }

    private fun stamp(file: File): FileStamp = if (file.isFile) {
        FileStamp(exists = true, lastModified = file.lastModified(), length = file.length())
    } else {
        FileStamp(exists = false, lastModified = 0L, length = 0L)
    }
}

@Composable
fun rememberLinuxSystemAppearance(pollIntervalMs: Long = 2500L): LinuxSystemAppearance {
    val poller = remember { LinuxSystemThemePoller() }
    var appearance by remember { mutableStateOf(LinuxSystemAppearance()) }
    LaunchedEffect(pollIntervalMs, poller) {
        while (isActive) {
            val detected = withContext(Dispatchers.IO) {
                poller.poll()
            }
            if (detected != appearance) {
                appearance = detected
            }
            delay(pollIntervalMs)
        }
    }
    return appearance
}
