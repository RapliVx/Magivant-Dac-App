package com.rapli.magivant.desktop

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import com.rapli.magivant.i18n.AppLanguage
import com.rapli.magivant.image.CropAspectPreset
import org.w3c.dom.Element
import java.io.File
import java.io.InputStream
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import javax.xml.XMLConstants
import javax.xml.parsers.DocumentBuilderFactory

class DesktopStringBundle(
    private val primary: Map<String, String>,
    private val fallback: Map<String, String>
) {
    fun get(key: String): String = primary[key] ?: fallback[key] ?: key

    fun format(key: String, vararg args: Any): String {
        val pattern = get(key)
        return runCatching { String.format(Locale.ROOT, pattern, *args) }.getOrElse { pattern }
    }

    fun tabLabel(index: Int): String = when (index) {
        0 -> get("tab_dac")
        1 -> get("tab_presets")
        2 -> get("tab_settings")
        else -> get("tab_about")
    }

    fun ledModeNames(): List<String> = listOf(
        get("led_mode_on"),
        get("led_mode_off_volatile"),
        get("led_mode_off_persistent")
    )

    fun digitalFilterNames(): List<String> = listOf(
        get("filter_fast_low_latency"),
        get("filter_fast_phase_comp"),
        get("filter_slow_low_latency"),
        get("filter_slow_phase_comp"),
        get("filter_nos")
    )

    fun colorModeLabel(mode: ColorMode): String = when (mode) {
        ColorMode.SYSTEM -> get("mode_system")
        ColorMode.LIGHT -> get("mode_light")
        ColorMode.DARK -> get("mode_dark")
        ColorMode.DARKAMOLED -> get("mode_amoled")
    }

    fun keyColorLabel(name: String): String = when (name) {
        "Blue" -> get("color_blue")
        "Red" -> get("color_red")
        "Green" -> get("color_green")
        "Purple" -> get("color_purple")
        "Orange" -> get("color_orange")
        "Teal" -> get("color_teal")
        "Pink" -> get("color_pink")
        "Sakura" -> get("color_sakura")
        "Indigo" -> get("color_indigo")
        "Cyan" -> get("color_cyan")
        "Amber" -> get("color_amber")
        "Deep Purple" -> get("color_deep_purple")
        "Brown" -> get("color_brown")
        "Yellow" -> get("color_yellow")
        "Blue Grey" -> get("color_blue_grey")
        else -> name
    }

    fun cropAspectLabel(preset: CropAspectPreset): String = when (preset) {
        CropAspectPreset.FREE -> get("crop_aspect_free")
        CropAspectPreset.ORIGINAL -> get("crop_aspect_original")
        else -> preset.label
    }

    fun languageDisplayLabel(
        option: AppLanguage,
        systemLocales: List<Locale> = resolveDesktopDisplayLocales()
    ): String = when (option) {
        AppLanguage.SYSTEM -> {
            val resolved = AppLanguage.resolve(AppLanguage.SYSTEM, systemLocales)
            "${get("language_system")} (${resolved.nativeName})"
        }
        AppLanguage.ENGLISH -> get("language_english")
        AppLanguage.INDONESIAN -> get("language_indonesian")
        AppLanguage.JAPANESE -> get("language_japanese")
        AppLanguage.CHINESE_SIMPLIFIED -> get("language_chinese_simplified")
        AppLanguage.KOREAN -> get("language_korean")
        AppLanguage.SPANISH -> get("language_spanish")
        AppLanguage.FRENCH -> get("language_french")
        AppLanguage.GERMAN -> get("language_german")
        AppLanguage.PORTUGUESE -> get("language_portuguese")
        AppLanguage.RUSSIAN -> get("language_russian")
    }

    fun languageDisplayLabel(
        option: AppLanguage,
        systemLocale: Locale
    ): String = languageDisplayLabel(option, listOf(systemLocale))
}

internal fun parseLinuxLocaleTag(raw: String): Locale? {
    val cleaned = raw.trim()
        .trim('"', '\'')
        .substringBefore('.')
        .substringBefore('@')
        .replace('_', '-')
    if (cleaned.isEmpty() || cleaned.equals("C", ignoreCase = true) || cleaned.equals("POSIX", ignoreCase = true)) {
        return null
    }
    val locale = Locale.forLanguageTag(cleaned)
    return locale.takeIf { it.language.isNotBlank() }
}

internal fun parsePlasmaLocaleRc(content: String): List<Locale> {
    var section = ""
    val translations = mutableListOf<Locale>()
    var formatsLang: Locale? = null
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
            section.equals("Translations", ignoreCase = true) && key.equals("LANGUAGE", ignoreCase = true) -> {
                value.split(':').mapNotNullTo(translations, ::parseLinuxLocaleTag)
            }
            section.equals("Formats", ignoreCase = true) && key.equals("LANG", ignoreCase = true) -> {
                formatsLang = parseLinuxLocaleTag(value)
            }
        }
    }
    return buildList {
        addAll(translations)
        formatsLang?.let(::add)
    }
}

internal fun parseLocaleConf(content: String): List<Locale> {
    var lcAll: String? = null
    var lcMessages: String? = null
    var language: String? = null
    var lang: String? = null
    for (rawLine in content.lineSequence()) {
        val line = rawLine.trim()
        if (line.isEmpty() || line.startsWith("#")) continue
        val eq = line.indexOf('=')
        if (eq <= 0) continue
        val key = line.substring(0, eq).trim()
        val value = line.substring(eq + 1).trim().trim('"', '\'')
        when (key) {
            "LC_ALL" -> lcAll = value
            "LC_MESSAGES" -> lcMessages = value
            "LANGUAGE" -> language = value
            "LANG" -> lang = value
        }
    }
    return buildList {
        lcAll?.let(::parseLinuxLocaleTag)?.let(::add)
        lcMessages?.let(::parseLinuxLocaleTag)?.let(::add)
        language?.split(':')?.mapNotNullTo(this, ::parseLinuxLocaleTag)
        lang?.let(::parseLinuxLocaleTag)?.let(::add)
    }
}

internal fun resolveLinuxDisplayLocales(
    env: Map<String, String> = System.getenv(),
    configHome: File = LinuxSystemThemeDetector.defaultConfigHome(),
    systemLocaleConf: File = File("/etc/locale.conf"),
    fallback: Locale = Locale.getDefault(Locale.Category.DISPLAY)
): List<Locale> {
    val ordered = LinkedHashMap<String, Locale>()
    fun addUnique(locale: Locale?) {
        if (locale == null) return
        val tag = locale.toLanguageTag()
        if (tag.isNotBlank() && tag != "und") {
            ordered.putIfAbsent(tag.lowercase(Locale.ROOT), locale)
        }
    }

    env["LC_ALL"]?.let(::parseLinuxLocaleTag)?.let(::addUnique)
    env["LC_MESSAGES"]?.let(::parseLinuxLocaleTag)?.let(::addUnique)
    env["LANGUAGE"]?.split(':')?.forEach { addUnique(parseLinuxLocaleTag(it)) }
    env["LANG"]?.let(::parseLinuxLocaleTag)?.let(::addUnique)

    LinuxSystemThemeDetector.readFileSafely(File(configHome, "plasma-localerc"))
        ?.let(::parsePlasmaLocaleRc)
        ?.forEach(::addUnique)

    LinuxSystemThemeDetector.readFileSafely(File(configHome, "locale.conf"))
        ?.let(::parseLocaleConf)
        ?.forEach(::addUnique)

    LinuxSystemThemeDetector.readFileSafely(systemLocaleConf)
        ?.let(::parseLocaleConf)
        ?.forEach(::addUnique)

    parseLinuxLocaleTag(fallback.toLanguageTag())?.let(::addUnique)

    return ordered.values.toList().ifEmpty { listOf(fallback) }
}

internal fun resolveDesktopDisplayLocales(
    os: DesktopOs = DesktopPlatform.currentOs,
    env: Map<String, String> = System.getenv(),
    fallback: Locale = Locale.getDefault(Locale.Category.DISPLAY)
): List<Locale> = when (os) {
    DesktopOs.LINUX -> resolveLinuxDisplayLocales(env = env, fallback = fallback)
    DesktopOs.WINDOWS, DesktopOs.OTHER -> listOf(fallback)
}

internal fun resolveLinuxDisplayLocale(
    env: Map<String, String> = System.getenv(),
    fallback: Locale = Locale.getDefault(Locale.Category.DISPLAY)
): Locale = resolveLinuxDisplayLocales(env = env, fallback = fallback).firstOrNull() ?: fallback

object DesktopStringLoader {
    private const val DEFAULT_RES_DIR = "values"
    private val cache = ConcurrentHashMap<String, Map<String, String>>()

    fun parseAndroidStringsXml(input: InputStream): Map<String, String> {
        val factory = DocumentBuilderFactory.newInstance().apply {
            runCatching { setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true) }
            runCatching { setFeature("http://apache.org/xml/features/disallow-doctype-decl", true) }
            runCatching { setFeature("http://xml.org/sax/features/external-general-entities", false) }
            runCatching { setFeature("http://xml.org/sax/features/external-parameter-entities", false) }
            isExpandEntityReferences = false
        }
        val doc = factory.newDocumentBuilder().parse(input)
        val nodes = doc.getElementsByTagName("string")
        val map = LinkedHashMap<String, String>(nodes.length)
        for (i in 0 until nodes.length) {
            val element = nodes.item(i) as? Element ?: continue
            val name = element.getAttribute("name")
            if (name.isBlank()) continue
            map[name] = unescapeAndroidXml(element.textContent.orEmpty())
        }
        return map
    }

    private fun loadResource(resDir: String): Map<String, String> =
        cache.computeIfAbsent(resDir) { dir ->
            val path = "i18n/$dir/strings.xml"
            val classLoader = Thread.currentThread().contextClassLoader
                ?: DesktopStringLoader::class.java.classLoader
                ?: ClassLoader.getSystemClassLoader()
            val stream = classLoader.getResourceAsStream(path)
                ?: return@computeIfAbsent emptyMap()
            runCatching { stream.use(::parseAndroidStringsXml) }.getOrDefault(emptyMap())
        }

    fun load(
        language: AppLanguage,
        systemLocales: List<Locale> = resolveDesktopDisplayLocales()
    ): DesktopStringBundle {
        val fallback = loadResource(DEFAULT_RES_DIR)
        val resolved = AppLanguage.resolve(language, systemLocales)
        val primary = if (resolved.androidResDir == DEFAULT_RES_DIR) {
            fallback
        } else {
            loadResource(resolved.androidResDir)
        }
        return DesktopStringBundle(primary = primary, fallback = fallback)
    }

    fun load(
        language: AppLanguage,
        systemLocale: Locale
    ): DesktopStringBundle = load(language, listOf(systemLocale))

    private fun unescapeAndroidXml(raw: String): String {
        val sb = StringBuilder(raw.length)
        var i = 0
        while (i < raw.length) {
            val ch = raw[i]
            if (ch == '\\' && i + 1 < raw.length) {
                when (raw[i + 1]) {
                    'n' -> sb.append('\n')
                    't' -> sb.append('\t')
                    '\'' -> sb.append('\'')
                    '"' -> sb.append('"')
                    '\\' -> sb.append('\\')
                    else -> sb.append(raw[i + 1])
                }
                i += 2
            } else {
                sb.append(ch)
                i++
            }
        }
        return sb.toString()
    }
}

val LocalDesktopStrings = staticCompositionLocalOf {
    DesktopStringLoader.load(AppLanguage.SYSTEM)
}

@Composable
fun desktopString(key: String): String = LocalDesktopStrings.current.get(key)
