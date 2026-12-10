package com.txspot.android

import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** v1.1.41: the language table and stored-code migration. */
class LanguagesTest {

    @Test
    fun `old zh migrates to zh-CN`() {
        assertEquals("zh-CN", normalizeLanguageCode("zh"))
    }

    @Test
    fun `shipped codes pass through unchanged`() {
        for (code in listOf("zh-CN", "zh-TW", "en", "ja", "ko", "fr", "de", "es", "pt", "ru", "ar", "hi", "it", "nl", "pl", "tr", "vi", "in")) {
            assertEquals(code, normalizeLanguageCode(code))
        }
    }

    @Test
    fun `system passes through`() {
        assertEquals("system", normalizeLanguageCode("system"))
    }

    @Test
    fun `null empty and unknown codes fall back to system`() {
        assertEquals("system", normalizeLanguageCode(null))
        assertEquals("system", normalizeLanguageCode(""))
        assertEquals("system", normalizeLanguageCode("xx"))
        // Not shipped: no silent fallback to a half-present
        // language, back to system instead.
        assertEquals("system", normalizeLanguageCode("zh-HK"))
    }

    @Test
    fun `table holds exactly the eighteen shipped languages`() {
        assertEquals(
            listOf("zh-CN", "zh-TW", "en", "ja", "ko", "fr", "de", "es", "pt", "ru", "ar", "hi", "it", "nl", "pl", "tr", "vi", "in"),
            APP_LANGUAGES.map { it.code }
        )
        assertEquals(APP_LANGUAGES.size, APP_LANGUAGES.map { it.code }.toSet().size)
        assertEquals(APP_LANGUAGES.size, APP_LANGUAGES.map { it.autonym }.toSet().size)
        assertTrue(APP_LANGUAGES.all { it.autonym.isNotBlank() })
    }

    @Test
    fun `every code is a valid BCP 47 tag with a real language`() {
        for (language in APP_LANGUAGES) {
            val locale = Locale.forLanguageTag(language.code)
            assertTrue(language.code, locale.language.isNotEmpty())
        }
    }

    @Test
    fun `zh-CN and zh-TW are distinct locales`() {
        val cn = Locale.forLanguageTag("zh-CN")
        val tw = Locale.forLanguageTag("zh-TW")
        assertEquals("zh", cn.language)
        assertEquals("zh", tw.language)
        assertEquals("CN", cn.country)
        assertEquals("TW", tw.country)
    }

    @Test
    fun `autonym lookup follows the migration`() {
        assertEquals("简体中文", languageAutonym("zh"))
        assertEquals("简体中文", languageAutonym("zh-CN"))
        assertEquals("繁體中文", languageAutonym("zh-TW"))
        assertEquals("日本語", languageAutonym("ja"))
        assertEquals("한국어", languageAutonym("ko"))
        assertEquals("Français", languageAutonym("fr"))
        assertEquals("Deutsch", languageAutonym("de"))
        assertEquals("Español", languageAutonym("es"))
        assertEquals("Português", languageAutonym("pt"))
        assertEquals("Русский", languageAutonym("ru"))
        assertEquals("العربية", languageAutonym("ar"))
        assertEquals("हिन्दी", languageAutonym("hi"))
        assertEquals("Italiano", languageAutonym("it"))
        assertEquals("Nederlands", languageAutonym("nl"))
        assertEquals("Polski", languageAutonym("pl"))
        assertEquals("Türkçe", languageAutonym("tr"))
        assertEquals("Tiếng Việt", languageAutonym("vi"))
        assertEquals("Bahasa Indonesia", languageAutonym("in"))
    }

    @Test
    fun `autonym is null for system and unknown codes`() {
        assertNull(languageAutonym("system"))
        assertNull(languageAutonym("xx"))
    }
}
