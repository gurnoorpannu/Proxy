package com.kataar.core

/** The one audio format Kataar records: 16 kHz, mono, 16-bit PCM. */
object Pcm {
    const val SAMPLE_RATE = 16_000
    const val BYTES_PER_SAMPLE = 2
    const val BYTES_PER_SECOND = SAMPLE_RATE * BYTES_PER_SAMPLE

    fun millisToBytes(millis: Long): Long = millis * SAMPLE_RATE / 1000 * BYTES_PER_SAMPLE

    fun bytesToMillis(bytes: Long): Long = bytes * 1000 / BYTES_PER_SECOND
}
