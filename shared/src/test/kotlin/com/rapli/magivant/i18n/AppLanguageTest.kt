package com.rapli.magivant.i18n

import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Locale

class AppLanguageTest {
    @Test
    fun fromTagHandlesAllSupportedAndLegacyTags() {
        assertEquals(AppLanguage.ENGLISH, AppLanguage.fromTag("en"))
        assertEquals(AppLanguage.INDONESIAN, AppLanguage.fromTag("id"))
        assertEquals(AppLanguage.INDONESIAN, AppLanguage.fromTag("in"))
        assertEquals(AppLanguage.JAPANESE, AppLanguage.fromTag("ja"))
        assertEquals(AppLanguage.CHINESE_SIMPLIFIED, AppLanguage.fromTag("zh"))
        assertEquals(AppLanguage.CHINESE_SIMPLIFIED, AppLanguage.fromTag("zh-CN"))
        assertEquals(AppLanguage.KOREAN, AppLanguage.fromTag("ko"))
        assertEquals(AppLanguage.SPANISH, AppLanguage.fromTag("es"))
        assertEquals(AppLanguage.FRENCH, AppLanguage.fromTag("fr"))
        assertEquals(AppLanguage.GERMAN, AppLanguage.fromTag("de"))
        assertEquals(AppLanguage.PORTUGUESE, AppLanguage.fromTag("pt"))
        assertEquals(AppLanguage.RUSSIAN, AppLanguage.fromTag("ru"))
        assertEquals(AppLanguage.SYSTEM, AppLanguage.fromTag("system"))
        assertEquals(AppLanguage.SYSTEM, AppLanguage.fromTag("unknown"))
        assertEquals(AppLanguage.SYSTEM, AppLanguage.fromTag(null))
    }

    @Test
    fun resolveFollowsSystemLocaleWhenSetToSystem() {
        assertEquals(AppLanguage.INDONESIAN, AppLanguage.resolve(AppLanguage.SYSTEM, Locale.forLanguageTag("id-ID")))
        assertEquals(AppLanguage.ENGLISH, AppLanguage.resolve(AppLanguage.SYSTEM, Locale.forLanguageTag("en-US")))
        assertEquals(AppLanguage.JAPANESE, AppLanguage.resolve(AppLanguage.SYSTEM, Locale.forLanguageTag("ja-JP")))
        assertEquals(AppLanguage.CHINESE_SIMPLIFIED, AppLanguage.resolve(AppLanguage.SYSTEM, Locale.forLanguageTag("zh-CN")))
        assertEquals(AppLanguage.KOREAN, AppLanguage.resolve(AppLanguage.SYSTEM, Locale.forLanguageTag("ko-KR")))
        assertEquals(AppLanguage.SPANISH, AppLanguage.resolve(AppLanguage.SYSTEM, Locale.forLanguageTag("es-ES")))
        assertEquals(AppLanguage.FRENCH, AppLanguage.resolve(AppLanguage.SYSTEM, Locale.forLanguageTag("fr-FR")))
        assertEquals(AppLanguage.GERMAN, AppLanguage.resolve(AppLanguage.SYSTEM, Locale.forLanguageTag("de-DE")))
        assertEquals(AppLanguage.PORTUGUESE, AppLanguage.resolve(AppLanguage.SYSTEM, Locale.forLanguageTag("pt-BR")))
        assertEquals(AppLanguage.RUSSIAN, AppLanguage.resolve(AppLanguage.SYSTEM, Locale.forLanguageTag("ru-RU")))
        assertEquals(AppLanguage.ENGLISH, AppLanguage.resolve(AppLanguage.SYSTEM, Locale.forLanguageTag("nl-NL")))
        assertEquals(AppLanguage.INDONESIAN, AppLanguage.resolve(AppLanguage.INDONESIAN, Locale.forLanguageTag("en-US")))
    }

    @Test
    fun resolveUsesFirstMatchingLanguageInSystemLocaleList() {
        assertEquals(
            AppLanguage.INDONESIAN,
            AppLanguage.resolve(
                AppLanguage.SYSTEM,
                listOf(Locale.forLanguageTag("nl-NL"), Locale.forLanguageTag("id-ID"), Locale.forLanguageTag("en-US"))
            )
        )
        assertEquals(
            AppLanguage.JAPANESE,
            AppLanguage.resolve(
                AppLanguage.SYSTEM,
                listOf(Locale.forLanguageTag("sv-SE"), Locale.forLanguageTag("ja-JP"))
            )
        )
        assertEquals(
            AppLanguage.ENGLISH,
            AppLanguage.resolve(
                AppLanguage.SYSTEM,
                listOf(Locale.forLanguageTag("nl-NL"))
            )
        )
    }

    @Test
    fun androidResDirsAreDefinedForAllEntries() {
        assertEquals("values", AppLanguage.ENGLISH.androidResDir)
        assertEquals("values-in", AppLanguage.INDONESIAN.androidResDir)
        assertEquals("values-ja", AppLanguage.JAPANESE.androidResDir)
        assertEquals("values-zh-rCN", AppLanguage.CHINESE_SIMPLIFIED.androidResDir)
        assertEquals("values-ko", AppLanguage.KOREAN.androidResDir)
        assertEquals("values-es", AppLanguage.SPANISH.androidResDir)
        assertEquals("values-fr", AppLanguage.FRENCH.androidResDir)
        assertEquals("values-de", AppLanguage.GERMAN.androidResDir)
        assertEquals("values-pt", AppLanguage.PORTUGUESE.androidResDir)
        assertEquals("values-ru", AppLanguage.RUSSIAN.androidResDir)
    }
}
