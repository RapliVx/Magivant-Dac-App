package com.rapli.magivant.i18n

import java.util.Locale

enum class AppLanguage(
    val tag: String,
    val nativeName: String,
    val androidResDir: String
) {
    SYSTEM("system", "System default", "values"),
    ENGLISH("en", "English", "values"),
    INDONESIAN("id", "Bahasa Indonesia", "values-in"),
    JAPANESE("ja", "日本語", "values-ja"),
    CHINESE_SIMPLIFIED("zh-CN", "简体中文", "values-zh-rCN"),
    KOREAN("ko", "한국어", "values-ko"),
    SPANISH("es", "Español", "values-es"),
    FRENCH("fr", "Français", "values-fr"),
    GERMAN("de", "Deutsch", "values-de"),
    PORTUGUESE("pt", "Português", "values-pt"),
    RUSSIAN("ru", "Русский", "values-ru");

    companion object {
        fun fromTag(tag: String?): AppLanguage {
            val normalized = tag?.trim()?.lowercase(Locale.ROOT)?.replace('_', '-') ?: return SYSTEM
            return when (normalized) {
                "en" -> ENGLISH
                "id", "in" -> INDONESIAN
                "ja" -> JAPANESE
                "zh", "zh-cn", "zh-hans", "zh-sg" -> CHINESE_SIMPLIFIED
                "ko" -> KOREAN
                "es" -> SPANISH
                "fr" -> FRENCH
                "de" -> GERMAN
                "pt" -> PORTUGUESE
                "ru" -> RUSSIAN
                else -> when {
                    normalized.startsWith("en-") -> ENGLISH
                    normalized.startsWith("id-") || normalized.startsWith("in-") -> INDONESIAN
                    normalized.startsWith("ja-") -> JAPANESE
                    normalized.startsWith("zh-") -> CHINESE_SIMPLIFIED
                    normalized.startsWith("ko-") -> KOREAN
                    normalized.startsWith("es-") -> SPANISH
                    normalized.startsWith("fr-") -> FRENCH
                    normalized.startsWith("de-") -> GERMAN
                    normalized.startsWith("pt-") -> PORTUGUESE
                    normalized.startsWith("ru-") -> RUSSIAN
                    else -> SYSTEM
                }
            }
        }

        fun resolveExact(locale: Locale): AppLanguage? =
            when (locale.language.lowercase(Locale.ROOT)) {
                "en" -> ENGLISH
                "id", "in" -> INDONESIAN
                "ja" -> JAPANESE
                "zh" -> CHINESE_SIMPLIFIED
                "ko" -> KOREAN
                "es" -> SPANISH
                "fr" -> FRENCH
                "de" -> GERMAN
                "pt" -> PORTUGUESE
                "ru" -> RUSSIAN
                else -> null
            }

        fun resolve(language: AppLanguage, systemLocales: List<Locale>): AppLanguage {
            if (language != SYSTEM) return language
            return systemLocales.firstNotNullOfOrNull(::resolveExact) ?: ENGLISH
        }

        fun resolve(language: AppLanguage, systemLocale: Locale = Locale.getDefault()): AppLanguage =
            resolve(language, listOf(systemLocale))
    }
}
