package com.proxy.eval

import com.proxy.core.Language

internal fun languageNamed(name: String): Language =
    Language.named(name) ?: error("Use one of ${Language.entries.joinToString { it.englishName }}.")
