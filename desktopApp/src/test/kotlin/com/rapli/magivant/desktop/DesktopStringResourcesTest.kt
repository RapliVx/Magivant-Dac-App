package com.rapli.magivant.desktop

import com.rapli.magivant.i18n.AppLanguage
import com.rapli.magivant.image.CropAspectPreset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element
import java.io.File
import java.util.Locale
import javax.xml.parsers.DocumentBuilderFactory

class DesktopStringResourcesTest {
    @Test
    fun loadsEnglishStringsXmlWithConfirmedLedLabels() {
        val bundle = DesktopStringLoader.load(AppLanguage.ENGLISH)
        assertEquals("Settings", bundle.get("tab_settings"))
        assertEquals("About", bundle.get("tab_about"))
        assertEquals(
            listOf("On", "Off (No Save)", "Off (Save)"),
            bundle.ledModeNames()
        )
    }

    @Test
    fun loadsAllTenLanguagesWithFallbackForNonTranslatableKeys() {
        val nonSystemLanguages = AppLanguage.entries.filter { it != AppLanguage.SYSTEM }
        assertEquals(10, nonSystemLanguages.size)

        nonSystemLanguages.forEach { lang ->
            val bundle = DesktopStringLoader.load(lang)
            assertEquals("DAC", bundle.get("tab_dac"))
            assertEquals("AMOLED", bundle.get("mode_amoled"))
            assertEquals("Magivant-DAC", bundle.get("app_name"))
            assertEquals("Cirrus Logic CS43198", bundle.get("hardware_dac_chip"))
            assertEquals("Comtrue USB Audio Bridge", bundle.get("hardware_usb_bridge"))
            assertEquals("LED", bundle.get("info_led"))

            val ledModes = bundle.ledModeNames()
            assertEquals(3, ledModes.size)
            assertTrue("Empty LED label for $lang", ledModes.all(String::isNotBlank))

            val filters = bundle.digitalFilterNames()
            assertEquals(5, filters.size)
            assertTrue("Empty filter label for $lang", filters.all(String::isNotBlank))

            val settings = bundle.get("tab_settings")
            assertTrue("Missing tab_settings for $lang", settings.isNotBlank() && settings != "tab_settings")

            val about = bundle.get("tab_about")
            assertTrue("Missing tab_about for $lang", about.isNotBlank() && about != "tab_about")

            val displayLabel = bundle.languageDisplayLabel(lang)
            assertTrue("Invalid display label for $lang: $displayLabel", displayLabel.isNotBlank() && !displayLabel.startsWith("language_"))
        }
    }

    @Test
    fun allLocaleXmlFilesHaveCompleteTranslatableKeysAndNoNonTranslatableDuplicates() {
        val classLoader = Thread.currentThread().contextClassLoader
            ?: DesktopStringResourcesTest::class.java.classLoader
        val defaultStream = requireNotNull(classLoader.getResourceAsStream("i18n/values/strings.xml"))
        val (translatableKeys, nonTranslatableKeys) = defaultStream.use { stream ->
            val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(stream)
            val nodes = doc.getElementsByTagName("string")
            val translatable = LinkedHashSet<String>()
            val nonTranslatable = LinkedHashSet<String>()
            for (i in 0 until nodes.length) {
                val element = nodes.item(i) as? Element ?: continue
                val name = element.getAttribute("name")
                if (name.isBlank()) continue
                if (element.getAttribute("translatable") == "false") {
                    nonTranslatable.add(name)
                } else {
                    translatable.add(name)
                }
            }
            translatable to nonTranslatable
        }

        val localizedLanguages = AppLanguage.entries.filter {
            it != AppLanguage.SYSTEM && it != AppLanguage.ENGLISH
        }
        assertEquals(9, localizedLanguages.size)

        localizedLanguages.forEach { lang ->
            val stream = requireNotNull(classLoader.getResourceAsStream("i18n/${lang.androidResDir}/strings.xml")) {
                "Missing i18n/${lang.androidResDir}/strings.xml"
            }
            val map = stream.use(DesktopStringLoader::parseAndroidStringsXml)
            val missing = translatableKeys.filter { key -> map[key].isNullOrBlank() }
            val duplicatedNonTranslatable = nonTranslatableKeys.filter { key -> map.containsKey(key) }
            val extras = map.keys.filter { key -> key !in translatableKeys && key !in nonTranslatableKeys }

            assertTrue("Missing translatable keys in ${lang.androidResDir}: $missing", missing.isEmpty())
            assertTrue(
                "Duplicated translatable=false keys in ${lang.androidResDir}: $duplicatedNonTranslatable",
                duplicatedNonTranslatable.isEmpty()
            )
            assertTrue("Extra unknown keys in ${lang.androidResDir}: $extras", extras.isEmpty())
        }
    }

    @Test
    fun formatAndHelperLabelsWorkAcrossLocales() {
        val id = DesktopStringLoader.load(AppLanguage.INDONESIAN)
        assertEquals("Preset (3)", id.format("presets_count_button", 3))
        assertEquals("Volume (25 / 60)", id.format("volume_title_format", 25, 60))
        assertEquals("3 tersimpan di penyimpanan JSON lokal.", id.format("presets_saved_count", 3))
        assertEquals("Sistem", id.colorModeLabel(ColorMode.SYSTEM))
        assertEquals("AMOLED", id.colorModeLabel(ColorMode.DARKAMOLED))
        assertEquals("Biru", id.keyColorLabel("Blue"))
        assertEquals("Bebas", id.cropAspectLabel(CropAspectPreset.FREE))
        assertEquals("Asli", id.cropAspectLabel(CropAspectPreset.ORIGINAL))
        assertEquals("16:9", id.cropAspectLabel(CropAspectPreset.BANNER_16_9))
    }

    @Test
    fun loadsIndonesianAndResolvesSystemLocales() {
        val idBundle = DesktopStringLoader.load(AppLanguage.INDONESIAN)
        assertEquals("Pengaturan", idBundle.get("tab_settings"))
        assertEquals("Tentang", idBundle.get("tab_about"))
        assertEquals(
            listOf("Nyala", "Mati (Tidak Simpan)", "Mati (Simpan)"),
            idBundle.ledModeNames()
        )

        val jaBundle = DesktopStringLoader.load(AppLanguage.JAPANESE)
        assertEquals("設定", jaBundle.get("tab_settings"))

        val zhBundle = DesktopStringLoader.load(AppLanguage.CHINESE_SIMPLIFIED)
        assertEquals("设置", zhBundle.get("tab_settings"))

        val sysId = DesktopStringLoader.load(AppLanguage.SYSTEM, Locale.forLanguageTag("id-ID"))
        assertEquals("Pengaturan", sysId.get("tab_settings"))

        val sysFr = DesktopStringLoader.load(AppLanguage.SYSTEM, Locale.forLanguageTag("fr-FR"))
        assertEquals("Paramètres", sysFr.get("tab_settings"))

        val sysEn = DesktopStringLoader.load(AppLanguage.SYSTEM, Locale.forLanguageTag("en-US"))
        assertEquals("Settings", sysEn.get("tab_settings"))
    }

    @Test
    fun resolvesLinuxDisplayLocaleFromEnvWithProperPrecedence() {
        val enFallback = Locale.forLanguageTag("en-US")

        assertEquals(
            "fr",
            resolveLinuxDisplayLocale(
                env = mapOf("LANG" to "id_ID.UTF-8", "LC_MESSAGES" to "fr_FR.UTF-8"),
                fallback = enFallback
            ).language
        )
        assertEquals(
            "de",
            resolveLinuxDisplayLocale(
                env = mapOf("LC_ALL" to "de_DE@euro", "LC_MESSAGES" to "fr_FR.UTF-8", "LANG" to "ja_JP.UTF-8"),
                fallback = enFallback
            ).language
        )
        assertEquals(
            "ja",
            resolveLinuxDisplayLocale(
                env = mapOf("LANGUAGE" to "ja_JP:en", "LANG" to "C.UTF-8"),
                fallback = enFallback
            ).language
        )
        assertEquals(
            "en",
            resolveLinuxDisplayLocale(
                env = mapOf("LC_ALL" to "C.UTF-8", "LANG" to "POSIX"),
                fallback = enFallback
            ).language
        )
    }

    @Test
    fun parsesPlasmaLocaleRcAndLocaleConfAndResolvesFallbackList() {
        val plasma = """
            [Translations]
            LANGUAGE=nl_NL:id_ID:en
            [Formats]
            LANG=en_US.UTF-8
        """.trimIndent()
        val plasmaLocales = parsePlasmaLocaleRc(plasma)
        assertEquals(listOf("nl-NL", "id-ID", "en", "en-US"), plasmaLocales.map(Locale::toLanguageTag))
        assertEquals(AppLanguage.INDONESIAN, AppLanguage.resolve(AppLanguage.SYSTEM, plasmaLocales))

        val localeConf = """
            # comment
            LANG="es_ES.UTF-8"
            LC_MESSAGES=ja_JP.UTF-8
        """.trimIndent()
        val confLocales = parseLocaleConf(localeConf)
        assertEquals(listOf("ja", "es"), confLocales.map(Locale::getLanguage))

        val multiEnv = resolveLinuxDisplayLocales(
            env = mapOf("LANGUAGE" to "nl_NL:ja_JP:en"),
            configHome = File("/nonexistent-magivant-test-dir"),
            systemLocaleConf = File("/nonexistent-magivant-locale.conf"),
            fallback = Locale.forLanguageTag("en-US")
        )
        assertEquals(listOf("nl-NL", "ja-JP", "en", "en-US"), multiEnv.map(Locale::toLanguageTag))
        assertEquals("設定", DesktopStringLoader.load(AppLanguage.SYSTEM, multiEnv).get("tab_settings"))
    }
}
