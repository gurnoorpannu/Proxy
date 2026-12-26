package com.proxy.app.call

import android.telecom.PhoneAccountHandle
import com.proxy.core.DtmfKey
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class CallPhase { INCOMING, CHOOSE_SIM, DIALING, ACTIVE, ON_HOLD, ENDING }

data class SimChoice(val handle: PhoneAccountHandle, val label: String)

data class CallSnapshot(
    val number: String,
    val phase: CallPhase,
    val createdAtMillis: Long,
    val connectedAtMillis: Long?,
    val isMuted: Boolean,
    val isSpeakerOn: Boolean,
    val sims: List<SimChoice>,
    val isPractice: Boolean = false,
)

interface CallControls {
    fun answer()
    fun end()
    fun chooseSim(handle: PhoneAccountHandle)
    fun setMuted(muted: Boolean)
    fun setSpeaker(on: Boolean)
    fun press(key: DtmfKey)
}

/** The current call, shared by the telecom service, the call screen and the agent. */
object CallRepository {
    private val _call = MutableStateFlow<CallSnapshot?>(null)
    val call: StateFlow<CallSnapshot?> = _call.asStateFlow()

    var controls: CallControls? = null
        private set

    fun publish(snapshot: CallSnapshot?, controls: CallControls?) {
        this.controls = controls
        _call.value = snapshot
    }
}
