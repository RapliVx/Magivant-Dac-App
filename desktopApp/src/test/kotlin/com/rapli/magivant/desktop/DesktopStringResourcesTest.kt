package com.rapli.magivant.desktop

import com.rapli.magivant.i18n.AppLanguage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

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

            val ledModes = bundle.ledModeNames()
            assertEquals(3, ledModes.size)
            assertTrue("Empty LED label for $lang", ledModes.all(String::isNotBlank))

            val settings = bundle.get("tab_settings")
            assertTrue("Missing tab_settings for $lang", settings.isNotBlank() && settings != "tab_settings")

            val about = bundle.get("tab_about")
            assertTrue("Missing tab_about for $lang", about.isNotBlank() && about != "tab_about")

            val displayLabel = bundle.languageDisplayLabel(lang)
            assertTrue("Invalid display label for $lang: $displayLabel", displayLabel.isNotBlank() && !displayLabel.startsWith("language_"))
        }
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
}
