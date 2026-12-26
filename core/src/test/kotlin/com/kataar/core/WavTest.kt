package com.kataar.core

import java.io.ByteArrayInputStream
import java.io.File
import java.io.IOException
import javax.sound.sampled.AudioSystem
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class WavTest {
    @get:Rule
    val folder = TemporaryFolder()

    @Test
    fun `an independent reader decodes what was written`() {
        val audio = AudioSystem.getAudioInputStream(record(shortArrayOf(1, -2, 300, Short.MIN_VALUE)))
        assertEquals(16_000f, audio.format.sampleRate)
        assertEquals(1, audio.format.channels)
        assertEquals(16, audio.format.sampleSizeInBits)
        assertEquals(4, audio.frameLength)
        assertArrayEquals(byteArrayOf(1, 0, -2, -1, 44, 1, 0, -128), audio.readAllBytes())
    }

    @Test
    fun `clip returns the requested second`() {
        val file = record(ShortArray(48_000) { (it / 16_000).toShort() })
        val audio = AudioSystem.getAudioInputStream(ByteArrayInputStream(Wav.clip(file, 1000, 1000)))
        assertEquals(16_000, audio.frameLength)
        assertArrayEquals(ByteArray(32_000) { if (it % 2 == 0) 1 else 0 }, audio.readAllBytes())
    }

    @Test
    fun `clip stops at the end of the recording`() {
        val file = record(ShortArray(16_000))
        assertEquals(Wav.HEADER_BYTES + 16_000, Wav.clip(file, 500, 30_000).size)
        assertEquals(Wav.HEADER_BYTES, Wav.clip(file, 9_000, 30_000).size)
    }

    @Test
    fun `a recording cut off by a crash keeps its audio`() {
        val file = folder.newFile()
        WavWriter(file).write(ShortArray(16_000), 16_000)
        assertEquals(1000, Wav.durationMillis(file))
    }

    @Test
    fun `a file without a header is rejected`() {
        assertThrows(IOException::class.java) { Wav.durationMillis(folder.newFile()) }
    }

    private fun record(samples: ShortArray): File = folder.newFile().also { file ->
        WavWriter(file).use { it.write(samples, samples.size) }
    }
}
