@file:Suppress("DEPRECATION", "OVERRIDE_DEPRECATION") // The replacement call-endpoint API needs Android 14.

package com.proxy.app.call

import android.telecom.Call
import android.telecom.CallAudioState
import android.telecom.InCallService
import android.telecom.PhoneAccountHandle
import android.telecom.TelecomManager
import android.telecom.VideoProfile
import com.proxy.core.DtmfKey
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class ProxyInCallService : InCallService(), CallControls {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val toneLock = Mutex()
    private val notifications by lazy { CallNotifications(this) }

    /** The call on screen: one that needs an answer first, then the live one. */
    private val current: Call?
        get() = calls.minByOrNull { phaseOf(it).ordinal }

    private val callback = object : Call.Callback() {
        override fun onStateChanged(call: Call, state: Int) {
            CallRepository.events.trySend("Call ${phaseOf(call)}")
            publish()
        }

        override fun onDetailsChanged(call: Call, details: Call.Details) = publish()
    }

    override fun onCallAdded(call: Call) {
        call.registerCallback(callback)
        publish()
        if (phaseOf(call) != CallPhase.INCOMING) startActivity(CallActivity.intent(this))
    }

    override fun onCallRemoved(call: Call) {
        call.unregisterCallback(callback)
        publish()
    }

    override fun onCallAudioStateChanged(audioState: CallAudioState) {
        val before = CallRepository.call.value
        publish()
        val after = CallRepository.call.value ?: return
        if (before?.isMuted != after.isMuted) {
            CallRepository.events.trySend(if (after.isMuted) "Muted" else "Unmuted")
        }
        if (before?.isSpeakerOn != after.isSpeakerOn) {
            CallRepository.events.trySend(if (after.isSpeakerOn) "Loudspeaker on" else "Loudspeaker off")
        }
    }

    override fun onDestroy() {
        scope.cancel()
        CallRepository.publish(null, null)
        notifications.cancel()
        super.onDestroy()
    }

    override fun answer() {
        current?.answer(VideoProfile.STATE_AUDIO_ONLY)
    }

    override fun end() {
        val call = current ?: return
        if (phaseOf(call) == CallPhase.INCOMING) call.reject(false, null) else call.disconnect()
    }

    override fun chooseSim(handle: PhoneAccountHandle) {
        current?.phoneAccountSelected(handle, false)
    }

    override fun setSpeaker(on: Boolean) =
        setAudioRoute(if (on) CallAudioState.ROUTE_SPEAKER else CallAudioState.ROUTE_WIRED_OR_EARPIECE)

    override fun press(key: DtmfKey) {
        val call = current ?: return
        scope.launch {
            toneLock.withLock {
                CallRepository.events.trySend("Key ${key.char}")
                call.playDtmfTone(key.char)
                delay(TONE_MILLIS)
                call.stopDtmfTone()
                delay(TONE_GAP_MILLIS)
            }
        }
    }

    private fun publish() {
        val snapshot = current?.let(::snapshotOf)
        CallRepository.publish(snapshot, this)
        if (snapshot == null) notifications.cancel() else notifications.show(snapshot)
    }

    private fun snapshotOf(call: Call): CallSnapshot {
        val phase = phaseOf(call)
        return CallSnapshot(
            number = call.details.handle?.schemeSpecificPart ?: "Unknown number",
            phase = phase,
            connectedAtMillis = call.details.connectTimeMillis.takeIf { it > 0 },
            isMuted = callAudioState?.isMuted == true,
            isSpeakerOn = callAudioState?.route == CallAudioState.ROUTE_SPEAKER,
            sims = if (phase == CallPhase.CHOOSE_SIM) sims() else emptyList(),
        )
    }

    private fun sims(): List<SimChoice> {
        val telecom = getSystemService(TelecomManager::class.java)
        return try {
            telecom.callCapablePhoneAccounts.mapIndexed { index, handle ->
                SimChoice(handle, telecom.getPhoneAccount(handle)?.label?.toString() ?: "SIM ${index + 1}")
            }
        } catch (_: SecurityException) {
            emptyList()
        }
    }

    private fun phaseOf(call: Call): CallPhase = when (call.state) {
        Call.STATE_RINGING -> CallPhase.INCOMING
        Call.STATE_SELECT_PHONE_ACCOUNT -> CallPhase.CHOOSE_SIM
        Call.STATE_ACTIVE -> CallPhase.ACTIVE
        Call.STATE_HOLDING -> CallPhase.ON_HOLD
        Call.STATE_DISCONNECTING, Call.STATE_DISCONNECTED -> CallPhase.ENDING
        else -> CallPhase.DIALING
    }

    private companion object {
        const val TONE_MILLIS = 250L
        const val TONE_GAP_MILLIS = 100L
    }
}
