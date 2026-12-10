package org.trecho.app.domain

import java.util.Locale

/**
 * Languages Trecho ships, as BCP-47 tags (must match res/xml/locales_config.xml), with their
 * endonyms. Endonyms are hardcoded: Locale.getDisplayName gives "中文 (中国)" or "Indonesia",
 * which is not what people look for in a language list.
 */
object AppLanguages {

    data class Option(val tag: String, val endonym: String)

    val SUPPORTED: List<Option> = listOf(
        Option("es", "Español"),
        Option("en", "English"),
        Option("pt-BR", "Português (Brasil)"),
        Option("fr", "Français"),
        Option("de", "Deutsch"),
        Option("ja", "日本語"),
        Option("ko", "한국어"),
        Option("zh-CN", "简体中文"),
        Option("zh-TW", "繁體中文"),
        Option("hi", "हिन्दी"),
        Option("ar", "العربية"),
        Option("id", "Bahasa Indonesia"),
        Option("fil", "Filipino")
    )

    fun endonymFor(tag: String?): String? = SUPPORTED.firstOrNull { it.tag == tag }?.endonym

    // Countries where one Trecho language is clearly the everyday one. Multilingual places where
    // English is a normal phone language (IN, PH, SG, CA, CH, BE…) are left out on purpose.
    private val REGION_LANGUAGE: Map<String, String> = buildMap {
        listOf(
            "ES", "MX", "CO", "AR", "CL", "PE", "VE", "EC", "GT", "CU", "BO", "DO", "HN",
            "PY", "SV", "NI", "CR", "PA", "UY", "PR", "GQ"
        ).forEach { put(it, "es") }
        listOf("BR", "PT", "AO", "MZ").forEach { put(it, "pt-BR") }
        listOf("FR", "SN", "CI").forEach { put(it, "fr") }
        listOf("DE", "AT").forEach { put(it, "de") }
        put("JP", "ja")
        put("KR", "ko")
        put("CN", "zh-CN")
        listOf("TW", "HK", "MO").forEach { put(it, "zh-TW") }
        put("ID", "id")
        listOf("SA", "AE", "EG", "JO", "KW", "QA", "BH", "OM", "IQ").forEach { put(it, "ar") }
    }

    /**
     * Phone set to a language that isn't the region's (typical in Colombia: English phone,
     * Spanish life) → the Trecho language to offer, or null when there is nothing to offer.
     * [country] should be the SIM's country when known: an English phone in Colombia usually
     * reports en-US, so the locale's own country would hide the offer from exactly those people.
     */
    fun suggestionFor(system: Locale, country: String? = null): String? {
        val region = (country?.takeIf { it.isNotBlank() } ?: system.country).uppercase(Locale.ROOT)
        val tag = REGION_LANGUAGE[region] ?: return null
        return if (languageOf(tag) == normalizedLanguage(system.language)) null else tag
    }

    private fun languageOf(tag: String): String = tag.substringBefore('-')

    // Java still reports Indonesian as the legacy "in" on some runtimes.
    private fun normalizedLanguage(lang: String): String = when (lang) {
        "in" -> "id"
        else -> lang
    }
}
