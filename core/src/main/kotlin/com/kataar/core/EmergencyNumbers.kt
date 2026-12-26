package com.kataar.core

/** Backs up Android's own check, which can fail when the phone has no SIM or service. */
object EmergencyNumbers {
    private val india = setOf("112", "100", "101", "102", "108")

    fun contains(number: DialNumber): Boolean = number.value in india
}
