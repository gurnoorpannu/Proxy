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
import androidx.annotation.StringRes
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.proxy.app.R
import com.proxy.app.call.CallPhase
import com.proxy.app.call.CallRepository
import com.proxy.app.call.CallSnapshot
import com.proxy.core.DtmfKey
import com.proxy.core.Language
import com.proxy.core.agent.CallAgent
import com.proxy.core.agent.CallSession
import com.proxy.core.agent.CallState
import com.proxy.core.agent.Goal
import com.proxy.core.agent.Phone
import com.proxy.core.agent.PhoneStatus
import com.proxy.core.agent.Reason
import com.proxy.sarvam.BulbulVoice
import com.proxy.sarvam.CallPlanner
import com.proxy.sarvam.LiveSaaras
import com.proxy.sarvam.PrismJudge
import com.proxy.sarvam.TranscriptLanguage
import java.io.IOException
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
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
        val language = Language.named(intent?.getStringExtra(LANGUAGE))
        if (request == null || language == null || _agent.value != null) return START_NOT_STICKY

        val apiKey = ApiKeyStore(this).read()
        val saaras = LiveSaaras(apiKey, TranscriptLanguage.ORIGINAL)
        val prism = PrismJudge(apiKey)
        val isPractice = intent.getBooleanExtra(IS_PRACTICE, false)
        val alert = UserAlert(this, isPractice)
        var pleaseWait: ByteArray? = null
        val agent = CallAgent(
            goal = Goal(request, language),
            phone = TelecomPhone(
                askedAtMillis = intent.getLongExtra(ASKED_AT, 0),
                onPersonAnswered = {
                    _isPersonWaiting.value = true
                    alert.personAnswered(pleaseWait)
                },
                onNeedsUser = alert::needsUser,
            ),
            listen = { saaras.transcribe(if (isPractice) PracticeCall.listen() else microphone()) },
            judge = prism::judge,
            clock = SystemClock::elapsedRealtime,
        )
        _agent.value = agent
        _sayFirst.value = intent.getStringExtra(SAY_FIRST).orEmpty()
        scope.launch { pleaseWait = pleaseWaitLine(this@CallAgentService, BulbulVoice(apiKey), language) }
        scope.launch {
            if (_sayFirst.value.isEmpty()) _sayFirst.value = sentenceFor(request, apiKey)
        }
        scope.launch {
            try {
                agent.view.map { it.session.state }.distinctUntilChanged()
                    .combine(_isPersonWaiting) { state, waiting -> state == CallState.NEEDS_USER || waiting }
                    .distinctUntilChanged()
                    .collect { needsAlert -> if (!needsAlert) alert.stop() }
            } finally {
                alert.stop()
            }
        }
        scope.launch {
            agent.run()
            stopSelf()
        }
        return START_NOT_STICKY
    }

    private suspend fun sentenceFor(request: String, apiKey: String): String = try {
        CallPlanner(apiKey).plan(request).sayFirst
    } catch (_: IOException) {
        "" // The call works without it.
    }

    override fun onDestroy() {
        scope.cancel()
        _isPersonWaiting.value = false
        _agent.value?.let { _lastCall.value = it.view.value.session }
        _agent.value = null
        super.onDestroy()
    }

    private fun notification() = NotificationCompat.Builder(this, CHANNEL)
        .setSmallIcon(R.drawable.ic_notification)
        .setContentTitle(getString(R.string.notification_agent))
        .setContentText(getString(R.string.notification_agent_detail))
        .setOngoing(true)
        .build()
        .also {
            NotificationManagerCompat.from(this).createNotificationChannel(
                NotificationChannel(CHANNEL, getString(R.string.channel_agent), NotificationManager.IMPORTANCE_LOW),
            )
        }

    companion object {
        private const val CHANNEL = "agent"
        private const val NOTIFICATION_ID = 2
        private const val REQUEST = "request"
        private const val LANGUAGE = "language"
        private const val ASKED_AT = "asked_at"
        private const val SAY_FIRST = "say_first"
        private const val IS_PRACTICE = "is_practice"

        private val _agent = MutableStateFlow<CallAgent?>(null)

        /** The agent on the current call, if the user asked for one. */
        val agent: StateFlow<CallAgent?> = _agent.asStateFlow()

        private val _isPersonWaiting = MutableStateFlow(false)

        /** True from the moment a person answers until the user says they are there. */
        val isPersonWaiting: StateFlow<Boolean> = _isPersonWaiting.asStateFlow()

        private val _sayFirst = MutableStateFlow("")

        /** What the user can say first on this call. Empty until it is ready. */
        val sayFirst: StateFlow<String> = _sayFirst.asStateFlow()

        private val _lastCall = MutableStateFlow<CallSession?>(null)

        /** What happened on the last call, as text. Kept in memory until Proxy closes. */
        val lastCall: StateFlow<CallSession?> = _lastCall.asStateFlow()

        fun userIsHere() {
            _isPersonWaiting.value = false
        }

        /** Call from a tap, before placing the call. Returns a message for the user when it cannot start. */
        @StringRes
        fun start(context: Context, goal: Goal, sayFirst: String, isPractice: Boolean = false): Int? {
            if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) !=
                PackageManager.PERMISSION_GRANTED
            ) {
                return R.string.error_microphone
            }
            if (ApiKeyStore(context).read().isEmpty()) return R.string.error_key
            val intent = Intent(context, CallAgentService::class.java)
                .putExtra(REQUEST, goal.request)
                .putExtra(LANGUAGE, goal.language.englishName)
                .putExtra(SAY_FIRST, sayFirst)
                .putExtra(IS_PRACTICE, isPractice)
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
private class TelecomPhone(
    private val askedAtMillis: Long,
    private val onPersonAnswered: () -> Unit,
    private val onNeedsUser: (Reason) -> Unit,
) : Phone {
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

    override fun personAnswered() = onPersonAnswered()

    override fun needsUser(reason: Reason) = onNeedsUser(reason)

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
