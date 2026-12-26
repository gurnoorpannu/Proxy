package com.proxy.app.call

import android.telecom.PhoneAccountHandle
import com.proxy.core.DtmfKey
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class CallPhase { INCOMING, CHOOSE_SIM, DIALING, ACTIVE, ON_HOLD, ENDING }

data class SimChoice(val handle: PhoneAccountHandle, val label: String)

data class CallSnapshot(
    val number: String,
    val phase: CallPhase,
    val connectedAtMillis: Long?,
    val isMuted: Boolean,
    val isSpeakerOn: Boolean,
    val sims: List<SimChoice>,
)

interface CallControls {
    fun answer()
    fun end()
    fun chooseSim(handle: PhoneAccountHandle)
    fun setMuted(muted: Boolean)
    fun setSpeaker(on: Boolean)
    fun press(key: DtmfKey)
}

/** The current call, shared by the telecom service, the call screen and the recorder. */
object CallRepository {
    private val _call = MutableStateFlow<CallSnapshot?>(null)
    val call: StateFlow<CallSnapshot?> = _call.asStateFlow()

    var controls: CallControls? = null
        private set

    /** Things that happened on the call, for the recorder to write into its report. */
    val events = Channel<String>(capacity = 64, onBufferOverflow = BufferOverflow.DROP_OLDEST)

    fun publish(snapshot: CallSnapshot?, controls: CallControls?) {
        this.controls = controls
        _call.value = snapshot
    }
}
