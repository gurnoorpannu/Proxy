package com.kataar.core

/** A number that is safe to hand to the dialer: an optional leading +, then digits, * and #. */
@JvmInline
value class DialNumber private constructor(val value: String) {
    companion object {
        private val separators = Regex("[\\s().-]")
        private val dialable = Regex("\\+?[0-9*#]+")

        fun parse(raw: String): DialNumber? =
            raw.replace(separators, "").takeIf(dialable::matches)?.let(::DialNumber)
    }
}
