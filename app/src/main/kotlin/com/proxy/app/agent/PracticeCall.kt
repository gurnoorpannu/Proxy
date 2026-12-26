package com.proxy.app.agent

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.media.ToneGenerator
import android.telecom.PhoneAccountHandle
import androidx.annotation.StringRes
import com.proxy.app.R
import com.proxy.app.call.CallActivity
import com.proxy.app.call.CallControls
import com.proxy.app.call.CallPhase
import com.proxy.app.call.CallRepository
import com.proxy.app.call.CallSnapshot
import com.proxy.core.DtmfKey
import com.proxy.core.Pcm
import com.proxy.core.agent.Goal
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.launch

/** What the made-up helpline can play, and where each key leads. */
private enum class Clip(val file: String) {
    MENU("menu"),
    NETWORK("network"),
    AGENT("agent"),
    ;

    /** Null when the key is not on offer. */
    fun after(key: DtmfKey): Clip? = when (this) {
        MENU -> when (key) {
            DtmfKey.THREE -> NETWORK
            DtmfKey.ONE, DtmfKey.TWO, DtmfKey.FOUR -> AGENT
            else -> null
        }
        NETWORK -> when (key) {
            DtmfKey.ONE, DtmfKey.TWO -> AGENT
            DtmfKey.NINE -> MENU
            else -> null
        }
        AGENT -> null
    }
}

/**
 * A SIMULATION of a helpline. No phone call is placed and the microphone stays off.
 * Everything after the sound is real: Saaras writes it down, Prism decides, and the usual screens show it.
 */
class PracticeCall private constructor(private val context: Context, private val label: String) : CallControls {
    private val scope = CoroutineScope(Dispatchers.Main.immediate)
    private val startedAtMillis = System.currentTimeMillis()
    private var clip = Clip.MENU
    private var position = 0
    private var hasEnded = false

    /** False once a real call takes the screen. That call always wins. */
    private val isCurrent get() = !hasEnded && CallRepository.controls === this

    private fun begin() {
        show(CallPhase.DIALING)
        context.startActivity(CallActivity.intent(context))
        scope.launch {
            delay(RING_MILLIS)
            if (isCurrent) show(CallPhase.ACTIVE)
            launch(Dispatchers.IO) { play() }
        }
    }

    private fun play() {
        val sounds = Clip.entries.associateWith { clip ->
            context.assets.open("practice/${clip.file}.wav").use { Pcm.fromWav(it.readBytes()) } ?: ByteArray(0)
        }
        val speaker = speaker()
        try {
            speaker.play()
            while (isCurrent) {
                val piece = next(sounds)
                speaker.write(piece, 0, piece.size) // Waits for the speaker, which keeps the pace of a real call.
                audio.tryEmit(piece)
            }
        } finally {
            speaker.release()
        }
    }

    /** The next 100 ms. A menu that got no answer plays again after a pause. */
    @Synchronized
    private fun next(sounds: Map<Clip, ByteArray>): ByteArray {
        val sound = sounds.getValue(clip)
        val piece = ByteArray(PIECE_BYTES)
        if (position < sound.size) sound.copyInto(piece, 0, position, minOf(position + PIECE_BYTES, sound.size))
        position += PIECE_BYTES
        if (clip != Clip.AGENT && position > sound.size + REPEAT_AFTER_SECONDS * Pcm.BYTES_PER_SECOND) position = 0
        return piece
    }

    @Synchronized
    override fun press(key: DtmfKey) {
        scope.launch(Dispatchers.IO) {
            val tone = ToneGenerator(AudioManager.STREAM_MUSIC, TONE_VOLUME)
            tone.startTone(toneOf(key), TONE_MILLIS)
            delay(2L * TONE_MILLIS)
            tone.release()
        }
        val next = clip.after(key) ?: return
        clip = next
        position = 0
    }

    override fun end() {
        if (isCurrent) CallRepository.publish(null, null)
        hasEnded = true
    }

    override fun answer() = Unit

    override fun chooseSim(handle: PhoneAccountHandle) = Unit

    override fun setMuted(muted: Boolean) = Unit

    override fun setSpeaker(on: Boolean) = Unit

    private fun show(phase: CallPhase) = CallRepository.publish(
        CallSnapshot(
            number = label,
            phase = phase,
            createdAtMillis = startedAtMillis,
            connectedAtMillis = if (phase == CallPhase.ACTIVE) System.currentTimeMillis() else null,
            isMuted = false,
            isSpeakerOn = true,
            sims = emptyList(),
            isPractice = true,
        ),
        this,
    )

    companion object {
        private const val RING_MILLIS = 1_500L
        private const val PIECE_BYTES = Pcm.BYTES_PER_SECOND / 10
        private const val REPEAT_AFTER_SECONDS = 6
        private const val TONE_MILLIS = 250
        private const val TONE_VOLUME = 60

        /** What the made-up helpline is saying now. It takes the place of the microphone. */
        private val audio = MutableSharedFlow<ByteArray>(extraBufferCapacity = 20, onBufferOverflow = BufferOverflow.DROP_OLDEST)

        fun listen(): Flow<ByteArray> = audio

        /** Call from a tap. Returns a message for the user when it cannot start. */
        @StringRes
        fun start(context: Context, goal: Goal, sayFirst: String): Int? {
            if (CallRepository.call.value != null) return null
            CallAgentService.start(context, goal, sayFirst, isPractice = true)?.let { return it }
            PracticeCall(context.applicationContext, context.getString(R.string.practice_number)).begin()
            return null
        }

        private fun toneOf(key: DtmfKey): Int = when (key) {
            DtmfKey.STAR -> ToneGenerator.TONE_DTMF_S
            DtmfKey.HASH -> ToneGenerator.TONE_DTMF_P
            else -> ToneGenerator.TONE_DTMF_0 + key.char.digitToInt()
        }

        private fun speaker(): AudioTrack = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build(),
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setSampleRate(Pcm.SAMPLE_RATE)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .build(),
            )
            .setBufferSizeInBytes(Pcm.BYTES_PER_SECOND / 4)
            .build()
    }
}
