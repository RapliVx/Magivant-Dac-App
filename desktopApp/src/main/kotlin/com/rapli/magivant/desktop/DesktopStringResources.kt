package com.rapli.magivant.desktop

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import com.rapli.magivant.i18n.AppLanguage
import org.w3c.dom.Element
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

    fun languageDisplayLabel(
        option: AppLanguage,
        systemLocale: Locale = resolveLinuxDisplayLocale()
    ): String = when (option) {
        AppLanguage.SYSTEM -> {
            val resolved = AppLanguage.resolve(AppLanguage.SYSTEM, systemLocale)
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
}

internal fun resolveLinuxDisplayLocale(
    env: Map<String, String> = System.getenv(),
    fallback: Locale = Locale.getDefault(Locale.Category.DISPLAY)
): Locale {
    val candidates = buildList {
        env["LC_ALL"]?.takeIf(String::isNotBlank)?.let(::add)
        env["LC_MESSAGES"]?.takeIf(String::isNotBlank)?.let(::add)
        env["LANGUAGE"]?.split(':')?.firstOrNull { entry ->
            val trimmed = entry.trim()
            trimmed.isNotEmpty() && !trimmed.equals("C", ignoreCase = true) && !trimmed.equals("POSIX", ignoreCase = true)
        }?.let(::add)
        env["LANG"]?.takeIf(String::isNotBlank)?.let(::add)
    }
    for (raw in candidates) {
        val cleaned = raw.trim()
            .substringBefore('.')
            .substringBefore('@')
            .replace('_', '-')
        if (cleaned.isEmpty() || cleaned.equals("C", ignoreCase = true) || cleaned.equals("POSIX", ignoreCase = true)) {
            continue
        }
        val locale = Locale.forLanguageTag(cleaned)
        if (locale.language.isNotBlank()) return locale
    }
    return fallback
}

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
        systemLocale: Locale = resolveLinuxDisplayLocale()
    ): DesktopStringBundle {
        val fallback = loadResource(DEFAULT_RES_DIR)
        val resolved = AppLanguage.resolve(language, systemLocale)
        val primary = if (resolved.androidResDir == DEFAULT_RES_DIR) {
            fallback
        } else {
            loadResource(resolved.androidResDir)
        }
        return DesktopStringBundle(primary = primary, fallback = fallback)
    }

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
    DesktopStringLoader.load(AppLanguage.ENGLISH)
}

@Composable
fun desktopString(key: String): String = LocalDesktopStrings.current.get(key)
