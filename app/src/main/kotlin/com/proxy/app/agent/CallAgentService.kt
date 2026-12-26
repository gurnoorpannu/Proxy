package com.proxy.app.agent

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.proxy.app.BuildConfig
import com.proxy.app.R
import com.proxy.app.call.CallPhase
import com.proxy.app.call.CallRepository
import com.proxy.app.call.CallSnapshot
import com.proxy.core.DtmfKey
import com.proxy.core.agent.CallAgent
import com.proxy.core.agent.CallSession
import com.proxy.core.agent.Goal
import com.proxy.core.agent.Phone
import com.proxy.core.agent.PhoneStatus
import com.proxy.sarvam.LiveSaaras
import com.proxy.sarvam.PrismJudge
import com.proxy.sarvam.TranscriptLanguage
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.transformWhile
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/** Keeps Proxy listening for one call. A foreground service is what lets it hear with the screen off. */
class CallAgentService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    override fun onBind(intent: Intent?) = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        ServiceCompat.startForeground(
            this, NOTIFICATION_ID, notification(), ServiceInfo.FOREGROUND_SERVICE_TYPE_MANIFEST,
        )
        val request = intent?.getStringExtra(REQUEST)
        val language = intent?.getStringExtra(LANGUAGE)
        if (request == null || language == null || _agent.value != null) return START_NOT_STICKY

        val saaras = LiveSaaras(BuildConfig.SARVAM_API_KEY, TranscriptLanguage.ORIGINAL)
        val prism = PrismJudge(BuildConfig.SARVAM_API_KEY)
        val agent = CallAgent(
            goal = Goal(request, language),
            phone = TelecomPhone(intent.getLongExtra(ASKED_AT, 0)),
            listen = { saaras.transcribe(microphone()) },
            judge = prism::judge,
            clock = SystemClock::elapsedRealtime,
        )
        _agent.value = agent
        scope.launch {
            agent.run()
            stopSelf()
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        scope.cancel()
        _agent.value?.let { _lastCall.value = it.view.value.session }
        _agent.value = null
        super.onDestroy()
    }

    private fun notification() = NotificationCompat.Builder(this, CHANNEL)
        .setSmallIcon(R.drawable.ic_notification)
        .setContentTitle("Proxy is on the call")
        .setContentText("Call audio goes to Sarvam AI to turn it into text. It is not saved.")
        .setOngoing(true)
        .build()
        .also {
            NotificationManagerCompat.from(this).createNotificationChannel(
                NotificationChannel(CHANNEL, "Proxy on a call", NotificationManager.IMPORTANCE_LOW),
            )
        }

    companion object {
        private const val CHANNEL = "agent"
        private const val NOTIFICATION_ID = 2
        private const val REQUEST = "request"
        private const val LANGUAGE = "language"
        private const val ASKED_AT = "asked_at"

        private val _agent = MutableStateFlow<CallAgent?>(null)

        /** The agent on the current call, if the user asked for one. */
        val agent: StateFlow<CallAgent?> = _agent.asStateFlow()

        private val _lastCall = MutableStateFlow<CallSession?>(null)

        /** What happened on the last call, as text. Kept in memory until Proxy closes. */
        val lastCall: StateFlow<CallSession?> = _lastCall.asStateFlow()

        /** Call from a tap, before placing the call. Returns a message for the user when it cannot start. */
        fun start(context: Context, goal: Goal): String? {
            if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) !=
                PackageManager.PERMISSION_GRANTED
            ) {
                return "Allow the microphone in Setup first."
            }
            if (BuildConfig.SARVAM_API_KEY.isEmpty()) {
                return "Add sarvam.api.key to local.properties and install the app again."
            }
            val intent = Intent(context, CallAgentService::class.java)
                .putExtra(REQUEST, goal.request)
                .putExtra(LANGUAGE, goal.language)
                .putExtra(ASKED_AT, System.currentTimeMillis())
            ContextCompat.startForegroundService(context, intent)
            return null
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, CallAgentService::class.java))
        }
    }
}

/**
 * The one call the user asked Proxy to make, placed after [askedAtMillis].
 * Proxy leaves as soon as another call takes its place, so it never listens to a personal call.
 */
private class TelecomPhone(private val askedAtMillis: Long) : Phone {
    private var createdAtMillis: Long? = null

    override val status: Flow<PhoneStatus> = flow {
        val mine = withTimeoutOrNull(callMustStartWithin) {
            CallRepository.call.filterNotNull().first {
                it.phase != CallPhase.INCOMING && it.createdAtMillis >= askedAtMillis
            }
        }
        if (mine == null) {
            emit(PhoneStatus.ENDED)
            return@flow
        }
        createdAtMillis = mine.createdAtMillis
        emitAll(
            CallRepository.call
                .filter { it?.phase != CallPhase.INCOMING } // Another call is only ringing.
                .map { if (it != null && isMine(it)) statusOf(it.phase) else PhoneStatus.ENDED }
                .distinctUntilChanged()
                .transformWhile {
                    emit(it)
                    it != PhoneStatus.ENDED
                },
        )
    }

    override fun prepareToListen() {
        myControls()?.setMuted(false) // A muted call records as silence.
        myControls()?.setSpeaker(true)
    }

    override fun press(key: DtmfKey) {
        myControls()?.press(key)
    }

    private fun myControls() = CallRepository.controls.takeIf { CallRepository.call.value?.let(::isMine) == true }

    private fun isMine(call: CallSnapshot) = call.createdAtMillis == createdAtMillis

    private fun statusOf(phase: CallPhase) = when (phase) {
        CallPhase.ENDING -> PhoneStatus.ENDED
        CallPhase.ACTIVE, CallPhase.ON_HOLD -> PhoneStatus.CONNECTED
        CallPhase.INCOMING, CallPhase.CHOOSE_SIM, CallPhase.DIALING -> PhoneStatus.DIALING
    }

    private companion object {
        val callMustStartWithin = 1.minutes
    }
}
