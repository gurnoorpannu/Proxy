package com.proxy.core

/** The languages Proxy speaks with its user. [code] is what Sarvam calls them. */
enum class Language(val englishName: String, val code: String) {
    HINDI("Hindi", "hi-IN"),
    ENGLISH("English", "en-IN"),
    PUNJABI("Punjabi", "pa-IN"),
    ;

    companion object {
        fun ofCode(code: String?): Language? = entries.firstOrNull { it.code == code }

        fun named(englishName: String?): Language? = entries.firstOrNull { it.englishName == englishName }
    }
}
