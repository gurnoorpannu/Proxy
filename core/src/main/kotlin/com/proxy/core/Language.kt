package com.proxy.core

/** The languages that Saaras, Prism, Sarvam 105B and Bulbul all support. [code] is what Sarvam calls them. */
enum class Language(val englishName: String, val code: String) {
    HINDI("Hindi", "hi-IN"),
    ENGLISH("English", "en-IN"),
    PUNJABI("Punjabi", "pa-IN"),
    BENGALI("Bengali", "bn-IN"),
    GUJARATI("Gujarati", "gu-IN"),
    KANNADA("Kannada", "kn-IN"),
    MALAYALAM("Malayalam", "ml-IN"),
    MARATHI("Marathi", "mr-IN"),
    ODIA("Odia", "od-IN"),
    TAMIL("Tamil", "ta-IN"),
    TELUGU("Telugu", "te-IN"),
    ;

    companion object {
        fun ofCode(code: String?): Language? = entries.firstOrNull { it.code == code }

        fun named(englishName: String?): Language? = entries.firstOrNull { it.englishName == englishName }
    }
}
