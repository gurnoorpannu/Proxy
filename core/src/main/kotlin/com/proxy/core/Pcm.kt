package com.proxy.core

/** The one audio format Proxy listens in: 16 kHz, mono, 16-bit PCM. */
object Pcm {
    const val SAMPLE_RATE = 16_000
    const val BYTES_PER_SAMPLE = 2
    const val BYTES_PER_SECOND = SAMPLE_RATE * BYTES_PER_SAMPLE
}
