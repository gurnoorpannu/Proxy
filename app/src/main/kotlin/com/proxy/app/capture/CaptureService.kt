package com.proxy.app.capture

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.proxy.app.R
import com.proxy.app.call.CallRepository
import com.proxy.core.CaptureReport
import com.proxy.core.Pcm
import com.proxy.core.SignalStats
import com.proxy.core.WavWriter
import java.io.IOException
import kotlin.math.max
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

sealed interface CaptureState {
    data object Idle : CaptureState
    data class Recording(val report: CaptureReport, val level: SignalStats, val isSilenced: Boolean) : CaptureState
    data class Failed(val message: String) : CaptureState
}

/** Records with VOICE_RECOGNITION, the one source Android lets an accessibility app use in a call. */
class CaptureService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var started = false

    override fun onBind(intent: Intent?) = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (started) return START_NOT_STICKY
        started = true
        try {
            ServiceCompat.startForeground(
                this, NOTIFICATION_ID, notification(), ServiceInfo.FOREGROUND_SERVICE_TYPE_MANIFEST,
            )
        } catch (e: RuntimeException) {
            _state.value = CaptureState.Failed("Android refused to start recording: ${e.message}")
            stopSelf()
            return START_NOT_STICKY
        }
        scope.launch {
            _state.value = try {
                record { isActive }
                CaptureState.Idle
            } catch (e: IOException) {
                CaptureState.Failed("Recording stopped: ${e.message}")
            }
            stopSelf()
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    private fun record(shouldContinue: () -> Boolean) {
        val store = RecordingStore(this)
        val file = store.newFile()
        val startedInCall = CallRepository.call.value != null
        var report = CaptureReport("${Build.MANUFACTURER} ${Build.MODEL}, Android ${Build.VERSION.RELEASE}")
            .log("Accessibility service ${if (ProxyAccessibilityService.isConnected.value) "on" else "off"}")
            .log(describeCall())
        // Drop events from before this recording.
        do { val stale = CallRepository.events.tryReceive() } while (stale.isSuccess)

        val recorder = openRecorder()
        try {
            WavWriter(file).use { wav ->
                recorder.startRecording()
                if (recorder.recordingState != AudioRecord.RECORDSTATE_RECORDING) {
                    throw IOException("the microphone is in use")
                }
                val buffer = ShortArray(CHUNK_SAMPLES)
                while (shouldContinue() && report.durationMillis < MAX_MILLIS) {
                    val call = CallRepository.call.value
                    if (startedInCall && call == null) break
                    val count = recorder.read(buffer, 0, buffer.size)
                    if (count < 0) throw IOException("AudioRecord error $count")
                    wav.write(buffer, count)

                    val level = SignalStats.of(buffer, count)
                    val isSilenced = recorder.activeRecordingConfiguration?.isClientSilenced == true
                    if (isSilenced && !report.silencedByAndroid) {
                        report = report.copy(silencedByAndroid = true).log("Android silenced this recording")
                    }
                    report = report.add(level, isMuted = call?.isMuted == true)
                    while (true) {
                        report = report.log(CallRepository.events.tryReceive().getOrNull() ?: break)
                    }
                    _state.value = CaptureState.Recording(report, level, isSilenced)
                }
            }
        } finally {
            recorder.release()
            store.saveReport(file, report)
        }
    }

    @SuppressLint("MissingPermission") // start() checks RECORD_AUDIO.
    private fun openRecorder(): AudioRecord {
        val format = AudioFormat.Builder()
            .setSampleRate(Pcm.SAMPLE_RATE)
            .setChannelMask(AudioFormat.CHANNEL_IN_MONO)
            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
            .build()
        val minimum = AudioRecord.getMinBufferSize(
            Pcm.SAMPLE_RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT,
        )
        try {
            return AudioRecord.Builder()
                .setAudioSource(MediaRecorder.AudioSource.VOICE_RECOGNITION)
                .setAudioFormat(format)
                .setBufferSizeInBytes(max(minimum, Pcm.BYTES_PER_SECOND))
                .build()
        } catch (e: UnsupportedOperationException) {
            throw IOException("this phone cannot record 16 kHz mono", e)
        }
    }

    private fun describeCall(): String {
        val call = CallRepository.call.value ?: return "No call, microphone check only"
        return "Call ${call.phase}, loudspeaker ${if (call.isSpeakerOn) "on" else "off"}, " +
            if (call.isMuted) "muted" else "unmuted"
    }

    private fun notification() = NotificationCompat.Builder(this, CHANNEL)
        .setSmallIcon(R.drawable.ic_notification)
        .setContentTitle("Recording call audio")
        .setContentText("Test build. The recording is saved on this phone.")
        .setOngoing(true)
        .build()
        .also {
            NotificationManagerCompat.from(this).createNotificationChannel(
                NotificationChannel(CHANNEL, "Call recording test", NotificationManager.IMPORTANCE_LOW),
            )
        }

    companion object {
        private const val CHANNEL = "capture"
        private const val NOTIFICATION_ID = 2
        private const val CHUNK_SAMPLES = Pcm.SAMPLE_RATE / 10
        private const val MAX_MILLIS = 10 * 60_000L

        private val _state = MutableStateFlow<CaptureState>(CaptureState.Idle)
        val state: StateFlow<CaptureState> = _state.asStateFlow()

        fun start(context: Context) {
            if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) !=
                PackageManager.PERMISSION_GRANTED
            ) {
                _state.value = CaptureState.Failed("Allow the microphone in Setup first.")
                return
            }
            ContextCompat.startForegroundService(context, Intent(context, CaptureService::class.java))
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, CaptureService::class.java))
        }
    }
}
