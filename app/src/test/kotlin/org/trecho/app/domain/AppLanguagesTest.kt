package org.trecho.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.File
import java.util.Locale

class AppLanguagesTest {

    @Test
    fun englishPhoneInColombia_offersSpanish() {
        assertEquals("es", AppLanguages.suggestionFor(Locale.forLanguageTag("en-CO")))
    }

    @Test
    fun englishUsPhoneWithColombianSim_offersSpanish() {
        assertEquals("es", AppLanguages.suggestionFor(Locale.forLanguageTag("en-US"), "co"))
    }

    @Test
    fun usTouristWithHomeSim_offersNothing() {
        assertNull(AppLanguages.suggestionFor(Locale.forLanguageTag("en-US"), "us"))
        assertNull(AppLanguages.suggestionFor(Locale.forLanguageTag("es-US"), ""))
    }

    @Test
    fun phoneAlreadyInRegionLanguage_offersNothing() {
        assertNull(AppLanguages.suggestionFor(Locale.forLanguageTag("es-CO")))
        assertNull(AppLanguages.suggestionFor(Locale.forLanguageTag("pt-BR")))
        assertNull(AppLanguages.suggestionFor(Locale.forLanguageTag("ja-JP")))
        assertNull(AppLanguages.suggestionFor(Locale("in", "ID"))) // legacy Indonesian code
    }

    @Test
    fun multilingualOrUnknownRegions_offerNothing() {
        assertNull(AppLanguages.suggestionFor(Locale.forLanguageTag("en-IN")))
        assertNull(AppLanguages.suggestionFor(Locale.forLanguageTag("en-US")))
        assertNull(AppLanguages.suggestionFor(Locale.forLanguageTag("en")))
    }

    @Test
    fun otherRegions_mapToTheirLanguage() {
        assertEquals("pt-BR", AppLanguages.suggestionFor(Locale.forLanguageTag("en-BR")))
        assertEquals("zh-TW", AppLanguages.suggestionFor(Locale.forLanguageTag("en-TW")))
        assertEquals("ar", AppLanguages.suggestionFor(Locale.forLanguageTag("en-AE")))
        assertEquals("es", AppLanguages.suggestionFor(Locale.forLanguageTag("fr-MX")))
    }

    @Test
    fun supportedList_matchesLocalesConfig() {
        val xml = File("src/main/res/xml/locales_config.xml").readText()
        val declared = Regex("""android:name="([^"]+)"""").findAll(xml).map { it.groupValues[1] }.toSet()
        assertEquals(declared, AppLanguages.SUPPORTED.map { it.tag }.toSet())
    }
}
