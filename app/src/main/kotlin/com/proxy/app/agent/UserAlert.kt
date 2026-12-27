package com.proxy.app.agent

import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.media.ToneGenerator
import android.os.Build
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import androidx.annotation.StringRes
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.proxy.app.R
import com.proxy.app.call.CallActivity
import com.proxy.core.Pcm
import com.proxy.core.agent.Reason

/** Calls the user back to the phone. */
class UserAlert(private val context: Context, isPractice: Boolean) {
    /** Without a phone call, call audio would come out of the quiet earpiece. */
    private val speechUsage = if (isPractice) AudioAttributes.USAGE_MEDIA else AudioAttributes.USAGE_VOICE_COMMUNICATION
    private val toneStream = if (isPractice) AudioManager.STREAM_MUSIC else AudioManager.STREAM_VOICE_CALL
    private val vibrator = ContextCompat.getSystemService(context, Vibrator::class.java)
    private val notifications = NotificationManagerCompat.from(context)
    private var speech: AudioTrack? = null
    private var tone: ToneGenerator? = null

    /** Vibrates until [stop], because the person will not wait for long. */
    fun personAnswered(pleaseWait: ByteArray?) {
        show(R.string.person_title, R.string.notification_person_detail)
        vibrate(VibrationEffect.createWaveform(longArrayOf(0, 800, 300, 800, 600), 0))
        if (pleaseWait == null) beep() else say(pleaseWait)
    }

    fun needsUser(reason: Reason) {
        val text = if (reason == Reason.PrivateDetails) R.string.reason_private else R.string.press_hint
        show(R.string.state_needs_user, text)
        vibrate(VibrationEffect.createWaveform(longArrayOf(0, 500, 200, 500, 200, 500), -1))
    }

    fun stop() {
        vibrator?.cancel()
        notifications.cancel(ID)
        speech?.release()
        speech = null
        tone?.release()
        tone = null
    }

    /** Plays on the call's loudspeaker, so that the person may hear it through this phone's microphone. */
    private fun say(samples: ByteArray) {
        speech = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(speechUsage)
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
            .setTransferMode(AudioTrack.MODE_STATIC)
            .setBufferSizeInBytes(samples.size)
            .build()
            .apply {
                write(samples, 0, samples.size)
                play()
            }
    }

    private fun beep() {
        tone = ToneGenerator(toneStream, ToneGenerator.MAX_VOLUME).apply {
            startTone(ToneGenerator.TONE_PROP_BEEP2, 1_000)
        }
    }

    private fun vibrate(effect: VibrationEffect) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            vibrator?.vibrate(effect, VibrationAttributes.createForUsage(VibrationAttributes.USAGE_ALARM))
        } else {
            @Suppress("DEPRECATION")
            vibrator?.vibrate(effect, AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build())
        }
    }

    /** Opens the call screen by itself when the phone is locked. Otherwise it shows a banner. */
    @SuppressLint("MissingPermission") // areNotificationsEnabled covers it.
    private fun show(@StringRes title: Int, @StringRes text: Int) {
        if (CallActivity.isOnScreen || !notifications.areNotificationsEnabled()) return
        notifications.createNotificationChannel(
            NotificationChannel(CHANNEL, context.getString(R.string.channel_alert), NotificationManager.IMPORTANCE_HIGH)
                .apply { setSound(null, null) },
        )
        val open = PendingIntent.getActivity(context, 1, CallActivity.intent(context), PendingIntent.FLAG_IMMUTABLE)
        notifications.notify(
            ID,
            NotificationCompat.Builder(context, CHANNEL)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle(context.getString(title))
                .setContentText(context.getString(text))
                .setCategory(NotificationCompat.CATEGORY_CALL)
                .setPriority(NotificationCompat.PRIORITY_MAX)
                .setContentIntent(open)
                .setFullScreenIntent(open, true)
                .build(),
        )
    }

    private companion object {
        const val CHANNEL = "alert"
        const val ID = 3
    }
}
