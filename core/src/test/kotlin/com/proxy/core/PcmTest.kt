package com.proxy.core

import java.io.ByteArrayInputStream
import javax.sound.sampled.AudioSystem
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PcmTest {
    private val samples = ByteArray(3_200) { it.toByte() }

    @Test
    fun `writes a WAV file that other programs can read`() {
        val audio = AudioSystem.getAudioInputStream(ByteArrayInputStream(Pcm.toWav(samples)))
        assertEquals(16_000f, audio.format.sampleRate)
        assertEquals(1, audio.format.channels)
        assertEquals(16, audio.format.sampleSizeInBits)
        assertArrayEquals(samples, audio.readAllBytes())
    }

    @Test
    fun `finds the samples after other chunks`() {
        val wav = Pcm.toWav(samples)
        val extra = "LIST".toByteArray() + byteArrayOf(4, 0, 0, 0) + "INFO".toByteArray()
        assertArrayEquals(samples, Pcm.fromWav(wav.copyOfRange(0, 36) + extra + wav.copyOfRange(36, wav.size)))
    }

    @Test
    fun `gives nothing for a file that is not a WAV`() {
        assertNull(Pcm.fromWav(ByteArray(5)))
        assertNull(Pcm.fromWav(ByteArray(60) { -1 }))
    }
}
