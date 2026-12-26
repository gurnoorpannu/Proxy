package com.kataar.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DialNumberTest {
    @Test
    fun `removes the separators people type`() {
        assertEquals("+911234567890", DialNumber.parse("+91 (12345) 678-90")?.value)
    }

    @Test
    fun `keeps star and hash codes`() {
        assertEquals("*123#", DialNumber.parse("*123#")?.value)
    }

    @Test
    fun `rejects text that cannot be dialled`() {
        listOf("", "   ", "+", "call me", "12+34", "123;456", "123,1").forEach {
            assertNull(it, DialNumber.parse(it))
        }
    }
}
