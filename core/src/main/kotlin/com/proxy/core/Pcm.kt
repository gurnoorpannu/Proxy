package com.proxy.core

import java.nio.ByteBuffer
import java.nio.ByteOrder

/** The one audio format Proxy listens in: 16 kHz, mono, 16-bit PCM. */
object Pcm {
    const val SAMPLE_RATE = 16_000
    const val BYTES_PER_SAMPLE = 2
    const val BYTES_PER_SECOND = SAMPLE_RATE * BYTES_PER_SAMPLE

    fun toWav(samples: ByteArray): ByteArray = ByteBuffer.allocate(WAV_HEADER_BYTES + samples.size)
        .order(ByteOrder.LITTLE_ENDIAN)
        .put("RIFF".toByteArray()).putInt(WAV_HEADER_BYTES - CHUNK_HEADER_BYTES + samples.size)
        .put("WAVEfmt ".toByteArray()).putInt(16)
        .putShort(1).putShort(1) // PCM, one channel.
        .putInt(SAMPLE_RATE).putInt(BYTES_PER_SECOND)
        .putShort(BYTES_PER_SAMPLE.toShort()).putShort((BYTES_PER_SAMPLE * 8).toShort())
        .put("data".toByteArray()).putInt(samples.size)
        .put(samples)
        .array()

    /** The samples in a WAV file, or null when it has none. */
    fun fromWav(wav: ByteArray): ByteArray? {
        val sizes = ByteBuffer.wrap(wav).order(ByteOrder.LITTLE_ENDIAN)
        var at = 12
        while (at + CHUNK_HEADER_BYTES <= wav.size) {
            val size = sizes.getInt(at + 4)
            val start = at + CHUNK_HEADER_BYTES
            if (String(wav, at, 4, Charsets.US_ASCII) == "data") {
                // A streamed file can give a size that is too big.
                return wav.copyOfRange(start, if (size in 0..wav.size - start) start + size else wav.size)
            }
            if (size < 0) return null
            at = start + size
        }
        return null
    }

    private const val WAV_HEADER_BYTES = 44
    private const val CHUNK_HEADER_BYTES = 8
}
