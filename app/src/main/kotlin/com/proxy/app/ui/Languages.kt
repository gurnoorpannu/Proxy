package com.proxy.app.ui

import com.proxy.core.Language
import java.util.Locale

/** Written in its own script, so that its readers can find it whatever the app language is. */
val Language.ownName: String
    get() = when (this) {
        Language.HINDI -> "हिंदी"
        Language.ENGLISH -> "English"
        Language.PUNJABI -> "ਪੰਜਾਬੀ"
        Language.BENGALI -> "বাংলা"
        Language.GUJARATI -> "ગુજરાતી"
        Language.KANNADA -> "ಕನ್ನಡ"
        Language.MALAYALAM -> "മലയാളം"
        Language.MARATHI -> "मराठी"
        Language.ODIA -> "ଓଡ଼ିଆ"
        Language.TAMIL -> "தமிழ்"
        Language.TELUGU -> "తెలుగు"
    }

/** Sarvam calls Odia "od". Android uses the standard "or". */
val Language.locale: Locale
    get() = Locale.forLanguageTag(if (this == Language.ODIA) "or" else code.substringBefore('-'))

fun languageOf(locale: Locale): Language =
    Language.entries.firstOrNull { it.locale.language == locale.language } ?: Language.ENGLISH
