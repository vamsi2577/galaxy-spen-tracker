package com.vamsi.spenguard.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import com.vamsi.spenguard.MainActivity
import com.vamsi.spenguard.R
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class NotificationHelper @Inject constructor(
    @ApplicationContext private val context: Context
) {
    companion object {
        const val CHANNEL_SERVICE = "spen_service"
        const val CHANNEL_ALERT = "spen_alert"
        const val ID_SERVICE = 1001
        const val ID_ALERT = 1002

        private const val ACTION_DISMISS = "com.vamsi.spenguard.ACTION_DISMISS"
        private const val ACTION_I_HAVE_IT = "com.vamsi.spenguard.ACTION_FOUND"
    }

    private val manager = context.getSystemService(NotificationManager::class.java)

    fun createChannels() {
        val serviceChannel = NotificationChannel(
            CHANNEL_SERVICE,
            "S Pen Status",
            NotificationManager.IMPORTANCE_LOW  // quiet — always visible, no sound
        ).apply {
            description = "Shows current S Pen status and last removal location"
            setShowBadge(false)
        }

        val alertChannel = NotificationChannel(
            CHANNEL_ALERT,
            "S Pen Distance Alert",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Fires when you walk away from your S Pen"
            enableVibration(true)
            enableLights(true)
        }

        manager.createNotificationChannels(listOf(serviceChannel, alertChannel))
    }

    fun buildMonitoringNotification(): Notification {
        val openIntent = openAppIntent()
        return NotificationCompat.Builder(context, CHANNEL_SERVICE)
            .setSmallIcon(R.drawable.ic_spen_notification)
            .setContentTitle("S Pen Guard")
            .setContentText("Monitoring — S Pen is in slot")
            .setContentIntent(openIntent)
            .setOngoing(true)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }

    fun buildPenRemovedNotification(address: String?, removedAtText: String, isApprox: Boolean): Notification {
        val locationLine = buildString {
            if (isApprox) append("≈ ")
            append(address ?: "Location unavailable")
        }
        val openIntent = openAppIntent()
        val foundIntent = serviceActionIntent(ACTION_I_HAVE_IT)

        return NotificationCompat.Builder(context, CHANNEL_SERVICE)
            .setSmallIcon(R.drawable.ic_spen_notification)
            .setContentTitle("S Pen removed")
            .setContentText("$locationLine · $removedAtText")
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .bigText("Left at: $locationLine\nRemoved: $removedAtText")
            )
            .setContentIntent(openIntent)
            .setOngoing(true)  // can't be swiped away
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .addAction(
                R.drawable.ic_spen_notification,
                "I have it",
                foundIntent
            )
            .build()
    }

    fun showDistanceAlert(address: String?, distanceMeters: Int) {
        val openIntent = openAppIntent()
        val foundIntent = serviceActionIntent(ACTION_I_HAVE_IT)

        val notification = NotificationCompat.Builder(context, CHANNEL_ALERT)
            .setSmallIcon(R.drawable.ic_spen_notification)
            .setContentTitle("Moving away from S Pen!")
            .setContentText("${distanceMeters}m from pen · ${address ?: "Tap to view location"}")
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .bigText("You are ${distanceMeters}m from your S Pen.\nLeft at: ${address ?: "Unknown location"}")
            )
            .setContentIntent(openIntent)
            .setAutoCancel(false)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setVibrate(longArrayOf(0, 500, 200, 500, 200, 800))
            .addAction(R.drawable.ic_spen_notification, "I have it", foundIntent)
            .build()

        manager.notify(ID_ALERT, notification)
    }

    fun cancelAlert() = manager.cancel(ID_ALERT)

    fun updateServiceNotification(notification: Notification) {
        manager.notify(ID_SERVICE, notification)
    }

    private fun openAppIntent(): PendingIntent = PendingIntent.getActivity(
        context, 0,
        Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        },
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    private fun serviceActionIntent(action: String): PendingIntent = PendingIntent.getService(
        context, action.hashCode(),
        Intent(context, SpenMonitorService::class.java).apply { this.action = action },
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )
}
