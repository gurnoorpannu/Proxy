package com.proxy.app.agent

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import com.proxy.core.Pcm
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.max
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.isActive

private const val BLOCKED_AFTER_MILLIS = 5_000

/**
 * Call audio in 100 ms pieces, held in memory only and never written to storage.
 * VOICE_RECOGNITION is the one source Android lets an accessibility app use during a call.
 */
@SuppressLint("MissingPermission") // CallAgentService.start checks RECORD_AUDIO.
fun microphone(): Flow<ByteArray> = flow {
    val minimum = AudioRecord.getMinBufferSize(
        Pcm.SAMPLE_RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT,
    )
    val recorder = try {
        AudioRecord.Builder()
            .setAudioSource(MediaRecorder.AudioSource.VOICE_RECOGNITION)
            .setAudioFormat(
                AudioFormat.Builder()
                    .setSampleRate(Pcm.SAMPLE_RATE)
                    .setChannelMask(AudioFormat.CHANNEL_IN_MONO)
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .build(),
            )
            .setBufferSizeInBytes(max(minimum, Pcm.BYTES_PER_SECOND))
            .build()
    } catch (e: UnsupportedOperationException) {
        throw IOException("This phone cannot record 16 kHz audio.", e)
    }
    try {
        recorder.startRecording()
        if (recorder.recordingState != AudioRecord.RECORDSTATE_RECORDING) throw IOException("The microphone is in use.")
        val samples = ShortArray(Pcm.SAMPLE_RATE / 10)
        var silentMillis = 0
        while (currentCoroutineContext().isActive) {
            val count = recorder.read(samples, 0, samples.size)
            if (count < 0) throw IOException("The microphone stopped (error $count).")
            // A working microphone always has some noise. Android sends exact zeros when it blocks an app.
            silentMillis = if (samples.any { it != 0.toShort() }) 0 else silentMillis + 100
            if (silentMillis >= BLOCKED_AFTER_MILLIS) {
                throw IOException("Proxy cannot hear the call. Unmute it, and turn on Proxy in Accessibility settings.")
            }
            val bytes = ByteBuffer.allocate(count * Pcm.BYTES_PER_SAMPLE).order(ByteOrder.LITTLE_ENDIAN)
            bytes.asShortBuffer().put(samples, 0, count)
            emit(bytes.array())
        }
    } finally {
        recorder.release()
    }
}.flowOn(Dispatchers.IO)
