package com.txspot.android

import android.content.Context
import android.content.res.Configuration
import java.util.Locale

/** Apply the saved language by wrapping the base context. */
fun wrapContextWithLanguage(base: Context): Context {
    val code = normalizeLanguageCode(Prefs(base).language)
    if (code == Prefs.LANGUAGE_SYSTEM) return base
    val locale = Locale.forLanguageTag(code)
    Locale.setDefault(locale)
    val config = Configuration(base.resources.configuration)
    config.setLocale(locale)
    return base.createConfigurationContext(config)
}
