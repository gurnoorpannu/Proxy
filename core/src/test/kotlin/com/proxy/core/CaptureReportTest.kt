package com.proxy.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CaptureReportTest {
    private val speech = SignalStats.of(ShortArray(16_000) { 3000 })
    private val silence = SignalStats.of(ShortArray(16_000))

    @Test
    fun `a muted silent part does not hide working unmuted audio`() {
        val report = CaptureReport("Test phone")
            .add(speech, isMuted = false)
            .add(silence, isMuted = true)
            .add(silence, isMuted = true)
        assertEquals(SignalVerdict.SOUND_PRESENT, report.unmuted.verdict)
        assertEquals(SignalVerdict.BLOCKED, report.muted.verdict)
    }

    @Test
    fun `speech left over from before the mute tap does not count as muted audio`() {
        val report = CaptureReport("Test phone")
            .add(speech, isMuted = false)
            .add(speech, isMuted = true)
            .add(silence, isMuted = true)
        assertEquals(SignalVerdict.BLOCKED, report.muted.verdict)
        assertEquals(3000, report.durationMillis)
    }

    @Test
    fun `events carry the time in the recording`() {
        val report = CaptureReport("Test phone").add(speech, false).add(speech, false).log("Key 1")
        assertEquals(listOf(CaptureEvent(2000, "Key 1")), report.events)
    }

    @Test
    fun `text shows both results and says what was not tested`() {
        val text = CaptureReport("Test phone").add(speech, isMuted = false).log("Key 1").toText()
        assertTrue(text, "Unmuted: SOUND_PRESENT, 0:01" in text)
        assertTrue(text, "Muted: not tested" in text)
        assertTrue(text, "0:01 Key 1" in text)
    }
}
