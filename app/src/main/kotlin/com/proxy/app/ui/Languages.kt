package com.proxy.app.ui

import com.proxy.core.Language
import java.util.Locale

/** Written in its own script, so that its readers can find it whatever the app language is. */
val Language.ownName: String
    get() = when (this) {
        Language.HINDI -> "हिंदी"
        Language.ENGLISH -> "English"
        Language.PUNJABI -> "ਪੰਜਾਬੀ"
    }

val Language.locale: Locale get() = Locale.forLanguageTag(code.substringBefore('-'))

fun languageOf(locale: Locale): Language =
    Language.entries.firstOrNull { it.locale.language == locale.language } ?: Language.ENGLISH
