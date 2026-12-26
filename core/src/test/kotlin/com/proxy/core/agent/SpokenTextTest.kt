package com.proxy.core.agent

import com.proxy.core.DtmfKey
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SpokenTextTest {
    @Test
    fun `finds offered keys in English, Hindi and Punjabi`() {
        assertEquals(setOf(DtmfKey.ONE, DtmfKey.STAR), SpokenText.offeredKeys("Press one for cards, or star to go back"))
        assertEquals(setOf(DtmfKey.ONE, DtmfKey.TWO), SpokenText.offeredKeys("हिंदी के लिए एक दबाएँ, कार्ड के लिए २ दबाएँ।"))
        assertEquals(setOf(DtmfKey.TWO, DtmfKey.SEVEN), SpokenText.offeredKeys("ਪੰਜਾਬੀ ਲਈ ਦੋ ਦਬਾਓ, ਬਿੱਲ ਲਈ ੭ ਦਬਾਓ"))
    }

    @Test
    fun `does not read keys out of longer numbers`() {
        assertEquals(emptySet<DtmfKey>(), SpokenText.offeredKeys("Call us on 18001234 or visit in 24 hours"))
    }

    @Test
    fun `a longer line heard twice is a repeat but hello is not`() {
        val hold = SpokenText.words("All our agents are busy, please stay on the line")
        assertTrue(SpokenText.isRepeat(SpokenText.words("All our agents are busy. Please stay on the line."), listOf(hold)))
        val hello = SpokenText.words("Hello, hello?")
        assertFalse(SpokenText.isRepeat(hello, listOf(hello)))
    }

    @Test
    fun `spots private details as whole words`() {
        assertTrue(SpokenText.mentionsPrivateDetails("Please enter your 4 digit PIN"))
        assertTrue(SpokenText.mentionsPrivateDetails("कृपया अपना ओटीपी दर्ज करें"))
        assertFalse(SpokenText.mentionsPrivateDetails("Keep typing to see our shipping options"))
    }

    @Test
    fun `keeps each key with the option before it`() {
        // As Saaras wrote part of the Jio menu on a real call.
        val heard = listOf(
            "नए ऑफर्स और रिचार्ज के लिए।\n1 नप्पो। पिछले 5 रिचार्ज की जानकारी के लिए।\n2 नप्पो। नेटवर्क की समस्याओं के लिए।",
            "3 नप्पो। ਭਾਸ਼ਾ ਬਦਲਣ ਲਈ 6 ਨੱਪੋ।",
        )
        assertEquals(
            """
            नए ऑफर्स और रिचार्ज के लिए 1 नप्पो।
            पिछले 5 रिचार्ज की जानकारी के लिए 2 नप्पो।
            नेटवर्क की समस्याओं के लिए 3 नप्पो।
            ਭਾਸ਼ਾ ਬਦਲਣ ਲਈ 6 ਨੱਪੋ।
            """.trimIndent(),
            SpokenText.menuRows(heard),
        )
    }

    @Test
    fun `leaves an English menu alone`() {
        assertEquals("For cards, press 1. For loans, press 2.", SpokenText.menuRows(listOf("For cards, press 1.", "For loans, press 2.")))
    }
}
