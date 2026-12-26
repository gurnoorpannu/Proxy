package com.kataar.core

import org.junit.Assert.assertEquals
import org.junit.Test

class SignalStatsTest {
    @Test
    fun `all zeros means the system blocked capture`() {
        assertEquals(SignalVerdict.BLOCKED, SignalStats.of(ShortArray(1600)).verdict)
    }

    @Test
    fun `microphone noise is too quiet but not blocked`() {
        assertEquals(SignalVerdict.TOO_QUIET, SignalStats.of(shortArrayOf(0, 3, -4, 0)).verdict)
    }

    @Test
    fun `speech level audio counts as sound`() {
        assertEquals(SignalVerdict.SOUND_PRESENT, SignalStats.of(shortArrayOf(2000, -3000)).verdict)
    }

    @Test
    fun `no samples is not mistaken for silence`() {
        assertEquals(SignalVerdict.NO_AUDIO, SignalStats().verdict)
    }

    @Test
    fun `full scale audio measures zero dBFS`() {
        val stats = SignalStats.of(ShortArray(100) { Short.MIN_VALUE })
        assertEquals(0.0, stats.rmsDbfs, 0.001)
        assertEquals(0.0, stats.peakDbfs, 0.001)
    }

    @Test
    fun `ignores buffer space the recorder did not fill`() {
        val stats = SignalStats.of(shortArrayOf(100, 0, 30000), count = 2)
        assertEquals(2, stats.samples)
        assertEquals(50.0, stats.zeroPercent, 0.001)
        assertEquals(100, stats.peak)
    }

    @Test
    fun `adding chunks equals measuring them together`() {
        val joined = SignalStats.of(shortArrayOf(10, 0, -500)) + SignalStats.of(shortArrayOf(7, 0))
        assertEquals(SignalStats.of(shortArrayOf(10, 0, -500, 7, 0)), joined)
    }
}
