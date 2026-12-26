package com.proxy.app.call

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.pm.PackageManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.proxy.app.R

class CallNotifications(private val context: Context) {
    private val manager = NotificationManagerCompat.from(context)

    init {
        manager.createNotificationChannel(
            NotificationChannel(INCOMING, context.getString(R.string.channel_incoming), NotificationManager.IMPORTANCE_HIGH).apply {
                setSound(null, null) // Telecom already plays the ringtone.
            },
        )
        manager.createNotificationChannel(
            NotificationChannel(ONGOING, context.getString(R.string.channel_ongoing), NotificationManager.IMPORTANCE_LOW),
        )
    }

    fun show(call: CallSnapshot) {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            if (call.phase == CallPhase.INCOMING) context.startActivity(CallActivity.intent(context))
            return
        }
        val incoming = call.phase == CallPhase.INCOMING
        val open = PendingIntent.getActivity(
            context, 0, CallActivity.intent(context), PendingIntent.FLAG_IMMUTABLE,
        )
        manager.notify(
            ID,
            NotificationCompat.Builder(context, if (incoming) INCOMING else ONGOING)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle(context.getString(if (incoming) R.string.phase_incoming else R.string.notification_ongoing))
                .setContentText(call.number)
                .setCategory(NotificationCompat.CATEGORY_CALL)
                .setPriority(if (incoming) NotificationCompat.PRIORITY_MAX else NotificationCompat.PRIORITY_LOW)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setContentIntent(open)
                .apply { if (incoming) setFullScreenIntent(open, true) }
                .build(),
        )
    }

    fun cancel() = manager.cancel(ID)

    private companion object {
        const val ID = 1
        const val INCOMING = "incoming"
        const val ONGOING = "ongoing"
    }
}
