package com.txspot.android

/**
 * The app's languages (v1.1.41: third batch of five added —
 * all eighteen languages shipped).
 * Pure Kotlin: no Android imports, so the local test runner
 * can compile it.
 *
 * A language only belongs here once its strings.xml ships:
 * a listed language without resources would silently fall
 * back to the default, and the picker would be a lie.
 * The next batch only adds rows to [APP_LANGUAGES].
 */

/** One supported UI language: stored code + its own name. */
data class AppLanguage(val code: String, val autonym: String)

/** The code stored for "follow the system language". */
const val LANGUAGE_SYSTEM_CODE = "system"

/**
 * The app's languages, in picker order. Names are autonyms —
 * what each language calls itself — so they are never
 * translated, whatever language the app is running in.
 */
val APP_LANGUAGES: List<AppLanguage> = listOf(
    AppLanguage("zh-CN", "简体中文"),
    AppLanguage("zh-TW", "繁體中文"),
    AppLanguage("en", "English"),
    AppLanguage("ja", "日本語"),
    AppLanguage("ko", "한국어"),
    AppLanguage("fr", "Français"),
    AppLanguage("de", "Deutsch"),
    AppLanguage("es", "Español"),
    AppLanguage("pt", "Português"),
    AppLanguage("ru", "Русский"),
    AppLanguage("ar", "العربية"),
    AppLanguage("hi", "हिन्दी"),
    AppLanguage("it", "Italiano"),
    AppLanguage("nl", "Nederlands"),
    AppLanguage("pl", "Polski"),
    AppLanguage("tr", "Türkçe"),
    AppLanguage("vi", "Tiếng Việt"),
    AppLanguage("in", "Bahasa Indonesia")
)

/**
 * Normalize a stored language value. Old installs stored
 * "zh" for Simplified Chinese; unknown values (including
 * languages from a newer build, or a hand-edited backup)
 * fall back to following the system.
 */
fun normalizeLanguageCode(stored: String?): String = when (stored) {
    null -> LANGUAGE_SYSTEM_CODE
    LANGUAGE_SYSTEM_CODE -> LANGUAGE_SYSTEM_CODE
    "zh" -> "zh-CN"
    else -> if (APP_LANGUAGES.any { it.code == stored }) stored
    else LANGUAGE_SYSTEM_CODE
}

/**
 * Display name for a stored language code, for the settings
 * summary row. Null for "follow the system" and for unknown
 * codes — the caller shows the "follow the system" label.
 */
fun languageAutonym(code: String): String? =
    APP_LANGUAGES.firstOrNull { it.code == normalizeLanguageCode(code) }?.autonym
