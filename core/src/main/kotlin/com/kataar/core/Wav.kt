package com.kataar.core

import java.io.Closeable
import java.io.File
import java.io.IOException
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder

object Wav {
    const val HEADER_BYTES = 44

    fun header(dataBytes: Int): ByteArray = ByteBuffer.allocate(HEADER_BYTES)
        .order(ByteOrder.LITTLE_ENDIAN)
        .put("RIFF".toByteArray())
        .putInt(HEADER_BYTES - 8 + dataBytes)
        .put("WAVEfmt ".toByteArray())
        .putInt(16)
        .putShort(1)
        .putShort(1)
        .putInt(Pcm.SAMPLE_RATE)
        .putInt(Pcm.BYTES_PER_SECOND)
        .putShort(Pcm.BYTES_PER_SAMPLE.toShort())
        .putShort((Pcm.BYTES_PER_SAMPLE * 8).toShort())
        .put("data".toByteArray())
        .putInt(dataBytes)
        .array()

    /** Uses the file length, not the header, so a recording cut short by a crash is still readable. */
    fun durationMillis(file: File): Long = Pcm.bytesToMillis(dataBytes(file))

    /** Returns a complete WAV holding at most [lengthMillis] of a [WavWriter] file. */
    fun clip(file: File, startMillis: Long, lengthMillis: Long): ByteArray {
        val available = dataBytes(file)
        val start = Pcm.millisToBytes(startMillis).coerceIn(0, available)
        val length = Pcm.millisToBytes(lengthMillis).coerceIn(0, available - start).toInt()
        val clip = header(length).copyOf(HEADER_BYTES + length)
        RandomAccessFile(file, "r").use {
            it.seek(HEADER_BYTES + start)
            it.readFully(clip, HEADER_BYTES, length)
        }
        return clip
    }

    private fun dataBytes(file: File): Long {
        val bytes = file.length() - HEADER_BYTES
        if (bytes < 0) throw IOException("${file.name} is too short to be a WAV file")
        return bytes - bytes % Pcm.BYTES_PER_SAMPLE
    }
}

class WavWriter(file: File) : Closeable {
    private val out = RandomAccessFile(file, "rw").apply {
        setLength(0)
        write(Wav.header(0))
    }
    private var dataBytes = 0

    fun write(samples: ShortArray, count: Int) {
        val bytes = ByteBuffer.allocate(count * Pcm.BYTES_PER_SAMPLE).order(ByteOrder.LITTLE_ENDIAN)
        bytes.asShortBuffer().put(samples, 0, count)
        out.write(bytes.array())
        dataBytes += bytes.capacity()
    }

    override fun close() = out.use {
        it.seek(0)
        it.write(Wav.header(dataBytes))
    }
}
