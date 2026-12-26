package com.kataar.core

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EmergencyNumbersTest {
    @Test
    fun `recognises Indian emergency numbers however they are typed`() {
        listOf("112", "1 0 0", "10-8").forEach {
            assertTrue(it, EmergencyNumbers.contains(DialNumber.parse(it)!!))
        }
    }

    @Test
    fun `leaves longer numbers alone`() {
        assertFalse(EmergencyNumbers.contains(DialNumber.parse("1120000000")!!))
    }
}
